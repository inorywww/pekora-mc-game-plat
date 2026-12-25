package dev.gameplat.engine.games.doudizhu.cards;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;
import java.util.stream.Collectors;

public record PokerCard(Rank rank, Suit suit) {
    // 仅用于手牌展示。游戏规则比较点数时不使用花色打破平局。
    public static final Comparator<PokerCard> HAND_ORDER =
            Comparator.comparing(PokerCard::rank).reversed().thenComparing(PokerCard::suit);

    private static final List<PokerCard> DECK = buildDeck();
    private static final Map<String, PokerCard> BY_ID = DECK.stream()
            .collect(Collectors.toUnmodifiableMap(PokerCard::id, Function.identity()));

    public PokerCard {
        Objects.requireNonNull(rank);
        Objects.requireNonNull(suit);
        if (!rank.accepts(suit)) {
            throw new IllegalArgumentException("Invalid suit " + suit + " for " + rank);
        }
    }

    public String id() {
        return rank.isJoker() ? rank.id() : suit.id + "_" + rank.id();
    }

    public static PokerCard fromId(String id) {
        PokerCard card = BY_ID.get(id);
        if (card == null) throw new IllegalArgumentException("Unknown card ID: " + id);
        return card;
    }

    public static List<PokerCard> deck() {
        return DECK;
    }

    private static List<PokerCard> buildDeck() {
        List<PokerCard> deck = new ArrayList<>();
        for (Rank rank : Rank.values()) {
            for (Suit suit : Suit.values()) {
                if (rank.accepts(suit)) deck.add(new PokerCard(rank, suit));
            }
        }
        return List.copyOf(deck);
    }
}
