package dev.gameplat.engine.games.colorcards.rules;

import dev.gameplat.engine.games.colorcards.card.Card;
import dev.gameplat.engine.games.colorcards.card.CardColor;
import dev.gameplat.engine.games.colorcards.card.CardKind;

import java.util.Objects;

import static dev.gameplat.engine.games.colorcards.card.CardColor.NONE;

/** current 为 NONE 时自由接色，lightning 始终保留最近一次有效颜色。 */
public record TableColors(CardColor current, CardColor lightning) {
    public TableColors {
        Objects.requireNonNull(current);
        Objects.requireNonNull(lightning);
        if (lightning == NONE || (current != NONE && current != lightning)) {
            throw new IllegalArgumentException("Inconsistent table colors");
        }
    }

    public static TableColors opening(Card first) {
        return colored(first.color());
    }

    private static TableColors colored(CardColor color) {
        return new TableColors(color, color);
    }

    // 只处理已确定的牌色，无需选色的牌可直接使用此入口。
    public TableColors afterPlay(Card card) {
        return switch (card.kind()) {
            case WILD, WILD_DRAW_FOUR -> throw new IllegalArgumentException("Choose a color first");
            case LIGHTNING, SHIELD, WHEEL -> new TableColors(NONE, lightning);
            default -> colored(card.color());
        };
    }

    public TableColors afterChoice(Card card, CardColor choice) {
        if (card.kind() != CardKind.WILD && card.kind() != CardKind.WILD_DRAW_FOUR) {
            throw new IllegalArgumentException("Only wild cards accept a color choice");
        }
        return colored(choice);
    }

    // 防御护盾只抵消惩罚，不能触发主动护盾的自由接色效果。
    public TableColors afterDefense(Card card) {
        return switch (card.kind()) {
            case SHIELD -> this;
            case DRAW_TWO, REVERSE, SKIP -> colored(card.color());
            case WILD_DRAW_FOUR -> throw new IllegalArgumentException("Choose a color first");
            default -> throw new IllegalArgumentException("Not a defense card");
        };
    }
}
