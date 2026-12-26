package dev.gameplat.common.client.colorcards.screen;

import dev.gameplat.common.client.ClientColorCards;
import dev.gameplat.common.client.colorcards.hand.HandSelection;
import dev.gameplat.common.client.colorcards.input.CardInputMode;
import dev.gameplat.common.client.colorcards.input.EscapeAction;
import dev.gameplat.common.client.colorcards.ring.TurnRing;
import dev.gameplat.common.client.colorcards.screen.ColorCardsUiLayout.Button;
import dev.gameplat.common.client.colorcards.screen.ColorCardsUiLayout.ButtonKind;
import dev.gameplat.common.game.colorcards.network.request.ColorCardsActionRequest;
import dev.gameplat.common.game.colorcards.network.request.ColorCardsManageRequest;
import dev.gameplat.common.game.colorcards.view.ColorCardsSnapshot;
import dev.gameplat.common.world.seat.SeatEntity;
import dev.gameplat.engine.games.colorcards.view.ColorCardsView.Action;
import dev.gameplat.engine.games.colorcards.view.ColorCardsView.Table;
import net.minecraft.Util;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import org.lwjgl.glfw.GLFW;

import java.util.UUID;
import java.util.function.Consumer;

import static dev.gameplat.common.client.colorcards.screen.ScreenStyle.*;

/**
 * 四色牌简易对局与独立结算界面。
 * 保留世界视角不暂停游戏；等待时自由环顾，操作时按住右键环顾、Esc 逐层退回原版菜单、
 * 背包/聊天优先让位，所有动作均通过服务端确认后再更新手牌。
 */
public final class ColorCardsScreen extends Screen {
    private final Consumer<ColorCardsActionRequest> sendAction;
    private final Consumer<ColorCardsManageRequest> sendManage;
    private final Runnable stopWatching;
    private final CloverMotion clover = new CloverMotion();
    private final SettlementPanel settlement = new SettlementPanel();
    private final TurnRing ring = ClientColorCards.display().ring;
    private final HandSelection selection = ClientColorCards.display().selection;
    private final HandPanel hand = ClientColorCards.display().hand;
    private final ManagePanel manage;
    private final CardControls controls;

    public ColorCardsScreen(Consumer<ColorCardsActionRequest> sendAction,
                            Consumer<ColorCardsManageRequest> sendManage,
                            Runnable stopWatching, Integer inspectKey) {
        super(Component.translatable("game.pekora_game_plat.color_cards"));
        this.sendAction = sendAction;
        this.sendManage = sendManage;
        this.manage = new ManagePanel(sendManage);
        this.controls = new CardControls(this, manage, inspectKey);
        this.stopWatching = stopWatching;
    }

    public long lastLeftClick() {
        return controls.lastLeftClick();
    }

    public boolean managing() {
        return manage.open();
    }

    public boolean inspecting() {
        return controls.inspecting();
    }

    @Override
    protected void init() {
        controls.init(minecraft);
        hand.dismissDescription();
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        if (!controls.syncInput()) return;
        // 本帧传入的仍可能是环顾期间的虚拟坐标。
        if (controls.awaitingMove()) mouseX = mouseY = -1;
        var snapshotOpt = ClientColorCards.current();
        if (snapshotOpt.isEmpty()) {
            hand.reset();
            return;
        }
        var snapshot = snapshotOpt.get();
        selection.sync(snapshot);
        controls.presented(snapshot);

        if (snapshot.settlement().isPresent()) {
            hand.reset();
            settlement.renderSettlement(font, g, snapshot, minecraft.player.getUUID(),
                    settlementExit(snapshot), mouseX, mouseY);
            return;
        }
        if (snapshot.table().isEmpty()) {
            hand.reset();
            return;
        }
        renderMatch(g, snapshot, snapshot.table().get(), mouseX, mouseY);
        if (controls.mode() != CardInputMode.FREE_LOOK) {
            manage.renderManageBar(font, width, controls.looking(), g, snapshot, mouseX, mouseY);
        }
    }

