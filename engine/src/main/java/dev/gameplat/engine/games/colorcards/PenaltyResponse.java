package dev.gameplat.engine.games.colorcards;

import dev.gameplat.engine.games.colorcards.card.Card;
import dev.gameplat.engine.games.colorcards.card.CardKind;
import dev.gameplat.engine.games.colorcards.rules.DrawPenalty;
import dev.gameplat.engine.games.colorcards.rules.TableColors;

import java.util.List;

/** 当前需要响应的来源。普通惩罚在闪电结算期间保留，但暂时不能操作。 */
enum PenaltyResponse {
    NONE, LIGHTNING, ORDINARY;

    static PenaltyResponse next(boolean lightningHit, DrawPenalty penalty) {
        if (lightningHit) return LIGHTNING;
        return penalty.active() ? ORDINARY : NONE;
    }

    List<Card> candidates(List<Card> hand, DrawPenalty penalty, TableColors colors) {
        return switch (this) {
            case LIGHTNING -> hand.stream().filter(card -> card.kind() == CardKind.SHIELD).toList();
            case ORDINARY -> hand.stream().filter(card -> penalty.canRespond(card, colors.current())).toList();
            case NONE -> List.of();
        };
    }
}
