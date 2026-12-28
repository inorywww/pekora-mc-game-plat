package dev.gameplat.common.client.texasholdem;

import dev.gameplat.common.client.ClientRoom;
import dev.gameplat.common.client.TableInput;
import dev.gameplat.common.client.input.CardShortcut;
import dev.gameplat.common.client.input.TableScreen;
import dev.gameplat.common.client.ui.UiButton;
import dev.gameplat.common.client.ui.UiFrame;
import dev.gameplat.common.client.ui.UiText;
import dev.gameplat.common.game.texasholdem.network.HoldemRequest;
import dev.gameplat.common.game.texasholdem.network.HoldemState;
import dev.gameplat.engine.games.texasholdem.betting.BetDecision;
import dev.gameplat.engine.games.texasholdem.betting.BetOptions;
import net.minecraft.Util;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;

import static dev.gameplat.common.client.texasholdem.HoldemHud.text;
import static dev.gameplat.common.client.ui.UiButton.*;
import static dev.gameplat.common.game.texasholdem.network.HoldemRequest.Kind.CLEAR;
import static dev.gameplat.common.game.texasholdem.network.HoldemRequest.Kind.CLOSE;
import static dev.gameplat.common.game.texasholdem.network.HoldemRequest.Kind.CONFIRM_CLEAR;
import static dev.gameplat.common.game.texasholdem.network.HoldemRequest.Kind.CONFIRM_REPLACE;
import static dev.gameplat.common.game.texasholdem.network.HoldemRequest.Kind.RESUME;
import static dev.gameplat.engine.games.texasholdem.betting.BetDecision.Action.*;

/** 仅命中上一帧的合法按钮。滑条和数字框同样绑定当前决定，切换窗口后不可沿用旧确认。 */
public final class HoldemScreen extends TableScreen {
    private record Button(int x, int y, int width, Runnable click) {
        boolean contains(double px, double py) {
            return px >= x && px < x + width && py >= y && py < y + 20;
        }
    }

    private final Consumer<HoldemRequest> send;
    private final TableInput look = new TableInput();
    private final HoldemInput input = new HoldemInput();
    private final List<Button> buttons = new ArrayList<>();
    private int mouseX, mouseY;

    public HoldemScreen(Consumer<HoldemRequest> send) {
        super(Component.translatable("game.pekora_game_plat.texas_holdem"));
        this.send = send;
    }

    @Override
    protected void init() {
        super.init();
        interrupted();
        look.init(minecraft);
    }

    @Override
    protected void interrupted() {
        buttons.clear();
        input.sync(null);
        look.releaseCursor(minecraft);
    }

    @Override
    public void removed() {
        interrupted();
        HoldemClient.stopInspect();
    }

    @Override
    public void tick() {
        if (foreground()) look.tick(minecraft);
    }

    @Override
    public void mouseMoved(double x, double y) {
        if (foreground()) look.move(minecraft, width, height, x, y);
    }

    @Override
    public boolean mouseDragged(double x, double y, int button, double dx, double dy) {
        if (foreground() && button == GLFW.GLFW_MOUSE_BUTTON_LEFT && !look.looking() && live() != null
                && input.amount() != null && input.amount().dragging()) {
            slide(x);
            buttons.clear();
        }
        return true;
    }

    @Override
    public boolean mouseReleased(double x, double y, int button) {
        super.mouseReleased(x, y, button);
        look.release(minecraft, button);
        HoldemClient.releaseInspect(~button);
        if (button == GLFW.GLFW_MOUSE_BUTTON_LEFT && input.amount() != null && input.amount().dragging()) {
            input.amount().blur();
        }
        return true;
    }

    @Override
    public boolean keyReleased(int key, int scan, int modifiers) {
        HoldemClient.releaseInspect(key);
        return super.keyReleased(key, scan, modifiers);
    }