    private void renderMatch(GuiGraphics g, ColorCardsSnapshot snapshot, Table table, int mouseX, int mouseY) {
        var panel = new MatchPanel(font, width, controls.looking());
        var preview = selection.evaluate(snapshot);
        ring.draw(g, font, snapshot, preview);

        var personalOpt = snapshot.personal();
        if (personalOpt.isEmpty()) {
            hand.reset();
            // 旁观时只在查看模式显示退出入口。自由环顾不显示无效按钮。
            if (controls.mode() == CardInputMode.INSPECT && !controls.looking()) {
                Button exit = ColorCardsUiLayout.exitSpectatingButton(width, height);
                drawButton(font, g, exit, buttonLabel(exit, snapshot), exit.contains(mouseX, mouseY));
            }
            if (manage.confirming()) manage.renderConfirmModal(font, width, height, controls.looking(), g, snapshot, mouseX, mouseY);
            return;
        }

        boolean blocked = controls.looking() || manage.open() || controls.mode() == CardInputMode.FREE_LOOK;
        boolean waiting = !table.paused() && personalOpt.get().decision().isEmpty();
        var sample = hand.sample(snapshot, preview, width, height, mouseX, mouseY, blocked,
                waiting && controls.mode() == CardInputMode.FREE_LOOK);
        if (!waiting && !manage.open()) {
            panel.renderActions(g, snapshot, table, sample, mouseX, mouseY);
        }
        if (!manage.open()) {
            clover.draw(g, sample.frame().layout().pages().area().wheel(), snapshot,
                    ClientColorCards.alreadySubmitted(snapshot), mouseX, mouseY, !controls.looking(), Util.getMillis());
        }
        hand.draw(g, font, sample);
        if (!waiting && !manage.open()) hand.drawNotice(g, font, sample);
        if (manage.confirming()) {
            manage.renderConfirmModal(font, width, height, controls.looking(), g, snapshot, mouseX, mouseY);
        }
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (!controls.allowMouse(mouseX, mouseY, button)) return true;
        hand.dismissDescription();
        var snapshot = ClientColorCards.current().orElseThrow();
        selection.sync(snapshot);

        if (snapshot.settlement().isPresent()) {
            var box = ColorCardsUiLayout.settlementBox(width, height, snapshot.settlement().get().entries().size());
            if (box.closeButton().contains(mouseX, mouseY)) {
                closeSettlement();
            }
            return true;
        }
        if (snapshot.table().isEmpty()) return true;
        if (manage.click(snapshot, width, height, mouseX, mouseY)) {
            // 退层后的同一位置可能恰好是下一层按钮，必须等新画面出现。
            controls.selectionCleared(true);
            controls.syncInput();
            return true;
        }

        if (snapshot.personal().isEmpty()) {
            if (controls.mode() == CardInputMode.INSPECT
                    && ColorCardsUiLayout.exitSpectatingButton(width, height).contains(mouseX, mouseY)) {
                exitSpectating();
            }
            return true;
        }

        var preview = selection.evaluate(snapshot);
        var presented = hand.presented();
        if (presented == null) return true;
        var handFrame = presented.frame();
        var handLayout = handFrame.layout();
        // 手牌和翻页控件共用局部坐标。按钮与选色盘始终使用屏幕坐标。
        double localX = presented.transform().localX(mouseX);
        double localY = presented.transform().localY(mouseY);
        if (hand.page(handLayout, localX, localY)) return true;

        var pausedBtn = ColorCardsUiLayout.pausedActionButton(width, handLayout.baseY(), snapshot);
        if (controls.mode() == CardInputMode.POINTER && pausedBtn.isPresent() && pausedBtn.get().contains(mouseX, mouseY)) {
            sendManage.accept(ColorCardsManageRequest.from(snapshot, ColorCardsManageRequest.Kind.RESUME, -1));
            return true;
        }

        if (!controls.mode().allowsCardAction(snapshot, minecraft.player.getUUID())
                || ClientColorCards.alreadySubmitted(snapshot)) return true;
        var choice = ColorWheel.decision(snapshot);
        if (choice.isPresent()) {
            var decision = choice.get();
            ColorWheel.choice(handLayout.pages().area().wheel(), decision, mouseX, mouseY)
                    .ifPresent(color -> {
                        submit(ColorCardsActionRequest.chooseColor(snapshot.tableId(), decision.token(), color));
                        clover.pick(snapshot.tableId(), decision.token(), color, Util.getMillis());
                    });
            return true;
        }
        var buttons = ColorCardsUiLayout.actionButtons(width, handLayout.baseY(), snapshot, preview);
        var hitBtn = ColorCardsUiLayout.hitButton(buttons, mouseX, mouseY);
        if (hitBtn.isPresent()) {
            handleButtonClick(snapshot, hitBtn.get(), preview);
            return true;
        }

        if (CardInputMode.automatic(snapshot)) return true;
        handFrame.clickTarget(localX, localY).ifPresent(slot -> {
            if (!selection.toggle(snapshot, slot.card())) hand.invalid(slot.card().id());
        });
        return true;
    }

