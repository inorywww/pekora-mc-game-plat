package dev.gameplat.engine.games.colorcards;

import dev.gameplat.engine.games.colorcards.card.CardColor;
import dev.gameplat.engine.games.colorcards.card.CardKind;

/** 世界桌面的两堆牌。顶牌只给出可见符号与底色，不携带副本编号或任何牌序。 */
public record PublicPiles(int stockSize, int discardSize, CardKind kind, int number,
                          CardColor faceColor, boolean awaitingColor) {
    public PublicPiles {
        // 指定色只影响展示，普通彩色牌始终需要真实底色。
        boolean wild = kind == CardKind.WILD || kind == CardKind.WILD_DRAW_FOUR;
        boolean validColor = switch (kind) {
            case WILD, WILD_DRAW_FOUR, SHIELD -> true;
            case LIGHTNING -> faceColor == CardColor.NONE;
            default -> faceColor != CardColor.NONE;
        };
        if (faceColor == null || !validColor || (awaitingColor && (!wild || faceColor != CardColor.NONE))) {
            throw new IllegalArgumentException("Invalid tabletop color for " + kind);
        }
    }

    static PublicPiles from(ColorCardsRound round) {
        var top = round.top();
        boolean pending = round.awaitingColor();
        // 闪电单独传递，实际顶牌仍留在原处。自由接色时不要让旧牌提示错误的颜色。
        boolean wild = top.kind() == CardKind.WILD || top.kind() == CardKind.WILD_DRAW_FOUR;
        if (round.colors().current() == CardColor.NONE
                && (top.color() != CardColor.NONE || (wild && !pending && round.winner().isEmpty()))) {
            return new PublicPiles(round.stockSize(), round.discardPileSize(),
                    CardKind.LIGHTNING, -1, CardColor.NONE, false);
        }
        CardColor color = switch (top.kind()) {
            // 等待选色时仍保存着先前的牌色，不能用它绘制新牌。
            case WILD, WILD_DRAW_FOUR -> pending ? CardColor.NONE : round.colors().current();
            case SHIELD -> round.colors().current();
            default -> top.color();
        };
        return new PublicPiles(round.stockSize(), round.discardPileSize(), top.kind(), top.number(), color, pending);
    }
}
