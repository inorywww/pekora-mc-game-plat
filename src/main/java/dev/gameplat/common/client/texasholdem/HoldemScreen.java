package dev.gameplat.common.client.texasholdem;

import dev.gameplat.common.client.ClientRoom;
import dev.gameplat.common.client.input.ScreenPresses;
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
import static dev.gameplat.common.game.texasholdem.network.HoldemRequest.Kind.RESUME;
import static dev.gameplat.engine.games.texasholdem.betting.BetDecision.Action.*;

/** 基础操作面板。仅命中上一帧的合法按钮，金额选择和全下确认本身不发包。 */
public final class HoldemScreen extends TableScreen {
    private record Button(int x, int y, int width, Runnable click) {
        boolean contains(double px, double py) {
            return px >= x && px < x + width && py >= y && py < y + 20;
        }
    }

    private final Consumer<HoldemRequest> send;
    private final HoldemInput input = new HoldemInput();
    private final List<Button> buttons = new ArrayList<>();
    private int mouseX, mouseY;
    private long blockUntil;

    public HoldemScreen(Consumer<HoldemRequest> send) {
        super(Component.translatable("game.pekora_game_plat.texas_holdem"));
        this.send = send;
    }

    @Override
    protected void init() {
        super.init();
        interrupted();
    }

    @Override
    protected void interrupted() {
        buttons.clear();
        input.sync(null);
    }

    @Override
    public void render(GuiGraphics g, int x, int y, float partialTick) {
        buttons.clear();
        if (!foreground()) return;
        var s = HoldemClient.visible(minecraft).filter(HoldemClient::pointer).orElse(null);
        input.sync(s);
        if (s == null) return;
        mouseX = x;
        mouseY = y;
        HoldemHud.draw(g, font, s, 0, false);
        if (s.view().score().isPresent()) {
            button(g, width / 2 - 54, height - 34, 108, text("return"), PRIMARY, () -> close(s));
        } else if (s.confirming()) {
            dialog(g, text("warning"), text("confirm_clear"), () -> close(s),
                    () -> send.accept(HoldemRequest.manage(s, CONFIRM_CLEAR)));
        } else if (input.allIn()) {
            var a = s.decision().orElseThrow().amounts();
            dialog(g, text("payment", a.allInTo(), a.balance(), 0), text("confirm_all_in"),
                    input::back, () -> bet(s, ALL_IN, a.allInTo()));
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
                    () -> send.accept(HoldemRequest.manage(s, RESUME)));
            else actions(g, s, s.decision().orElseThrow());
        }
    }

    private void actions(GuiGraphics g, HoldemState s, BetDecision decision) {
        var a = decision.amounts();
        var legal = decision.actions();
        int end = width - 6, top = height - 28;
        int span = Math.min(96, (width - 106) / 3);
        int x = end - span * 3;
        if (input.raise() != null) {
            var pay = a.previewRaiseTo(input.target());
            UiFrame.COCOA.draw(g, x, top - 47, span * 3, 20);
            g.drawCenteredString(font, text("payment", pay.target(), pay.cost(), pay.remaining()),
                    x + 3 * span / 2, top - 41, UiText.CREAM);
            int left = x;
            for (var choice : a.shortcuts()) {
                if (choice.kind() == BetOptions.Kind.ALL_IN) {
                    button(g, left, top - 24, end - left, text("all_in", choice.target()), DANGER, input::confirmAllIn);
                } else {
                    int w = (span * 2) / 3;
                    button(g, left, top - 24, w - 2, text(choice.kind().name().toLowerCase(Locale.ROOT)),
                            SECONDARY, () -> input.select(choice.target()));
                    left += w;
                }
            }
            button(g, x, top, 29, Component.literal("-1"), SECONDARY, () -> input.select(pay.target() - 1));
            button(g, x + 31, top, 29, Component.literal("+1"), SECONDARY, () -> input.select(pay.target() + 1));
            button(g, x + 62, top, 48, text("cancel"), SECONDARY, input::back);
            button(g, x + 112, top, end - x - 112, text(input.raise() == BET ? "bet_to" : "raise_to", pay.target()),
                    PRIMARY, () -> bet(s, input.raise(), pay.target()));
            return;
        }
        if (legal.contains(FOLD)) button(g, x, top, span - 2, text("fold"), SECONDARY, () -> bet(s, FOLD, 0));
        if (legal.contains(CHECK)) button(g, x + span, top, span - 2, text("check"), PRIMARY, () -> bet(s, CHECK, 0));
        if (legal.contains(CALL)) button(g, x + span, top, span - 2, text("call", a.callCost()), PRIMARY,
                () -> bet(s, CALL, 0));
        if (legal.contains(BET) || legal.contains(RAISE)) {
            boolean bet = legal.contains(BET);
            button(g, x + 2 * span, top, span, text(bet ? "bet" : "raise"), PRIMARY,
                    () -> input.edit(bet ? BET : RAISE));
        } else if (legal.contains(ALL_IN)) {
            var label = a.balance() == a.callCost() ? text("all_in_call", a.callCost()) : text("all_in", a.allInTo());
            button(g, x + 2 * span, top, span, label, DANGER, input::confirmAllIn);
        }
    }

    private void bet(HoldemState s, BetDecision.Action action, int target) {
        if (s.decision().orElseThrow().accepts(action, target)) send.accept(HoldemRequest.bet(s, action, target));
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
        style.draw(g, font, label, x, y, w, 20, true, button.contains(mouseX, mouseY));
        buttons.add(button);
    }

    private void close(HoldemState s) {
        if (s.view().score().isPresent()) ClientRoom.returnToTable(s.tableId());
        send.accept(HoldemRequest.manage(s, CLOSE));
        if (!s.confirming()) HoldemClient.fold();
    }

    @Override
    protected boolean onKey(int key, int scan) {
        if (key != GLFW.GLFW_KEY_ESCAPE) return false;
        buttons.clear();
        HoldemClient.visible(minecraft).filter(HoldemClient::pointer).filter(input::matches).ifPresent(s -> {
            if (input.back()) return;
            if (s.self() < 0 || s.confirming() || s.view().score().isPresent()) close(s);
            else HoldemClient.fold();
        });
        return true;
    }

    @Override
    protected boolean onClick(double x, double y, int button) {
        if (button != GLFW.GLFW_MOUSE_BUTTON_LEFT || Util.getMillis() < blockUntil
                || HoldemClient.visible(minecraft).filter(HoldemClient::pointer).filter(input::matches).isEmpty()) {
            return true;
        }
        for (var target : buttons) {
            if (!target.contains(x, y)) continue;
            boolean before = input.allIn();
            target.click().run();
            if (!before && input.allIn()) blockUntil = Util.getMillis() + ScreenPresses.DOUBLE_CLICK_MS;
            buttons.clear();
            break;
        }
        return true;
    }
}
