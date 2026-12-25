package dev.gameplat.engine.games.doudizhu.cards;

/** 自然顺序按斗地主点数从小到大。稳定标识独立于枚举序号。 */
public enum Rank {
    THREE("3"), FOUR("4"), FIVE("5"), SIX("6"), SEVEN("7"), EIGHT("8"), NINE("9"), TEN("10"),
    JACK("j"), QUEEN("q"), KING("k"), ACE("a"), TWO("2"), SMALL_JOKER("small_joker"), BIG_JOKER("big_joker");

    private final String id;

    Rank(String id) {
        this.id = id;
    }

    public String id() {
        return id;
    }

    public boolean isJoker() {
        return this == SMALL_JOKER || this == BIG_JOKER;
    }

    boolean accepts(Suit suit) {
        return isJoker() == (suit == Suit.NONE);
    }
}
