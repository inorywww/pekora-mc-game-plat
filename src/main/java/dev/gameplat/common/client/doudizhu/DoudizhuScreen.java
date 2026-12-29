package dev.gameplat.common.client.doudizhu;

import dev.gameplat.common.client.ClientRoom;
import dev.gameplat.common.client.TableInput;
import dev.gameplat.common.client.doudizhu.MatchLayout.Box;
import dev.gameplat.common.client.input.CardShortcut;
import dev.gameplat.common.client.input.ScreenPresses;
import dev.gameplat.common.client.input.TableScreen;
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
import net.minecraft.network.chat.Component;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.List;

import static dev.gameplat.common.client.doudizhu.MatchHud.text;
import static dev.gameplat.common.game.doudizhu.network.Management.*;

/** 仅在有决策、手动管理或结算时接管输入。所有实际牌局变更等待服务端回包。 */
public final class DoudizhuScreen extends TableScreen {
    @FunctionalInterface
    public interface SendAction { void send(DoudizhuView view, Action action, List<PokerCard> cards); }
    @FunctionalInterface
    public interface Manage { void send(DoudizhuView view, Management kind, int seat); }

    @FunctionalInterface
    private interface HitTarget { boolean contains(double x, double y); }

    private enum Control { GEAR, BACK, CANCEL, CONFIRM, RETURN }
    private record Button(Object key, HitTarget bounds, Runnable click) {}

    private final TableInput input = new TableInput();
    private final ScoreSheet scores = new ScoreSheet();
    private final MatchInput match = DoudizhuClient.INPUT;
    private final SendAction action;
    private final Manage manage;
    private final List<Button> buttons = new ArrayList<>();
    private DoudizhuView shown;
    private MatchInput.Press held;
    private long lastClick = Long.MIN_VALUE;
    private int mouseX, mouseY;
    private long warnUntil;
    private double lastX, lastY;

    public DoudizhuScreen(SendAction action, Manage manage) {
        super(Component.translatable("game.pekora_game_plat.doudizhu"));
        this.action = action;
        this.manage = manage;
    }

    @Override
    public void tick() {
        if (foreground()) input.tick(minecraft);
    }

