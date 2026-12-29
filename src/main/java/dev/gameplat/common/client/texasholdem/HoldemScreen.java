package dev.gameplat.common.client.texasholdem;

import dev.gameplat.common.client.ClientRoom;
import dev.gameplat.common.client.TableInput;
import dev.gameplat.common.client.texasholdem.showdown.ShowdownMotion;
import dev.gameplat.common.client.input.CardShortcut;
import dev.gameplat.common.client.input.TableScreen;
import dev.gameplat.common.client.ui.UiIcon;
import dev.gameplat.common.game.texasholdem.network.HoldemRequest;
import dev.gameplat.common.game.texasholdem.network.HoldemState;
import dev.gameplat.engine.games.texasholdem.betting.BetDecision;
import dev.gameplat.engine.games.texasholdem.betting.BetOptions;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import org.lwjgl.glfw.GLFW;

import java.util.Locale;
import java.util.function.Consumer;
import java.util.function.ToIntFunction;

import static dev.gameplat.common.client.texasholdem.HoldemHud.text;
import static dev.gameplat.common.client.texasholdem.HoldemStyle.*;
import static dev.gameplat.common.client.texasholdem.HoldemStyle.ButtonStyle.*;
import static dev.gameplat.common.game.texasholdem.network.HoldemRequest.Kind.CLEAR;
import static dev.gameplat.common.game.texasholdem.network.HoldemRequest.Kind.CLOSE;
import static dev.gameplat.common.game.texasholdem.network.HoldemRequest.Kind.CONFIRM_CLEAR;
import static dev.gameplat.common.game.texasholdem.network.HoldemRequest.Kind.CONFIRM_REPLACE;
import static dev.gameplat.common.game.texasholdem.network.HoldemRequest.Kind.RESUME;
import static dev.gameplat.engine.games.texasholdem.betting.BetDecision.Action.*;

/** 仅命中上一帧的合法按钮。金额滑条同样绑定当前决定，切换窗口后不可沿用旧确认。 */
public final class HoldemScreen extends TableScreen {
    private enum Special { SETTLEMENT, DISMISS_MENU }

    private final Consumer<HoldemRequest> send;
    private final ToIntFunction<Minecraft> hudHeight;
    private final TableInput look = new TableInput();
    private final HoldemHelp help = new HoldemHelp();
    private final HoldemInput input = new HoldemInput();
    private final HoldemButtons buttons = new HoldemButtons();
    private int mouseX, mouseY;
    private HoldemLayout layout;
    private boolean settlementButton;
    private long returning = -1;

    public HoldemScreen(Consumer<HoldemRequest> send, ToIntFunction<Minecraft> hudHeight) {
        super(Component.translatable("game.pekora_game_plat.texas_holdem"));
        this.send = send;
        this.hudHeight = hudHeight;
    }

    @Override
    protected void init() {
        super.init();
        interrupted();
        look.init(minecraft);
    }

