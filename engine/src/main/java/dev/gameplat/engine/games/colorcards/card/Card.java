package dev.gameplat.engine.games.colorcards.card;

import java.util.Objects;

public record Card(CardColor color, CardKind kind, int number, int copy) {
    public static final int NO_NUMBER = -1;

    public Card {
        validateFace(color, kind, number);
        if (copy < 1 || copy > kind.copies) {
            throw new IllegalArgumentException("Invalid copy for " + kind);
        }
    }

    public static void validateFace(CardColor color, CardKind kind, int number) {
        Objects.requireNonNull(color);
        Objects.requireNonNull(kind);
        if (!kind.accepts(color)) {
            throw new IllegalArgumentException("Invalid color for " + kind);
        }
        if (kind == CardKind.NUMBER ? (number < 0 || number > 9) : number != NO_NUMBER) {
            throw new IllegalArgumentException("Invalid number for " + kind);
        }
    }

    // 副本号从 1 开始。牌组内的身份不随洗牌、换手或枚举顺序变化。
    public String id() {
        String face = kind == CardKind.NUMBER ? Integer.toString(number) : kind.key;
        return color.key + "/" + face + "/" + copy;
    }
}
