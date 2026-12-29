package dev.gameplat.engine.games.texasholdem;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;
import java.util.stream.Collectors;

/** 沿用扑克牌面 ID。德州只按 2 到 A 排序，A 作低牌由顺子判定处理。 */
public record HoldemCard(Suit suit, Rank rank) {
    public enum Suit {
        SPADES("spades"), HEARTS("hearts"), CLUBS("clubs"), DIAMONDS("diamonds");

        private final String id;

        Suit(String id) {
            this.id = id;
        }
    }

    public enum Rank {
        TWO("2"), THREE("3"), FOUR("4"), FIVE("5"), SIX("6"), SEVEN("7"), EIGHT("8"),
        NINE("9"), TEN("10"), JACK("j"), QUEEN("q"), KING("k"), ACE("a");

        private final String id;

        Rank(String id) {
            this.id = id;
        }
    }

    private static final List<HoldemCard> DECK = buildDeck();
    private static final Map<String, HoldemCard> BY_ID = DECK.stream()
            .collect(Collectors.toUnmodifiableMap(HoldemCard::id, Function.identity()));

    public HoldemCard {
        Objects.requireNonNull(suit);
        Objects.requireNonNull(rank);
    }

    public String id() {
        return suit.id + "_" + rank.id;
    }

    public static HoldemCard fromId(String id) {
        HoldemCard card = id == null ? null : BY_ID.get(id);
        if (card == null) throw new IllegalArgumentException("Unknown Hold'em card: " + id);
        return card;
    }

    public static List<HoldemCard> deck() {
        return DECK;
    }

    static List<HoldemCard> checkedDeck(List<HoldemCard> cards) {
        if (cards == null || cards.size() != DECK.size() || !new HashSet<>(cards).containsAll(DECK)) {
            throw new IllegalArgumentException("Expected 52 distinct cards");
        }
        return List.copyOf(cards);
    }

    private static List<HoldemCard> buildDeck() {
        var deck = new ArrayList<HoldemCard>();
        for (Suit suit : Suit.values()) {
            for (Rank rank : Rank.values()) deck.add(new HoldemCard(suit, rank));
        }
        return List.copyOf(deck);
    }
}
