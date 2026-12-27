package dev.gameplat.common.client.doudizhu;

import com.mojang.blaze3d.platform.InputConstants;
import dev.gameplat.common.client.ClientRoom;
import dev.gameplat.common.client.TableInput;
import dev.gameplat.common.client.doudizhu.MatchLayout.Box;
import dev.gameplat.common.client.input.CardShortcut;
import dev.gameplat.common.client.ui.UiButton;
import dev.gameplat.common.client.ui.UiFrame;
import dev.gameplat.common.client.ui.UiText;
import dev.gameplat.common.game.doudizhu.network.DoudizhuView;
import dev.gameplat.common.game.doudizhu.network.Management;
import dev.gameplat.engine.games.doudizhu.cards.PokerCard;
import dev.gameplat.engine.games.doudizhu.round.Action;
import net.minecraft.Util;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.List;

import static dev.gameplat.common.client.doudizhu.MatchHud.text;
import static dev.gameplat.common.game.doudizhu.network.Management.*;

/** 仅在有决策、手动管理或结算时接管输入。所有实际牌局变更等待服务端回包。 */
public final class DoudizhuScreen extends Screen {
    @FunctionalInterface
    public interface SendAction { void send(DoudizhuView view, Action action, List<PokerCard> cards); }
    @FunctionalInterface
    public interface Manage { void send(DoudizhuView view, Management kind, int seat); }

    @FunctionalInterface
    private interface HitTarget { boolean contains(double x, double y); }

    private record Button(HitTarget bounds, Runnable click) {
        Button(Box box, Runnable click) { this(box::contains, click); }
    }

    private final TableInput input = new TableInput();
    private final PokerFocus focus = new PokerFocus();
    private final ScoreSheet scores = new ScoreSheet();
    private final MatchInput match = DoudizhuClient.INPUT;
    private final SendAction action;
    private final Manage manage;
    private final List<Button> buttons = new ArrayList<>();
    private DoudizhuView shown;
    private long lastClick = Long.MIN_VALUE;
    private int mouseX, mouseY;
    private long warnUntil;
    private double lastX, lastY;

    public DoudizhuScreen(SendAction action, Manage manage) {
        super(Component.translatable("game.pekora_game_plat.doudizhu"));
        this.action = action;
        this.manage = manage;
    }

    public long lastLeftClick() { return lastClick; }
    @Override public boolean isPauseScreen() { return false; }
    @Override
    public void tick() {
        if (foreground()) input.tick(minecraft);
    }

    private boolean foreground() {
        if (minecraft.screen != this || !minecraft.isWindowActive() || minecraft.getOverlay() != null) {
            focus.interrupt();
            shown = null;
            match.cancelDrag();
            input.releaseCursor(minecraft);
            return false;
        }
        focus.resume(Util.getMillis());
        return true;
    }

    @Override public void mouseMoved(double x, double y) {
        if (foreground()) input.move(minecraft, width, height, x, y);
    }

    @Override
    public boolean mouseDragged(double x, double y, int button, double dx, double dy) {
        if (foreground() && button == GLFW.GLFW_MOUSE_BUTTON_LEFT && !input.looking()) {
            DoudizhuClient.visible(minecraft).ifPresent(view ->
                    match.drag(view, new MatchLayout(width, height).dragIndex(view.hand().size(), x)));
        }
        return true;
    }

    @Override
    public boolean mouseReleased(double x, double y, int button) {
        input.release(minecraft, button);
        DoudizhuClient.releaseInspect(~button);
        if (foreground() && button == GLFW.GLFW_MOUSE_BUTTON_LEFT) {
            DoudizhuClient.visible(minecraft).ifPresentOrElse(view -> {
                match.releaseDrag(view);
                warnUntil = match.splitsBomb(view) ? Util.getMillis() + 1300 : 0;
            }, match::cancelDrag);
        }
        return true;
    }

    @Override
    protected void init() {
        shown = null;
        match.cancelDrag();
        input.init(minecraft);
        focus.escapeHeld(InputConstants.isKeyDown(minecraft.getWindow().getWindow(), GLFW.GLFW_KEY_ESCAPE));
    }

    @Override
    public void removed() {
        match.cancelDrag();
        DoudizhuClient.endInspect();
        input.releaseCursor(minecraft);
        buttons.clear();
        shown = null;
    }

