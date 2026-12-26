package dev.gameplat.engine.games.colorcards.rules;

import dev.gameplat.engine.games.colorcards.card.Card;
import dev.gameplat.engine.games.colorcards.card.CardColor;
import dev.gameplat.engine.games.colorcards.card.CardKind;

public final class SinglePlay {
    private SinglePlay() {}

    /** 仅判断正常出牌的牌面匹配，持牌身份及惩罚响应由各自阶段检查。 */
    public static boolean matches(Card top, TableColors colors, Card candidate, boolean lightningActive) {
        return switch (candidate.kind()) {
            // 自由接色也不能绕过场上限一张的限制。
            case LIGHTNING -> !lightningActive;
            case WILD, WILD_DRAW_FOUR, SHIELD, WHEEL -> true;
            case NUMBER, REVERSE, SKIP, DRAW_TWO, CLEAR_COLOR ->
                    colors.current() == CardColor.NONE || candidate.color() == colors.current()
                    || sameSymbol(top, candidate);
        };
    }

    private static boolean sameSymbol(Card top, Card candidate) {
        return top.kind() == candidate.kind()
                && (top.kind() != CardKind.NUMBER || top.number() == candidate.number());
    }
}
