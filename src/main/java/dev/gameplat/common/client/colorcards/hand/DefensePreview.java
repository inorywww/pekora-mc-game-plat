package dev.gameplat.common.client.colorcards.hand;

import dev.gameplat.common.game.colorcards.view.ColorCardsSnapshot;
import dev.gameplat.engine.games.colorcards.card.CardKind;
import dev.gameplat.engine.games.colorcards.rules.DrawPenalty;
import dev.gameplat.engine.games.colorcards.view.ColorCardsView.Action;

import java.util.Optional;

/** 只解释服务端给出的普通反制选项，不授予出牌资格。 */
public record DefensePreview(DrawPenalty before, Effect effect, DrawPenalty after) {
    public enum Effect { SELECT, REFLECT, TRANSFER, STACK, CANCEL }

    public boolean exceedsLimit(CardKind kind) {
        return DrawPenalty.NONE.canAdd(kind) && !before.canAdd(kind);
    }

    public boolean hasTarget() {
        return effect == Effect.REFLECT || effect == Effect.TRANSFER || effect == Effect.STACK;
    }

    public static Optional<DefensePreview> from(ColorCardsSnapshot snapshot, HandSelection.Preview selection) {
        var table = snapshot.table().orElse(null);
        var me = snapshot.personal().orElse(null);
        if (table == null || me == null || table.paused() || table.actingSeat() != me.seat()) return Optional.empty();
        var decision = me.decision().orElse(null);
        if (decision == null || decision.token().seat() != me.seat()
                || !decision.token().roundId().equals(snapshot.roundId())) return Optional.empty();
        var penalty = new DrawPenalty(table.penalty());
        // 摸四已离手但仍待选色，服务端在选色后才把四张计入总额。
        if (decision.actions().contains(Action.CHOOSE_COLOR) && table.top().kind() == CardKind.WILD_DRAW_FOUR
                && penalty.canAdd(CardKind.WILD_DRAW_FOUR)) {
            return Optional.of(new DefensePreview(penalty, Effect.STACK, penalty.add(CardKind.WILD_DRAW_FOUR)));
        }
        if (!penalty.active() || !decision.actions().contains(Action.ACCEPT_PENALTY)
                || decision.playable().isEmpty()) return Optional.empty();
        var card = selection.finalCard().filter(decision.playable()::contains).orElse(null);
        if (selection.outcome().winning() || card == null || !penalty.canRespond(card, table.colors().current())) {
            return Optional.of(new DefensePreview(penalty, Effect.SELECT, penalty));
        }
        var effect = switch (card.kind()) {
            case REVERSE -> Effect.REFLECT;
            case SKIP -> Effect.TRANSFER;
            case DRAW_TWO, WILD_DRAW_FOUR -> Effect.STACK;
            case SHIELD -> Effect.CANCEL;
            default -> Effect.SELECT;
        };
        var after = switch (effect) {
            case STACK -> penalty.add(card.kind());
            case CANCEL -> DrawPenalty.NONE;
            default -> penalty;
        };
        return Optional.of(new DefensePreview(penalty, effect, after));
    }
}
