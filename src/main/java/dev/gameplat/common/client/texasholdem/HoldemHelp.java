package dev.gameplat.common.client.texasholdem;

import dev.gameplat.common.client.ui.TableHud;
import dev.gameplat.engine.games.texasholdem.HoldemView;
import dev.gameplat.engine.games.texasholdem.betting.BetDecision;
import dev.gameplat.engine.games.texasholdem.betting.BetOptions;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;

import static dev.gameplat.common.client.texasholdem.HoldemHud.*;
import static dev.gameplat.common.client.texasholdem.HoldemLayout.EDITOR_WIDTH;
import static dev.gameplat.common.client.texasholdem.HoldemStyle.*;

/** 只解释这次已开放的操作。悬停不生成按钮，也不改变动作范围。 */
final class HoldemHelp {
    private static final int BLIND_HEIGHT = 37;
    static final int HINT_HEIGHT = 25;
    private Object last;
    private long since;

    void clear() { last = null; }

    boolean ready(Object hovered, long now) {
        if (hovered != last) {
            last = hovered;
            since = now;
        }
        return expanded(now);
    }

    static int confirmBody(HoldemLayout layout) {
        return Math.min(64, layout.actionY() - 21 - boardLimit(layout));
    }

    private static int boardLimit(HoldemLayout layout) {
        return layout.boardBottom() + HoldemLayout.CAPTION_HEIGHT;
    }

    static int confirmY(HoldemLayout layout) {
        // 窄窗也需同时避开顶部倒计时和触发确认的原动作行。
        int minY = boardLimit(layout) + confirmBody(layout);
        return Math.min(layout.actionY() - 21, Math.max(minY, layout.height() / 2 + 2));
    }

    static Component prompt(HoldemView view, BetDecision decision) {
        var a = decision.amounts();
        int gap = a.toMatch() - a.paid();
        if (gap == 0) {
            if (a.paid() > 0 && a.canRaise()) return text("help.covered", a.paid());
            return text("help.check");
        }
        if (gap > a.balance()) return text("help.short", gap, a.balance());
        if (gap == a.balance()) return text("help.exact", gap);
        if (!a.canRaise()) {
            // 一位对手梭哈不一定是短加注，也可能是已无人可回应。
            boolean shove = view.seats().stream().anyMatch(row -> !row.folded()
                    && row.balance() == 0 && row.paidThisRound() == a.toMatch());
            return text(shove && gap < a.increment() ? "help.locked" : "help.call_only", gap);
        }
        return text("help.gap", a.paid(), a.toMatch(), gap);
    }

    static Component submission(HoldemSubmission.Feedback feedback, BetOptions amounts) {
        if (feedback.phase() == HoldemSubmission.Phase.REJECTED) return text("rejected");
        if (feedback.phase() == HoldemSubmission.Phase.DELAYED) return text("delayed");
        var request = feedback.request();
        var action = switch (request.action()) {
            case ALL_IN -> amounts.toMatch() >= amounts.allInTo() ? text("all_in_call", amounts.callCost())
                    : text("all_in", request.target());
            case RAISE -> text("feed.raise", request.target());
            case BET -> text("feed.bet", request.target());
            case CALL -> text("call", amounts.callCost());
            case FOLD -> text("fold");
            case CHECK -> text("check");
        };
        return feedback.phase() == HoldemSubmission.Phase.PENDING ? text("pending", action) : action;
    }

    static Component action(BetDecision.Action action, BetOptions a, int invested) {
        return switch (action) {
            case FOLD -> text("help.fold", invested);
            case CHECK -> text("help.check");
            case CALL -> text("help.call", a.callCost(), a.toMatch(), a.balance() - a.callCost());
            case RAISE -> text("help.raise", a.minRaiseTo());
            case BET -> text("help.bet", a.minRaiseTo());
            case ALL_IN -> text("help.all", a.balance(), a.allInTo());
        };
    }