    @Override
    protected void interrupted() {
        cancelButton();
        help.clear();
        buttons.clear();
        returning = -1;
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
        if (returning >= 0 && Util.getMillis() - returning >= 450) {
            var state = live();
            returning = -1;
            if (state != null && state.view().score().isPresent()) {
                ClientRoom.returnToTable(state.tableId());
                dismiss(state);
                HoldemClient.dismissScore(state);
            }
        }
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
            input.amount().endDrag();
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
        settlementButton = false;
        if (!foreground()) return;
        var s = HoldemClient.visible(minecraft).filter(HoldemClient::pointer).orElse(null);
        if (!input.matches(s)) {
            returning = -1;
            help.clear();
            cancelButton();
        }
        input.sync(s);
        if (s == null) return;
        mouseX = look.looking() ? -1 : x;
        mouseY = look.looking() ? -1 : y;
        boolean dialog = s.managementDialog() || input.allIn();
        layout = HoldemLayout.screen(width, height, hudHeight.applyAsInt(minecraft), s.decision().isPresent());
        if (HoldemClient.settlementOpen(s)) {
            var frame = HoldemFrame.of(s);
            if (returning >= 0) {
                float leave = ShowdownMotion.ease((int) (Util.getMillis() - returning), 450);
                layer(g, 1 - leave, -11 * leave, () ->
                        HoldemSettlement.draw(g, font, s, layout, frame, -1, -1, false));
                return;
            }
            settlementButton = !dialog && !input.menu() && frame.panelProgress(s) >= 1;
            HoldemSettlement.draw(g, font, s, layout, frame, settlementButton ? mouseX : -1,
                    settlementButton ? mouseY : -1, input.submitted());
            if (!dialog) {
                if (s.canClear()) gear(g, s);
                return;
            }
        } else {
            HoldemHud.draw(g, font, s, layout, false, dialog ? -1 : mouseX, dialog ? -1 : mouseY,
                    input.amount() != null, menuOpen(s) || dialog,
                    dialog || menuOpen(s));
        }

        if (dialog || menuOpen(s)) help.clear();
        if (s.confirmingReplacement()) {
            dialog(g, Component.translatable("gui.pekora_game_plat.confirm_replace_maid"), text("confirm_replace"),
                    () -> close(s), () -> send.accept(HoldemRequest.manage(s, CONFIRM_REPLACE)));
        } else if (s.confirming()) {
            dialog(g, text("warning"), text("confirm_clear"), () -> close(s),
                    () -> send.accept(HoldemRequest.manage(s, CONFIRM_CLEAR)));
        } else if (input.allIn()) {
            allInDialog(g, s);
        } else if (s.self() < 0) {
            if (s.canClear()) {
                int x0 = width / 2 - 128, top = height / 2 - 36;
                panel(g, x0, top, 256, 68);
                HoldemHud.label(g, font, text("manage"), x0 + 128, top + 12, 232, GOLD);
                button(g, x0 + 12, top + 38, 112, text("clear"), DANGER,
                        () -> send.accept(HoldemRequest.manage(s, CLEAR)));
                button(g, x0 + 132, top + 38, 112, text("cancel"), SECONDARY, () -> close(s));
            }
        } else {
            if (s.canClear()) gear(g, s);
            if (menuOpen(s)) return;
            if (HoldemGuide.visible(s, HoldemClient.inspecting(), look.looking())) {
                HoldemGuide.draw(g, font, s, layout);
            }
            if (HoldemClient.inspecting()) return;
            if (s.canResume()) button(g, width / 2 - 58, height / 2, 116, text("resume"), PRIMARY,
                    () -> {
                        // 提前恢复与确认按钮有交叠，不能让第二次连击确认替补。
                        if (s.needsMaidReplacement()) input.guardClick(Util.getMillis());
                        send.accept(HoldemRequest.manage(s, RESUME));
                    });
            else actions(g, s);
        }
    }

    // 世界比 Screen 先绘制。只读当前决定和窗口，避免首帧沿用上一手的按钮或编辑状态。
    void reserveLabels(HoldemLabelLayout labels, HoldemState s, int rows) {
        if (!minecraft.isWindowActive() || minecraft.getOverlay() != null || !HoldemClient.pointer(s)
                || s.managementDialog()) return;
        boolean same = input.matches(s);
        if (same && (input.menu() || input.allIn())) return;
        var bounds = HoldemLayout.screen(width, height, hudHeight.applyAsInt(minecraft), s.decision().isPresent());
        labels.controls(bounds, s, same && input.amount() != null,
                HoldemGuide.visible(s, HoldemClient.inspecting(), look.looking()),
                same && help.expanded(Util.getMillis()));
        labels.table(bounds, s, rows);
    }

    private boolean menuOpen(HoldemState s) {
        return input.menu() || s.self() >= 0 && s.canClear() && !HoldemClient.inspecting()
                && !s.managementDialog() && s.decision().isEmpty() && !s.canResume() && s.ready().total() == 0;
    }

    private void dismissMenu(HoldemState s) {
        if (s.decision().isEmpty() && !s.canResume() && s.ready().total() == 0) HoldemClient.fold();
        if (input.menu()) input.back();
        input.guardClick(Util.getMillis());
    }