    @Override
    public void render(GuiGraphics g, int x, int y, float partialTick) {
        buttons.clear();
        if (!foreground()) return;
        var s = HoldemClient.visible(minecraft).filter(HoldemClient::pointer).orElse(null);
        input.sync(s);
        if (s == null) return;
        mouseX = look.looking() ? -1 : x;
        mouseY = look.looking() ? -1 : y;
        boolean dialog = s.managementDialog() || input.allIn();
        HoldemHud.draw(g, font, s, 0, false, dialog ? -1 : mouseX, dialog ? -1 : mouseY, input.amount() != null);
        if (HoldemClient.inspecting()) return;
        if (s.view().score().isPresent()) {
            button(g, width / 2 - 54, height - 34, 108, text("return"), PRIMARY, () -> close(s));
        } else if (s.confirmingReplacement()) {
            dialog(g, Component.translatable("gui.pekora_game_plat.confirm_replace_maid"), text("confirm_replace"),
                    () -> close(s), () -> send.accept(HoldemRequest.manage(s, CONFIRM_REPLACE)));
        } else if (s.confirming()) {
            dialog(g, text("warning"), text("confirm_clear"), () -> close(s),
                    () -> send.accept(HoldemRequest.manage(s, CONFIRM_CLEAR)));
        } else if (input.allIn()) {
            var a = s.decision().orElseThrow().amounts();
            dialog(g, text("payment", a.allInTo(), a.balance(), 0), text("confirm_all_in"),
                    input::back, () -> bet(ALL_IN, a.allInTo()));
        } else if (s.self() < 0 || s.decision().isEmpty() && !s.canResume()) {
            if (s.canClear()) {
                int x0 = width / 2 - 128, top = height / 2 - 36;
                UiFrame.LINEN.draw(g, x0, top, 256, 68);
                UiText.title(g, font, text("manage"), x0, top + 12, 256);
                button(g, x0 + 12, top + 38, 112, text("clear"), DANGER,
                        () -> send.accept(HoldemRequest.manage(s, CLEAR)));
                button(g, x0 + 132, top + 38, 112, text("cancel"), SECONDARY, () -> close(s));
            }
        } else {
            if (s.canClear()) button(g, width - 66, 4, 62, text("clear"), SECONDARY,
                    () -> send.accept(HoldemRequest.manage(s, CLEAR)));
            if (s.canResume()) button(g, width / 2 - 58, height / 2, 116, text("resume"), PRIMARY,
                    () -> {
                        // 提前恢复与确认按钮有交叠，不能让第二次连击确认替补。
                        if (s.needsMaidReplacement()) input.guardClick(Util.getMillis());
                        send.accept(HoldemRequest.manage(s, RESUME));
                    });
            else actions(g, s.decision().orElseThrow());
        }
    }

    private int span() { return Math.min(312, width - 94); }
    private int left() { return width - 6 - span(); }

    private void actions(GuiGraphics g, BetDecision decision) {
        if (input.amount() != null) {
            editor(g, decision.amounts());
            return;
        }
        var slots = HoldemInput.slots(decision);
        int w = span() / 3;
        if (slots.left() != null) {
            button(g, left(), height - 30, w - 2, text("fold"), SECONDARY, () -> bet(FOLD, 0));
        }
        if (slots.middle() == ALL_IN) {
            button(g, left() + w, height - 30, w - 2, text("all_in_call", decision.amounts().callCost()),
                    DANGER, input::confirmAllIn);
        } else {
            var label = slots.middle() == CHECK ? text("check") : text("call", decision.amounts().callCost());
            button(g, left() + w, height - 30, w - 2, label, PRIMARY, () -> bet(slots.middle(), 0));
        }
        if (slots.right() == ALL_IN) {
            button(g, left() + 2 * w, height - 30, w, text("all_in", decision.amounts().allInTo()),
                    DANGER, input::confirmAllIn);
        } else if (slots.right() != null) {
            button(g, left() + 2 * w, height - 30, w, text(slots.right() == BET ? "bet" : "raise"),
                    PRIMARY, () -> input.edit(slots.right()));
        }
    }

