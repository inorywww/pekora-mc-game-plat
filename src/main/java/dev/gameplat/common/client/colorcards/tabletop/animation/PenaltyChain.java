package dev.gameplat.common.client.colorcards.tabletop.animation;

import dev.gameplat.common.game.colorcards.view.ColorCardsTabletop;
import dev.gameplat.engine.games.colorcards.card.CardColor;
import dev.gameplat.engine.games.colorcards.card.CardKind;
import dev.gameplat.engine.games.colorcards.event.CardEffect;
import dev.gameplat.engine.games.colorcards.event.PublicAction;
import dev.gameplat.engine.games.colorcards.rules.DrawPenalty;
import dev.gameplat.engine.games.colorcards.view.PublicTurn;

import java.util.List;

/** 每桌每笔惩罚只记公开的旧边色与强化机会，入队时冻结，跳帧或重复采样都不会重触发。 */
public record PenaltyChain(int amount, CardColor color, boolean used) {
    public static final PenaltyChain EMPTY = new PenaltyChain(0, CardColor.NONE, false);

    public PenaltyChain align(ColorCardsTabletop view) {
        int total = view.turn().map(PublicTurn::penalty).orElse(0);
        if (total == 0) return EMPTY;
        // 摸四等待选色时顶牌无色，旧牌摞仍保持原色。中途加入不猜旧牌色。
        CardColor edge = view.piles().awaitingColor() && amount == total ? color : view.piles().faceColor();
        return new PenaltyChain(total, edge, amount == total && used);
    }

    public PenaltyChain after(List<PublicAction> actions) {
        return before(actions, actions.size(), 0);
    }

    boolean highlight(PlaybackFrame frame) {
        var state = before(frame.batch().actions(), frame.actionIndex(), frame.eventIndex());
        var event = frame.events().get(0);
        if (state.used) return false;
        if (event instanceof CardEffect.Reversed turn) return turn.defense() && state.amount >= 8;
        if (event instanceof CardEffect.PenaltySent sent) return bigReturn(sent);
        return event instanceof CardEffect.PenaltyAccepted take && new DrawPenalty(take.amount()).capped();
    }

    private PenaltyChain before(List<PublicAction> actions, int action, int event) {
        PenaltyChain state = this;
        for (int i = 0; i < actions.size() && i <= action; i++) {
            var events = actions.get(i).events();
            int end = i == action ? event : events.size();
            for (int j = 0; j < end; j++) {
                var current = events.get(j);
                if (current instanceof CardEffect.PenaltySent sent) {
                    // 蓄力与弹回是同一次反制，只在第二段消耗机会。
                    state = new PenaltyChain(sent.amount(), state.color, state.used || bigReturn(sent));
                } else if (current instanceof CardEffect.PenaltyAccepted || current instanceof PublicAction.RoundEnded
                        || current instanceof CardEffect.Shielded shield && shield.use() == CardEffect.ShieldUse.ORDINARY) {
                    state = EMPTY;
                }
            }
        }
        return state;
    }

    private static boolean bigReturn(CardEffect.PenaltySent sent) {
        return sent.via() == CardKind.REVERSE && sent.amount() >= 8;
    }
}