    @Override
    protected void interrupted() {
        shown = null;
        match.cancelDrag();
        input.releaseCursor(minecraft);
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
        super.mouseReleased(x, y, button);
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
        super.init();
        shown = null;
        match.cancelDrag();
        input.init(minecraft);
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
        if (buttonHeld() && (shown == null || !match.acceptsRelease(held, shown))) cancelButton();
        if (!buttonHeld()) held = null;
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
            var gear = MatchHud.gear(g, font, width, mouseX, mouseY, buttonDown(Control.GEAR));
            buttons.add(new Button(Control.GEAR, gear::contains, match::openMenu));
        }
        decisions(g, shown);
        if (Util.getMillis() < warnUntil && match.splitsBomb(shown)) {
            g.drawCenteredString(font, text("split"), width / 2, new MatchLayout(width, height).action(1, 0).y() - 13, 0xFFFF9C41);
        }
    }

    private void decisions(GuiGraphics g, DoudizhuView view) {
        var layout = new MatchLayout(width, height);
        if (view.canResume()) {
            button(g, RESUME, layout.action(1, 0), text("resume"), UiButton.PRIMARY, true,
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
            button(g, choice, bounds, text(choice.name()), style, enabled,
                    () -> action.send(view, choice, play ? match.selected() : List.of()));
            if (!enabled && bounds.contains(mouseX, mouseY)) {
                g.renderTooltip(font, text(match.disabledReason(view)), mouseX, mouseY);
            }
        }
    }

    private void button(GuiGraphics g, Object key, Box box, Component label, UiButton style, boolean enabled, Runnable handler) {
        style.draw(g, font, label, box.x(), box.y(), box.w(), box.h(), enabled, box.contains(mouseX, mouseY), buttonDown(key));
        if (enabled) buttons.add(new Button(key, box::contains, handler));
    }

    private void menu(GuiGraphics g, DoudizhuView view) {
        int count = view.replacements().size() + (view.canYield() ? 1 : 0) + (view.canClear() ? 1 : 0) + 1;
        int x = width / 2 - 87, h = 35 + count * 24, y = (height - h) / 2;
        UiFrame.LINEN.draw(g, x - 10, y, 194, h);
        UiText.title(g, font, text("menu"), x, y + 10, 174);
        y += 26;
        for (int seat : view.replacements()) {
            button(g, seat, new Box(x, y, 174, 20), text("take_over", target(view, seat)), UiButton.PRIMARY, true,
                    () -> match.confirm(TAKE_OVER, seat));
            y += 24;
        }
        if (view.canYield()) {
            button(g, YIELD, new Box(x, y, 174, 20), text("yield"), UiButton.DANGER, true,
                    () -> match.confirm(YIELD, -1));
            y += 24;
        }
        if (view.canClear()) {
            button(g, CLEAR, new Box(x, y, 174, 20), text("clear"), UiButton.DANGER, true,
                    () -> match.confirm(CLEAR, -1));
            y += 24;
        }
        button(g, Control.BACK, new Box(x, y, 174, 20), text("back"), UiButton.SECONDARY, true, () -> back(view));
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
        button(g, Control.CANCEL, new Box(x + 19, y + 76, 104, 20), text("cancel"), UiButton.SECONDARY, true, match::cancel);
        var style = pending.kind() == RESUME_WITH_REPLACEMENT ? UiButton.PRIMARY : UiButton.DANGER;
        button(g, Control.CONFIRM, new Box(x + 133, y + 76, 104, 20), text("confirm"), style, true, () -> {
            manage.send(view, pending.kind(), pending.seat());
            // 接替挂载可能被保护模组拒绝，等本人视图到达再切换界面。
            if (view.self() < 0) match.cancel();
            else match.closeMenu();
        });
    }

    private void settlement(GuiGraphics g, DoudizhuView view) {
        scores.frame(view.board(), width, height, Util.getMillis()).ifPresent(frame -> {
            frame.draw(g, font, view, mouseX, mouseY, buttonDown(Control.RETURN));
            // 点击只认刚才绘制的那一帧，不能按鼠标事件到达时的动画进度重新计算。
            buttons.add(new Button(Control.RETURN, frame::onReturn, () -> back(view)));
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
    protected boolean onKey(int key, int scan) {
        if (key == GLFW.GLFW_KEY_ESCAPE) {
            DoudizhuClient.visible(minecraft).ifPresent(this::back);
            shown = null;
            return true;
        }
        return input.openVanillaScreen(minecraft, key, scan)
                || CardShortcut.keyboard(key, scan) == CardShortcut.RECENTER && DoudizhuClient.recenter(minecraft);
    }

    @Override
    protected boolean onClick(double x, double y, int button) {
        if (CardShortcut.mouse(button) == CardShortcut.RECENTER && DoudizhuClient.recenter(minecraft)) return true;
        if (button == GLFW.GLFW_MOUSE_BUTTON_RIGHT) match.cancelDrag();
        if (input.consume(minecraft, x, y, button)) return true;
        // 新决策到达但尚未绘制时，不能把上一个按钮的点击送到新决策或新的确认框。
        var view = shown;
        if (view == null || DoudizhuClient.visible(minecraft).filter(live -> match.acceptsClick(view, live)).isEmpty()) {
            return true;
        }
        long now = Util.getMillis();
        boolean repeated = now < lastClick + ScreenPresses.DOUBLE_CLICK_MS
                && Math.abs(x - lastX) <= 4 && Math.abs(y - lastY) <= 4;
        for (var entry : buttons) {
            if (entry.bounds().contains(x, y)) {
                if (!repeated) {
                    held = match.press(view);
                    var key = entry.key();
                    armButton(key, (upX, upY) -> release(key, upX, upY));
                }
                return true;
            }
        }
        shown = null;
        lastClick = now;
        lastX = x;
        lastY = y;
        if (match.selectable(view)) {
            new MatchLayout(width, height).hit(view.hand(), match, x, y)
                    .ifPresent(card -> match.startDrag(view, view.hand().indexOf(card)));
        }
        return true;
    }

    private void release(Object key, double x, double y) {
        var live = DoudizhuClient.visible(minecraft).orElse(null);
        if (input.looking() || shown == null || live == null || !match.acceptsRelease(held, shown)
                || !match.acceptsRelease(held, live) || key == Action.PLAY && !match.canPlay(live)) return;
        // 使用最后绘制的有效按钮，包含结算放大后的实际边界，不重放按下时的回调。
        for (var entry : buttons) {
            if (!key.equals(entry.key()) || !entry.bounds().contains(x, y)) continue;
            shown = null;
            lastClick = Util.getMillis();
            lastX = x;
            lastY = y;
            entry.click().run();
            return;
        }
    }
}