    private void editor(GuiGraphics g, BetOptions a) {
        var amount = input.amount();
        var preview = amount.preview();
        int x = left(), top = height - 30, end = x + span();
        UiFrame.COCOA.draw(g, x, top - 72, span(), 20);
        var label = preview.map(p -> text("payment", p.target(), p.cost(), p.remaining()))
                .orElseGet(() -> text("range", a.minRaiseTo(), a.allInTo()));
        g.drawCenteredString(font, label, x + span() / 2, top - 66, preview.isPresent() ? UiText.CREAM : 0xFFFFAC92);

        var shortcuts = a.shortcuts();
        for (int i = 0; i < shortcuts.size(); i++) {
            var choice = shortcuts.get(i);
            boolean all = choice.kind() == BetOptions.Kind.ALL_IN;
            var name = text(all ? "shortcut_all" : choice.kind().name().toLowerCase(Locale.ROOT));
            int start = x + i * span() / shortcuts.size();
            int w = x + (i + 1) * span() / shortcuts.size() - start;
            button(g, start, top - 48, w - 2, name.copy().append(" " + choice.target()),
                    all ? DANGER : input.target() == choice.target() ? PRIMARY : SECONDARY,
                    all ? () -> amount.pick(choice.target()) : () -> input.select(choice.target()));
        }
        int target = amount.target();
        boolean valid = preview.isPresent();
        button(g, x, top - 24, 28, Component.literal("-1"), SECONDARY,
                valid && target > a.minRaiseTo() ? () -> amount.pick(target - 1) : null);
        button(g, end - 84, top - 24, 28, Component.literal("+1"), SECONDARY,
                valid && target < a.allInTo() ? () -> amount.pick(target + 1) : null);

        int thumb = x + 32 + (int) Math.round(amount.fraction() * (span() - 120));
        g.fill(x + 31, top - 17, end - 87, top - 11, 0xFF123C34);
        g.fill(x + 31, top - 16, thumb, top - 12, 0xFF8DFFCD);
        g.fill(thumb - 3, top - 21, thumb + 3, top - 7, UiText.HONEY);
        buttons.add(new Button(x + 29, top - 24, span() - 114, () -> slide(mouseX)));
        UiFrame.LINEN.draw(g, end - 54, top - 24, 54, 20);
        if (amount.selected()) g.fill(end - 50, top - 20, end - 4, top - 8, 0xFF8DFFCD);
        if (amount.focused()) g.renderOutline(end - 54, top - 24, 54, 20, UiText.HONEY);
        String value = amount.value() + (amount.focused() && !amount.selected() ? "_" : "");
        g.drawString(font, value, end - 27 - font.width(value) / 2, top - 18, valid ? UiText.INK : UiText.RED, false);
        buttons.add(new Button(end - 54, top - 24, 54, amount::focus));

        int split = span() / 3;
        button(g, x, top, split - 2, text("back"), SECONDARY, input::back);
        boolean all = target == a.allInTo();
        var submit = !valid ? text("invalid") : text(all ? "all_in" : input.raise() == BET ? "bet_to" : "raise_to", target);
        button(g, x + split, top, span() - split, submit, all ? DANGER : PRIMARY,
                !valid ? null : all ? input::confirmAllIn : () -> bet(input.raise(), target));
    }

    private void slide(double x) {
        input.amount().slide((x - left() - 32) / (span() - 120));
    }

    private HoldemState live() {
        return HoldemClient.visible(minecraft).filter(HoldemClient::pointer).filter(input::matches).orElse(null);
    }

    private void bet(BetDecision.Action action, int target) {
        input.submit(live(), action, target, Util.getMillis()).ifPresent(send);
    }

