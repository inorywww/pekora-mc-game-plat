package dev.gameplat.engine.games.doudizhu.cards;

/** 同点手牌按此顺序展示。只有大小王没有花色。 */
public enum Suit {
    SPADES("spades"), HEARTS("hearts"), CLUBS("clubs"), DIAMONDS("diamonds"), NONE("none");

    final String id;

    Suit(String id) {
        this.id = id;
    }
}