    private void gear(GuiGraphics g, HoldemState s) {
        boolean open = menuOpen(s);
        Runnable toggle = () -> {
            if (open) dismissMenu(s);
            else {
                input.openMenu();
                HoldemClient.manageFromInspect();
            }
        };
        if (UiIcon.GEAR.available()) {
            var gear = buttons.add(width - 28, HoldemLayout.TOOLBAR_Y, 20, text("manage"), toggle);
            panel(g, gear.x(), gear.y(), 20, 20);
            boolean hover = gear.contains(mouseX, mouseY);
            boolean down = hover && buttonDown(gear);
            if (open || hover) g.renderOutline(gear.x() + 2, gear.y() + 2, 16, 16, down ? MINT : GOLD);
            UiIcon.GEAR.draw(g, gear.x() + 4, gear.y() + (down ? 5 : 4), 12);
        } else button(g, width - 28, HoldemLayout.TOOLBAR_Y, 20, text("manage"), SECONDARY, toggle);
        if (open) button(g, width - 100, 32, 92, text("clear"), DANGER, () -> {
            input.guardClick(Util.getMillis());
            send.accept(HoldemRequest.manage(s, CLEAR));
        });
    }

    private void actions(GuiGraphics g, HoldemState s) {
        var decision = s.decision().orElseThrow();
        if (input.amount() != null) {
            editor(g, s);
            return;
        }
        var faces = actionFaces(layout, decision);
        long now = Util.getMillis();
        var feedback = HoldemClient.SUBMISSION.feedback(s, now);
        boolean locked = feedback != null && feedback.phase() != HoldemSubmission.Phase.REJECTED;
        BetDecision.Action hovered = null;
        for (var face : faces) {
            if (HoldemButtons.hit(face.x(), layout.actionY(), HoldemLayout.ACTION_WIDTH, mouseX, mouseY)) {
                hovered = face.action();
            }
        }
        help.draw(g, font, layout, s.view(), decision, locked ? null : hovered, feedback, now);
        for (var face : faces) {
            if (locked) {
                // 经金额栏选的梭哈也在原下注位显示提交中。
                var action = feedback.request().action();
                boolean selected = face.action() == action || action == ALL_IN
                        && (face.action() == BET || face.action() == RAISE);
                button(g, face.x(), layout.actionY(), HoldemLayout.ACTION_WIDTH,
                        selected ? text("sending") : face.label(), face.style(), null);
                continue;
            }
            Runnable click = switch (face.action()) {
                case ALL_IN -> input::confirmAllIn;
                case RAISE, BET -> () -> input.edit(face.action());
                default -> () -> bet(face.action(), 0);
            };
            button(g, face.x(), layout.actionY(), HoldemLayout.ACTION_WIDTH, face.label(), face.style(), click);
        }
    }

