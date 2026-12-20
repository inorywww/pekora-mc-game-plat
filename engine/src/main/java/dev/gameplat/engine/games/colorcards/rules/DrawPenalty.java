package dev.gameplat.engine.games.colorcards.rules;

import dev.gameplat.engine.games.colorcards.card.Card;
import dev.gameplat.engine.games.colorcards.card.CardColor;
import dev.gameplat.engine.games.colorcards.card.CardKind;

/** 普通摸牌惩罚独立累计，不包含闪电罚摸。 */
public record DrawPenalty(int amount) {
    public static final DrawPenalty NONE = new DrawPenalty(0);
    private static final int LIMIT = 12;

    public DrawPenalty {
        if (amount < 0 || amount > LIMIT || amount % 2 != 0) {
            throw new IllegalArgumentException("Invalid draw penalty: " + amount);
        }
    }

    public boolean active() {
        return amount > 0;
    }

    public boolean capped() {
        return amount == LIMIT;
    }

    public boolean canRespond(Card card, CardColor current) {
        if (!active()) return false;
        // 封顶只限制增加张数，反弹、转移和抵消仍然可用。
        return switch (card.kind()) {
            case REVERSE, SKIP -> card.color() == current;
            case SHIELD -> true;
            default -> canAdd(card.kind());
        };
    }

    public boolean canAdd(CardKind kind) {
        int extra = increment(kind);
        return extra > 0 && amount + extra <= LIMIT;
    }

    public DrawPenalty add(CardKind kind) {
        if (!canAdd(kind)) throw new IllegalArgumentException("Cannot stack " + kind);
        return new DrawPenalty(amount + increment(kind));
    }

    private static int increment(CardKind kind) {
        return switch (kind) {
            case DRAW_TWO -> 2;
            case WILD_DRAW_FOUR -> 4;
            default -> 0;
        };
    }
}