    private void handleButtonClick(ColorCardsSnapshot snapshot, Button button, HandSelection.Preview preview) {
        if (!button.enabled()) return;
        if (button.kind() == ButtonKind.CLEAR_SELECTION) {
            selection.clear();
            controls.selectionCleared(true);
            return;
        }
        var decisionOpt = snapshot.personal().flatMap(p -> p.decision());
        if (decisionOpt.isEmpty()) return;
        var token = decisionOpt.get().token();
        UUID tableId = snapshot.tableId();
        switch (button.kind()) {
            case CONFIRM_PLAY -> {
                if (preview.canSubmit()) {
                    submit(ColorCardsActionRequest.play(tableId, token, selection.selectedIds()));
                }
            }
            case DRAW -> submit(ColorCardsActionRequest.simple(tableId, token, Action.DRAW));
            case PASS_EMPTY -> submit(ColorCardsActionRequest.simple(tableId, token, Action.PASS_EMPTY));
            case PASS_BONUS -> submit(ColorCardsActionRequest.simple(tableId, token, Action.PASS_BONUS));
            case ACCEPT_LIGHTNING -> submit(
                    ColorCardsActionRequest.simple(tableId, token, Action.ACCEPT_LIGHTNING));
            case ACCEPT_PENALTY -> submit(
                    ColorCardsActionRequest.simple(tableId, token, Action.ACCEPT_PENALTY));
            case CLEAR_SELECTION, CLOSE_SETTLEMENT, EXIT_SPECTATING, RESUME_MATCH,
                    YIELD_SEAT, CLEAR_MATCH, TAKE_OVER_SEAT, CONFIRM_MANAGE, CANCEL_MANAGE -> { }
        }
    }

    private void submit(ColorCardsActionRequest request) {
        ClientColorCards.prepare(request).ifPresent(sendAction);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double delta) {
        // 展开时吞掉滚轮，收起后由原版自行处理。
        return true;
    }

    @Override
    public void mouseMoved(double x, double y) {
        controls.mouseMoved(x, y);
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        controls.mouseReleased(mouseX, mouseY, button);
        selection.sync(ClientColorCards.current().orElse(null));
        return true;
    }

    @Override
    public boolean keyPressed(int key, int scan, int modifiers) {
        if (!controls.allowKey(key)) return true;
        if (key == GLFW.GLFW_KEY_ESCAPE) {
            var snapshot = ClientColorCards.current();
            selection.sync(snapshot.orElse(null));
            switch (EscapeAction.resolve(manage.open(), snapshot.flatMap(ColorCardsSnapshot::settlement).isPresent(),
                    selection.hasSelection(), controls.mode() == CardInputMode.POINTER)) {
                case CANCEL_MANAGE -> {
                    manage.cancel();
                    controls.selectionCleared(false);
                    controls.syncInput();
                }
                case CLOSE_SETTLEMENT -> closeSettlement();
                case CLEAR_SELECTION -> {
                    selection.clear();
                    controls.selectionCleared(false);
                }
                case FOLD_DECISION -> {
                    if (ClientColorCards.fold()) minecraft.setScreen(null);
                }
                // 直接切换，避免中途抓回鼠标。菜单关闭后按最新快照重新决定前台。
                case OPEN_MENU -> minecraft.setScreen(new PauseScreen(true));
            }
            return true;
        }
        return controls.keyPressed(key, scan) || super.keyPressed(key, scan, modifiers);
    }

    @Override
    public boolean keyReleased(int key, int scan, int modifiers) {
        controls.keyReleased(key);
        return super.keyReleased(key, scan, modifiers);
    }

    @Override
    public void tick() {
        controls.tick();
    }

    @Override
    public void removed() {
        controls.release();
    }

    private SettlementExit settlementExit(ColorCardsSnapshot snapshot) {
        return SettlementExit.resolve(snapshot, minecraft.player.getUUID(),
                minecraft.player.getVehicle() instanceof SeatEntity);
    }

    private void exitSpectating() {
        stopWatching.run();
        ClientColorCards.exitSpectating();
        minecraft.setScreen(null);
    }

    private void closeSettlement() {
        var snapshot = ClientColorCards.current().orElseThrow();
        settlementExit(snapshot).close(snapshot, stopWatching);
        minecraft.setScreen(null);
    }
}