    private void editor(GuiGraphics g, HoldemState s) {
        var a = s.decision().orElseThrow().amounts();
        var amount = input.amount();
        var preview = amount.preview();
        int x = layout.editorLeft(), top = layout.actionY(), end = x + layout.editorSpan();
        panel(g, x - 4, layout.editorTop(), layout.editorSpan() + 8, 95);
        g.fill(x + 5, top - 53, end - 5, top - 52, LINE);
        var shortcuts = a.shortcuts();
        BetOptions.Shortcut hovered = null;
        for (int i = 0; i < shortcuts.size(); i++) {
            var choice = shortcuts.get(i);
            boolean all = choice.kind() == BetOptions.Kind.ALL_IN;
            var name = text(all ? "shortcut_all" : choice.kind().name().toLowerCase(Locale.ROOT));
            int start = x + i * layout.editorSpan() / shortcuts.size();
            int w = x + (i + 1) * layout.editorSpan() / shortcuts.size() - start;
            if (HoldemButtons.hit(start, top - 48, w - 2, mouseX, mouseY)) hovered = choice;
            button(g, start, top - 48, w - 2, name.copy().append(" " + choice.target()),
                    all ? DANGER : input.target() == choice.target() ? SELECTED : SECONDARY,
                    all ? () -> amount.pick(choice.target()) : () -> input.select(choice.target()));
        }
        help.amountText(layout, s.view().board().isEmpty(), a, preview, hovered, Util.getMillis())
                .draw(g, font, layout);
        int target = amount.target();
        button(g, x, top - 24, 28, Component.literal("-" + HoldemAmount.STEP), SECONDARY,
                target > a.minRaiseTo() ? () -> amount.step(-1) : null);
        button(g, end - 28, top - 24, 28, Component.literal("+" + HoldemAmount.STEP), SECONDARY,
                target < a.allInTo() ? () -> amount.step(1) : null);

        int left = layout.sliderLeft(), span = layout.sliderSpan();
        int thumb = left + (int) Math.round(amount.fraction() * span);
        g.fill(left - 1, top - 17, left + span + 1, top - 11, INK);
        g.fill(left - 1, top - 16, thumb, top - 12, MINT);
        g.fill(thumb - 3, top - 21, thumb + 3, top - 7, GOLD);

        int split = layout.editorSpan() / 3;
        button(g, x, top, split - 2, text("back"), BACK, input::back);
        boolean all = target == a.allInTo();
        var submit = text(all ? "all_in" : input.raise() == BET ? "bet_to" : "raise_to", target);
        button(g, x + split, top, layout.editorSpan() - split, submit, all ? DANGER : PRIMARY,
                all ? input::confirmAllIn : () -> bet(input.raise(), target));
    }

    private void slide(double x) {
        input.amount().slide((x - layout.sliderLeft()) / layout.sliderSpan());
    }

    private HoldemState live() {
        return HoldemClient.visible(minecraft).filter(HoldemClient::pointer).filter(input::matches).orElse(null);
    }

    private void bet(BetDecision.Action action, int target) {
        var state = live();
        if (state != null && HoldemFrame.of(state).remainingMillis() > 0) {
            input.submit(state, action, target, Util.getMillis()).ifPresent(send);
        }
    }

    private void allInDialog(GuiGraphics g, HoldemState s) {
        int mid = width / 2;
        var a = s.decision().orElseThrow().amounts();
        int y = HoldemHelp.confirmY(layout);
        int top = y - HoldemHelp.confirmBody(layout);
        int step = (y - top - 6) / 4;
        panel(g, mid - 150, top, 300, y + 26 - top);
        boolean call = a.toMatch() >= a.allInTo();
        HoldemHud.label(g, font, text(call ? "help.confirm_call" : "help.confirm_raise"), mid, top + 6, 278, GOLD);
        HoldemHud.label(g, font, text("payment", a.allInTo(), a.balance(), 0), mid, top + 6 + step, 278, CREAM);
        HoldemHud.label(g, font, HoldemHelp.pool(s.view(), s.self()), mid, top + 6 + 2 * step, 278, MINT);
        HoldemHud.label(g, font, text("help.bust"), mid, top + 6 + 3 * step, 278, ERROR);
        button(g, mid - 116, y, 112, text("cancel"), SECONDARY, input::back);
        button(g, mid + 4, y, 112, text("confirm_all_in"), DANGER, () -> bet(ALL_IN, a.allInTo()));
    }

    private void dialog(GuiGraphics g, Component question, Component confirm, Runnable cancel, Runnable accept) {
        int x = width / 2 - 128, y = height / 2 - 36;
        panel(g, x, y, 256, 68);
        g.drawWordWrap(font, question, x + 12, y + 10, 232, CREAM);
        button(g, x + 12, y + 38, 112, text("cancel"), SECONDARY, cancel);
        button(g, x + 132, y + 38, 112, confirm, DANGER, accept);
    }

    private void button(GuiGraphics g, int x, int y, int w, Component label, ButtonStyle style, Runnable click) {
        var button = buttons.add(x, y, w, label, click);
        style.draw(g, font, label, x, y, w, click != null, button.contains(mouseX, mouseY));
    }