    @Override
    public void render(GuiGraphics g, int x, int y, float partialTick) {
        buttons.clear();
        if (!foreground()) return;
        shown = DoudizhuClient.visible(minecraft).filter(match::pointer).orElse(null);
        if (shown == null) return;
        mouseX = input.looking() ? -1 : x;
        mouseY = input.looking() ? -1 : y;
        if (!shown.points().isEmpty()) {
            settlement(g, shown);
            return;
        }
        if (shown.self() >= 0) MatchHud.draw(g, font, shown, match, new MatchLayout(width, height), mouseX, mouseY);
        if (match.menu()) {
            if (match.confirmation() != null) confirmation(g, shown, match.confirmation());
            else menu(g, shown);
            return;
        }
        if (shown.canClear() || shown.canYield()) {
            buttons.add(new Button(MatchHud.gear(g, font, width, mouseX, mouseY), match::openMenu));
        }
        decisions(g, shown);
        if (Util.getMillis() < warnUntil && match.splitsBomb(shown)) {
            g.drawCenteredString(font, text("split"), width / 2, new MatchLayout(width, height).action(1, 0).y() - 13, 0xFFFF9C41);
        }
    }

    private void decisions(GuiGraphics g, DoudizhuView view) {
        var layout = new MatchLayout(width, height);
        if (view.canResume()) {
            button(g, layout.action(1, 0), text("resume"), UiButton.PRIMARY, true,
                    () -> {
                        if (view.needsMaidReplacement()) match.confirm(RESUME_WITH_REPLACEMENT, -1);
                        else manage.send(view, RESUME, -1);
                    });
            return;
        }
        var choices = MatchInput.choices(view);
        for (int index = 0; index < choices.size(); index++) {
            var choice = choices.get(index);
            boolean play = choice == Action.PLAY;
            var style = index == choices.size() - 1 ? UiButton.PRIMARY : UiButton.SECONDARY;
            var bounds = layout.action(choices.size(), index);
            boolean enabled = !play || match.canPlay(view);
            button(g, bounds, text(choice.name()), style, enabled,
                    () -> action.send(view, choice, play ? match.selected() : List.of()));
            if (!enabled && bounds.contains(mouseX, mouseY)) {
                g.renderTooltip(font, text(match.disabledReason(view)), mouseX, mouseY);
            }
        }
    }

    private void button(GuiGraphics g, Box box, Component label, UiButton style, boolean enabled, Runnable handler) {
        style.draw(g, font, label, box.x(), box.y(), box.w(), box.h(), enabled, box.contains(mouseX, mouseY));
        if (enabled) buttons.add(new Button(box, handler));
    }

    private void menu(GuiGraphics g, DoudizhuView view) {
        int count = view.replacements().size() + (view.canYield() ? 1 : 0) + (view.canClear() ? 1 : 0) + 1;
        int x = width / 2 - 87, h = 35 + count * 24, y = (height - h) / 2;
        UiFrame.LINEN.draw(g, x - 10, y, 194, h);
        UiText.title(g, font, text("menu"), x, y + 10, 174);
        y += 26;
        for (int seat : view.replacements()) {
            button(g, new Box(x, y, 174, 20), text("take_over", target(view, seat)), UiButton.PRIMARY, true,
                    () -> match.confirm(TAKE_OVER, seat));
            y += 24;
        }
        if (view.canYield()) {
            button(g, new Box(x, y, 174, 20), text("yield"), UiButton.DANGER, true,
                    () -> match.confirm(YIELD, -1));
            y += 24;
        }
        if (view.canClear()) {
            button(g, new Box(x, y, 174, 20), text("clear"), UiButton.DANGER, true,
                    () -> match.confirm(CLEAR, -1));
            y += 24;
        }
        button(g, new Box(x, y, 174, 20), text("back"), UiButton.SECONDARY, true, () -> back(view));
    }

    private String target(DoudizhuView view, int seat) {
        return view.board().seats().stream().filter(s -> s.id() == seat).findFirst().map(MatchHud::name)
                .orElseThrow();
    }