    private void dialog(GuiGraphics g, Component question, Component confirm, Runnable cancel, Runnable accept) {
        int x = width / 2 - 128, y = height / 2 - 36;
        UiFrame.LINEN.draw(g, x, y, 256, 68);
        g.drawWordWrap(font, question, x + 12, y + 10, 232, UiText.INK);
        button(g, x + 12, y + 38, 112, text("cancel"), SECONDARY, cancel);
        button(g, x + 132, y + 38, 112, confirm, DANGER, accept);
    }

    private void button(GuiGraphics g, int x, int y, int w, Component label, UiButton style, Runnable click) {
        var button = new Button(x, y, w, click);
        style.draw(g, font, label, x, y, w, 20, click != null, button.contains(mouseX, mouseY));
        if (click != null) buttons.add(button);
    }

    private void close(HoldemState s) {
        if (s.view().score().isPresent()) ClientRoom.returnToTable(s.tableId());
        send.accept(HoldemRequest.manage(s, CLOSE));
        if (!s.managementDialog()) HoldemClient.fold();
    }

    @Override
    protected boolean onKey(int key, int scan) {
        if (key == GLFW.GLFW_KEY_ESCAPE) {
            buttons.clear();
            var s = live();
            if (s == null) return true;
            if (HoldemClient.inspecting()) HoldemClient.stopInspect();
            else if (input.back()) input.guardClick(Util.getMillis());
            else if (s.self() < 0 || s.managementDialog() || s.view().score().isPresent()) close(s);
            else HoldemClient.fold();
            return true;
        }
        // 回车只结束输入，任何状态下都不转发给默认按钮。
        if (key == GLFW.GLFW_KEY_ENTER || key == GLFW.GLFW_KEY_KP_ENTER) {
            if (input.amount() != null) input.amount().blur();
            return true;
        }
        if (look.openVanillaScreen(minecraft, key, scan)
                || CardShortcut.keyboard(key, scan) == CardShortcut.RECENTER && HoldemClient.recenter(minecraft)) {
            return true;
        }
        if (live() != null && !input.allIn() && input.amount() != null && input.amount().focused() && type(key)) {
            buttons.clear();
            return true;
        }
        return false;
    }

    private boolean type(int key) {
        var amount = input.amount();
        if (isSelectAll(key)) amount.focus();
        else if (isPaste(key)) amount.replace(minecraft.keyboardHandler.getClipboard());
        else if (key == GLFW.GLFW_KEY_BACKSPACE) amount.erase();
        else if (key == GLFW.GLFW_KEY_DELETE) amount.replace("");
        else if (key >= GLFW.GLFW_KEY_0 && key <= GLFW.GLFW_KEY_9 && !hasShiftDown()) amount.digit(key - GLFW.GLFW_KEY_0);
        else if (key >= GLFW.GLFW_KEY_KP_0 && key <= GLFW.GLFW_KEY_KP_9) amount.digit(key - GLFW.GLFW_KEY_KP_0);
        // 不可把负数、小数等输入静默折算成正整数。
        else if (key >= GLFW.GLFW_KEY_SPACE && key <= GLFW.GLFW_KEY_GRAVE_ACCENT
                || key >= GLFW.GLFW_KEY_KP_DECIMAL && key <= GLFW.GLFW_KEY_KP_ADD) amount.replace("?");
        else return false;
        return true;
    }

    @Override
    protected boolean onClick(double x, double y, int button) {
        if (CardShortcut.mouse(button) == CardShortcut.RECENTER && HoldemClient.recenter(minecraft)) return true;
        if (input.amount() != null) input.amount().blur();
        if (look.consume(minecraft, x, y, button)) return true;
        long now = Util.getMillis();
        if (live() == null || !input.acceptsClick(now) || HoldemClient.inspecting()) return true;
        for (var target : buttons) {
            if (!target.contains(x, y)) continue;
            boolean before = input.allIn();
            var action = input.raise();
            mouseX = (int) x;
            target.click().run();
            // 从动作位切到金额栏、确认框及返回时，都要挡住第二次连击。
            if (before != input.allIn() || action != input.raise()) input.guardClick(now);
            buttons.clear();
            break;
        }
        return true;
    }
}
