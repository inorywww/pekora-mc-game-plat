package dev.gameplat.engine.games.doudizhu.cards;

import org.junit.Test;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;

import static dev.gameplat.engine.games.doudizhu.cards.Rank.*;
import static dev.gameplat.engine.games.doudizhu.cards.Suit.*;
import static org.junit.Assert.*;

public class PokerCardTest {
    @Test
    public void deckHasEveryFaceOnceAndStableIds() {
        var cards = PokerCard.deck();
        assertEquals(54, cards.size());
        assertEquals(54, cards.stream().distinct().count());
        assertEquals(54, cards.stream().map(PokerCard::id).distinct().count());
        for (PokerCard card : cards) {
            assertEquals(card, PokerCard.fromId(card.id()));
        }
        assertEquals(new PokerCard(TEN, HEARTS), PokerCard.fromId("hearts_10"));
        assertEquals(new PokerCard(ACE, CLUBS), PokerCard.fromId("clubs_a"));
        assertEquals(new PokerCard(SMALL_JOKER, NONE), PokerCard.fromId("small_joker"));
        assertEquals(new PokerCard(BIG_JOKER, NONE), PokerCard.fromId("big_joker"));
        assertThrows(UnsupportedOperationException.class, cards::clear);
    }

    @Test
    public void handOrderIsDescendingWithStableSuitOrder() {
        List<String> expected = new ArrayList<>(List.of("big_joker", "small_joker"));
        for (String rank : List.of("2", "a", "k", "q", "j", "10", "9", "8", "7", "6", "5", "4", "3")) {
            for (String suit : List.of("spades", "hearts", "clubs", "diamonds")) {
                expected.add(suit + "_" + rank);
            }
        }
        var cards = new ArrayList<>(PokerCard.deck());
        Collections.shuffle(cards, new Random(68));
        cards.sort(PokerCard.HAND_ORDER);
        assertEquals(expected, cards.stream().map(PokerCard::id).toList());
    }

    @Test
    public void rejectsImpossibleFacesAndUnknownIds() {
        assertThrows(IllegalArgumentException.class, () -> new PokerCard(TWO, NONE));
        assertThrows(IllegalArgumentException.class, () -> new PokerCard(BIG_JOKER, SPADES));
        assertThrows(IllegalArgumentException.class, () -> new PokerCard(SMALL_JOKER, DIAMONDS));
        assertThrows(IllegalArgumentException.class, () -> PokerCard.fromId("hearts_big_joker"));
        assertThrows(IllegalArgumentException.class, () -> PokerCard.fromId("spades_1"));
        assertThrows(NullPointerException.class, () -> new PokerCard(null, NONE));
        assertThrows(NullPointerException.class, () -> new PokerCard(THREE, null));
    }
}