    private void close(HoldemState s) {
        if (s.view().score().isPresent()) {
            if (returning < 0) returning = Util.getMillis();
        } else dismiss(s);
    }

    private void dismiss(HoldemState s) {
        send.accept(HoldemRequest.manage(s, CLOSE));
        if (!s.managementDialog()) HoldemClient.fold();
    }

    @Override
    protected boolean onKey(int key, int scan) {
        if (key == GLFW.GLFW_KEY_ESCAPE) {
            buttons.clear();
            var s = live();
            if (s == null) return true;
            if (menuOpen(s)) dismissMenu(s);
            else if (HoldemClient.inspecting()) HoldemClient.stopInspect();
            else if (input.back()) input.guardClick(Util.getMillis());
            else if (s.view().score().isPresent()) {
                if (HoldemFrame.of(s).panelProgress(s) >= 1) close(s);
            } else if (s.self() < 0 || s.managementDialog()) close(s);
            else if (s.ready().total() == 0) HoldemClient.fold();
            return true;
        }
        // 回车不提交下注或梭哈。
        if (key == GLFW.GLFW_KEY_ENTER || key == GLFW.GLFW_KEY_KP_ENTER) return true;
        return look.openVanillaScreen(minecraft, key, scan)
                || CardShortcut.keyboard(key, scan) == CardShortcut.RECENTER && HoldemClient.recenter(minecraft);
    }

    @Override
    protected boolean onClick(double x, double y, int button) {
        if (CardShortcut.mouse(button) == CardShortcut.RECENTER && HoldemClient.recenter(minecraft)) return true;
        if (input.amount() != null) input.amount().endDrag();
        if (look.consume(minecraft, x, y, button)) return true;
        long now = Util.getMillis();
        var s = live();
        if (s == null || !input.acceptsClick(now)) return true;
        if (settlementButton && HoldemSettlement.hit(layout, x, y)) {
            armButton(Special.SETTLEMENT, this::releaseSettlement);
            return true;
        }
        // 滑条是持续手势，按下即定位，不能等到松开再开始拖动。
        if (input.amount() != null && !input.allIn() && !menuOpen(s)
                && HoldemButtons.hit(layout.sliderLeft() - 3, layout.actionY() - 24, layout.sliderSpan() + 6, x, y)) {
            slide(x);
            buttons.clear();
            return true;
        }
        var target = buttons.at(x, y);
        if (target != null) {
            armButton(target, (upX, upY) -> releaseAction(target, upX, upY));
        } else if (menuOpen(s)) {
            armButton(Special.DISMISS_MENU, (upX, upY) -> {
                var current = live();
                if (current != null && menuOpen(current) && buttons.at(upX, upY) == null) {
                    dismissMenu(current);
                    buttons.clear();
                }
            });
        }
        return true;
    }

    private void releaseSettlement(double x, double y) {
        var s = live();
        long now = Util.getMillis();
        if (s == null || !settlementButton || !input.acceptsClick(now) || !HoldemSettlement.hit(layout, x, y)) return;
        settlementButton = false;
        if (s.view().score().isPresent()) close(s);
        else if (s.canResume()) {
            input.guardClick(now);
            send.accept(HoldemRequest.manage(s, RESUME));
        } else input.ready(s, now).ifPresent(send);
    }

    private void releaseAction(HoldemButtons.Target target, double x, double y) {
        var s = live();
        long now = Util.getMillis();
        if (s == null || !input.acceptsClick(now)) return;
        var click = buttons.released(target, x, y);
        if (click == null) return;
        boolean menu = menuOpen(s), before = input.allIn();
        var action = input.raise();
        settlementButton = false;
        buttons.clear();
        HoldemClient.LOCAL_AUDIO.click(minecraft);
        click.run();
        // 从动作位切到金额栏、确认框及返回时，都要挡住第二次连击。
        if (menu != menuOpen(s) || before != input.allIn() || action != input.raise()) input.guardClick(now);
    }
}