    static Component shortcut(BetOptions.Shortcut choice, BetOptions a) {
        int pot = a.pot() + a.callCost();
        return switch (choice.kind()) {
            case MINIMUM -> text("help.minimum", choice.target(), choice.target() - a.paid());
            case HALF_POT -> text("help.half", pot, pot / 2, choice.target());
            case POT -> text("help.pot", pot, choice.target());
            case ALL_IN -> text("help.all", a.balance(), a.allInTo());
        };
    }

    static Component pool(HoldemView view, int self) {
        // 分池上限按整把投入确定，不能用本轮加到的目标替代。之前已有更短的梭哈时也能争边池。
        var row = seat(view, self);
        int cap = row.invested() + row.balance();
        boolean below = view.seats().stream().anyMatch(other -> !other.folded()
                && other.balance() == 0 && other.invested() < cap);
        boolean above = view.seats().stream().anyMatch(other -> !other.folded() && other.invested() > cap);
        if (below) return text("help.side", cap);
        return above ? text("help.main", cap) : text("help.matched");
    }

    static int actionHeight(HoldemView view, BetDecision decision) {
        var a = decision.amounts();
        boolean blind = view.board().isEmpty() && (decision.seat() == view.smallBlind() && a.paid() == 10
                || decision.seat() == view.bigBlind() && a.paid() == 20);
        return blind ? BLIND_HEIGHT : 24;
    }

    boolean expanded(long now) { return last != null && now - since >= 600; }

    void draw(GuiGraphics g, Font font, HoldemLayout layout, HoldemView view, BetDecision decision,
              BetDecision.Action hovered, HoldemSubmission.Feedback feedback, long now) {
        int x = layout.width() / 2, y = layout.actionY();
        var a = decision.amounts();
        int h = actionHeight(view, decision);
        panel(g, x - 127, y - h, 254, h + 23);
        if (h == BLIND_HEIGHT) label(g, font, text("help.blind", a.paid()), x, y - 29, 238, GOLD);
        if (feedback == null) label(g, font, prompt(view, decision), x, y - 16, 238, CREAM);
        else {
            boolean warning = feedback.phase() == HoldemSubmission.Phase.REJECTED
                    || feedback.phase() == HoldemSubmission.Phase.DELAYED;
            label(g, font, submission(feedback, a), x, y - 16, 238, warning ? ERROR : GOLD);
        }
        if (ready(hovered, now)) {
            panel(g, x - 127, y - h - HINT_HEIGHT, 254, 23);
            label(g, font, action(hovered, a, seat(view, decision.seat()).invested()), x, y - h - 18, 238, MINT);
        }
    }

    static boolean shortcutAbove(HoldemLayout layout, boolean preFlop) {
        int end = preFlop ? TableHud.TOP + HoldemLayout.CARDS_TOP + HoldemLayout.CAPTION_HEIGHT : boardLimit(layout);
        return layout.boardWidth() >= EDITOR_WIDTH && layout.editorTop() - end - 3 >= 24;
    }

    record AmountText(Component line, int color, Component above) {
        void draw(GuiGraphics g, Font font, HoldemLayout layout) {
            int x = layout.width() / 2, y = layout.editorTop();
            if (above != null) {
                panel(g, x - EDITOR_WIDTH / 2, y - 24, EDITOR_WIDTH, 23);
                label(g, font, above, x, y - 17, EDITOR_WIDTH - 16, MINT);
            }
            label(g, font, line, x, y + 6, layout.editorSpan() - 18, color);
        }
    }

    AmountText amountText(HoldemLayout layout, boolean preFlop, BetOptions a, BetOptions.Payment preview,
                          BetOptions.Shortcut hovered, long now) {
        Component hint = ready(hovered == null ? null : hovered.kind(), now) ? shortcut(hovered, a) : null;
        // 同一行只绘一种文字。紧凑窗口悬停时临时替换预览，移开即按当前金额恢复。
        if (hint != null && !shortcutAbove(layout, preFlop)) return new AmountText(hint, MINT, null);
        return new AmountText(text("payment", preview.target(), preview.cost(), preview.remaining()), CREAM, hint);
    }
}
