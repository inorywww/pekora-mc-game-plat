package dev.gameplat.common.client.colorcards.screen;

import dev.gameplat.common.client.ClientColorCards;
import dev.gameplat.common.client.TableInput;
import dev.gameplat.common.client.colorcards.input.CardInputMode;
import dev.gameplat.common.client.colorcards.input.CardPressGuard;
import dev.gameplat.common.client.colorcards.input.DiscardAim;
import dev.gameplat.common.client.colorcards.input.HeldInputs;
import dev.gameplat.common.client.input.CardShortcut;
import dev.gameplat.common.client.input.TableRecenter;
import dev.gameplat.common.game.colorcards.view.ColorCardsSnapshot;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import org.lwjgl.glfw.GLFW;

/** 输入只属于当前界面。遮挡或失焦时归还鼠标，不修改主动收起状态。 */
final class CardControls {
    private final ColorCardsScreen screen;
    private final ManagePanel manage;
    private Minecraft minecraft;
    private boolean interrupted;
    private final CardPressGuard presses = new CardPressGuard();
    private CardInputMode mode = CardInputMode.VANILLA;
    private final DecisionPointer pointer = new DecisionPointer();
    private final TableRecenter recenter = new TableRecenter();
    private Integer inspectKey;
    private final TableInput input = new TableInput();

    private long lastLeftClick = Long.MIN_VALUE;

    long lastLeftClick() { return lastLeftClick; }

    CardControls(ColorCardsScreen screen, ManagePanel manage, Integer inspectKey) {
        this.inspectKey = inspectKey;
        this.screen = screen;
        this.manage = manage;
    }

    void init(Minecraft mc) {
        minecraft = mc;
        input.init(mc);
        syncInput();
    }

    boolean inspecting() { return inspectKey != null; }
    boolean looking() { return input.looking(); }
    boolean awaitingMove() { return pointer.awaitingMove(); }
    CardInputMode mode() { return mode; }

    void presented(ColorCardsSnapshot snapshot) {
        presses.presented(snapshot, mode, manage.confirming());
    }

    // 网络更新可能落在两次 tick 之间，绘制和鼠标事件也要按最新快照判断。
    boolean syncInput() {
        var snapshot = ClientColorCards.current().orElse(null);
        if (snapshot != null && manage.sync(snapshot)) presses.selectionCleared(false);
        boolean foreground = minecraft.screen == screen && minecraft.isWindowActive()
                && minecraft.getOverlay() == null && ClientColorCards.expanded() && !ClientColorCards.folded()
                && snapshot != null && minecraft.level != null && minecraft.player != null
                && minecraft.player.isAlive() && snapshot.dimension().equals(minecraft.level.dimension().location())
                && (snapshot.personal().isEmpty() || MatchDisplay.mountedHere(minecraft, snapshot));
        var previous = mode;
        mode = minecraft.player == null ? CardInputMode.VANILLA
                : CardInputMode.resolve(snapshot, minecraft.player.getUUID(), foreground, manage.open(), inspectKey != null);
        boolean place = pointer.update(mode);
        if (mode == CardInputMode.VANILLA) {
            interrupted |= previous != CardInputMode.VANILLA || !minecraft.isWindowActive();
            release();
            return false;
        }
        if (previous == CardInputMode.VANILLA) {
            HeldInputs.capture(minecraft, presses);
            if (interrupted) presses.refocused(Util.getMillis());
            interrupted = false;
        }
        // 刻末才卸下操作界面。中间帧不能重新捕获鼠标，也不能接受上一帧点击。
        if (mode == CardInputMode.FREE_LOOK) {
            input.releaseCursor(minecraft);
            return false;
        }
        recenter.update(minecraft, snapshot.tableId(), snapshot.roundId(),
                () -> DiscardAim.target(minecraft, snapshot));
        if (place) pointer.place(minecraft.getWindow(), screen.width, screen.height, snapshot, manage.confirming());
        return true;
    }

    boolean allowMouse(double mouseX, double mouseY, int button) {
        if (!syncInput() || !presses.pressButton(button, Util.getMillis())) return false;
        if (button == GLFW.GLFW_MOUSE_BUTTON_LEFT && pointer.awaitingMove()) return false;
        if (shortcut(CardShortcut.mouse(button), ~button)) return false;
        boolean looking = input.looking();
        if (input.consume(minecraft, mouseX, mouseY, button)) {
            if (!looking && input.looking() && screen.width > 0 && screen.height > 0) {
                ClientColorCards.current().ifPresent(snapshot -> pointer.remember(
                        CardPressGuard.Context.of(snapshot, mode, manage.confirming()), mouseX / screen.width, mouseY / screen.height));
            }
            return false;
        }

        var snapshotOpt = ClientColorCards.current();
        if (snapshotOpt.isEmpty()) return false;
        var snapshot = snapshotOpt.get();
        long now = Util.getMillis();
        if (!presses.allowClick(snapshot, mode, manage.confirming(), mouseX, mouseY, now)) return false;
        lastLeftClick = now;
        return true;
    }

    void selectionCleared(boolean byMouse) {
        presses.selectionCleared(byMouse);
    }

    void mouseMoved(double x, double y) {
        pointer.moved();
        if (syncInput() && input.move(minecraft, screen.width, screen.height, x, y)) recenter.cancel();
    }

    void mouseReleased(double mouseX, double mouseY, int button) {
        syncInput();
        releaseInspect(~button);
        presses.releaseButton(button);
        input.release(minecraft, button);
        if (button == GLFW.GLFW_MOUSE_BUTTON_RIGHT && !input.looking()) {
            ClientColorCards.current().ifPresent(snapshot -> {
                pointer.restore(minecraft.getWindow(), screen.width, screen.height, snapshot, manage.confirming());
            });
        }
    }

    boolean allowKey(int key) {
        return syncInput() && presses.pressKey(key);
    }

    boolean keyPressed(int key, int scan) {
        return input.openVanillaScreen(minecraft, key, scan)
                || shortcut(CardShortcut.keyboard(key, scan), key);
    }

    private boolean shortcut(CardShortcut shortcut, int code) {
        if (shortcut == CardShortcut.RECENTER) {
            ClientColorCards.current().ifPresent(snapshot -> recenter.start(minecraft, snapshot.tableId(), snapshot.roundId(),
                    () -> DiscardAim.target(minecraft, snapshot)));
            return true;
        }
        if (shortcut == CardShortcut.INSPECT) {
            inspectKey = code;
            syncInput();
            return true;
        }
        return false;
    }

    // 松开时可能已经切换了修饰键，按原物理键结束查看。
    private void releaseInspect(int code) {
        if (inspectKey != null && inspectKey == code) {
            inspectKey = null;
            syncInput();
        }
    }

    void keyReleased(int key) {
        presses.releaseKey(key);
        releaseInspect(key);
    }

    void tick() {
        input.tick(minecraft);
        // 其他界面或模组可能消费松开事件，不能让临时查看一直占用指针。
        if (inspectKey != null && !CardShortcut.stillHeld(minecraft.getWindow().getWindow(), inspectKey)) {
            inspectKey = null;
        }
        syncInput();
    }

    void release() {
        manage.close();
        mode = CardInputMode.VANILLA;
        pointer.update(mode);
        inspectKey = null;
        recenter.cancel();
        input.releaseCursor(minecraft);
    }
}