    private void confirmation(GuiGraphics g, DoudizhuView view, MatchInput.Confirmation pending) {
        int x = width / 2 - 128, y = height / 2 - 54;
        UiFrame.LINEN.draw(g, x, y, 256, 108);
        var question = switch (pending.kind()) {
            case TAKE_OVER -> text("confirm_take_over", target(view, pending.seat()));
            case RESUME_WITH_REPLACEMENT -> Component.translatable("gui.pekora_game_plat.confirm_replace_maid");
            default -> text("confirm_" + pending.kind().name());
        };
        g.drawWordWrap(font, question, x + 13, y + 14, 230, UiText.INK);
        if (pending.kind() == TAKE_OVER) {
            int id = pending.seat();
            var label = MatchHud.role(view.board(), id).copy();
            SeatDisplay.amount(view.board(), id).ifPresent(value ->
                    label.append("  " + SeatRing.amount(view.board(), id, value)));
            UiText.title(g, font, label, x, y + 57, 256);
        }
        button(g, new Box(x + 19, y + 76, 104, 20), text("cancel"), UiButton.SECONDARY, true, match::cancel);
        var style = pending.kind() == RESUME_WITH_REPLACEMENT ? UiButton.PRIMARY : UiButton.DANGER;
        button(g, new Box(x + 133, y + 76, 104, 20), text("confirm"), style, true, () -> {
            manage.send(view, pending.kind(), pending.seat());
            // 接替挂载可能被保护模组拒绝，等本人视图到达再切换界面。
            if (view.self() < 0) match.cancel();
            else match.closeMenu();
        });
    }

    private void settlement(GuiGraphics g, DoudizhuView view) {
        scores.frame(view.board(), width, height, Util.getMillis()).ifPresent(frame -> {
            frame.draw(g, font, view, mouseX, mouseY);
            // 点击只认刚才绘制的那一帧，不能按鼠标事件到达时的动画进度重新计算。
            buttons.add(new Button(frame::onReturn, () -> back(view)));
        });
    }

    private void back(DoudizhuView view) {
        switch (match.back(view)) {
            case DISMISS -> {
                if (!view.points().isEmpty()) ClientRoom.returnToTable(view.board().tableId());
                manage.send(view, CLOSE, -1);
                DoudizhuClient.dismiss();
                minecraft.setScreen(null);
            }
            case HANDLED -> {
                if (!match.pointer(view)) minecraft.setScreen(null);
            }
            case VANILLA -> minecraft.setScreen(new PauseScreen(true));
        }
    }

    @Override
    public boolean keyReleased(int key, int scan, int modifiers) {
        if (key == GLFW.GLFW_KEY_ESCAPE) focus.escapeHeld(false);
        return super.keyReleased(key, scan, modifiers);
    }

    @Override
    public boolean keyPressed(int key, int scan, int modifiers) {
        if (!foreground()) return true;
        if (key == GLFW.GLFW_KEY_ESCAPE) {
            if (focus.pressEscape()) DoudizhuClient.visible(minecraft).ifPresent(this::back);
            shown = null;
            return true;
        }
        return input.openVanillaScreen(minecraft, key, scan)
                || CardShortcut.keyboard(key, scan) == CardShortcut.RECENTER && DoudizhuClient.recenter(minecraft)
                || super.keyPressed(key, scan, modifiers);
    }

    @Override
    public boolean mouseClicked(double x, double y, int button) {
        if (!foreground() || !focus.acceptClick(Util.getMillis())) return true;
        if (CardShortcut.mouse(button) == CardShortcut.RECENTER && DoudizhuClient.recenter(minecraft)) return true;
        if (button == GLFW.GLFW_MOUSE_BUTTON_RIGHT) match.cancelDrag();
        if (input.consume(minecraft, x, y, button)) return true;
        // 新决策到达但尚未绘制时，不能把上一个按钮的点击送到新决策或新的确认框。
        var view = shown;
        if (view == null || DoudizhuClient.visible(minecraft).filter(live -> match.acceptsClick(view, live)).isEmpty()) {
            return true;
        }
        shown = null;
        long now = Util.getMillis();
        boolean repeated = now < lastClick + 250 && Math.abs(x - lastX) <= 4 && Math.abs(y - lastY) <= 4;
        lastClick = now;
        lastX = x;
        lastY = y;
        for (var entry : buttons) {
            if (entry.bounds().contains(x, y)) {
                if (!repeated) entry.click().run();
                return true;
            }
        }
        if (match.selectable(view)) {
            new MatchLayout(width, height).hit(view.hand(), match, x, y)
                    .ifPresent(card -> match.startDrag(view, view.hand().indexOf(card)));
        }
        return true;
    }
}
