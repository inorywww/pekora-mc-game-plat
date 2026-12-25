package dev.gameplat.engine.games.doudizhu.cards;

import org.junit.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;

import static org.junit.Assert.*;

public class PokerDealTest {
    private static final List<Integer> SEATS = List.of(8, 0, 4);

    @Test
    public void fixedDeckDealsFromTopInSeatOrderAndKeepsLastThreeInOrder() {
        var deck = new ArrayList<>(PokerCard.deck());
        Collections.rotate(deck, 7);
        var deal = PokerDeal.fixed(deck, SEATS);
        var expected = List.copyOf(deck);
        deck.clear();
        for (int index = 0; index < 51; index++) {
            assertTrue(deal.hand(SEATS.get(index % 3)).contains(expected.get(index)));
        }
        assertEquals(expected.subList(51, 54), deal.bottom());
        assertThrows(UnsupportedOperationException.class, () -> deal.hand(0).clear());
        assertThrows(UnsupportedOperationException.class, () -> deal.bottom().clear());
        assertThrows(IllegalArgumentException.class, () -> deal.hand(1));
    }

    @Test
    public void sameSeedReproducesHandsAndBottomAcrossOtherDeals() {
        var first = PokerDeal.seeded(81, SEATS);
        var other = PokerDeal.seeded(82, SEATS);
        var again = PokerDeal.seeded(81, SEATS);
        assertNotEquals(first.hand(8), other.hand(8));
        for (int seat : SEATS) assertEquals(first.hand(seat), again.hand(seat));
        assertEquals(first.bottom(), again.bottom());
    }

    @Test
    public void everyDealPreservesAllCardsAndSortsOnlyTheHands() {
        var standard = new HashSet<>(PokerCard.deck());
        for (int seed = 0; seed < 256; seed++) {
            var deal = PokerDeal.seeded(seed, SEATS);
            assertEquals(3, deal.bottom().size());
            var dealt = new HashSet<>(deal.bottom());
            for (int seat : SEATS) {
                var hand = deal.hand(seat);
                assertEquals(17, hand.size());
                assertEquals(hand.stream().sorted(PokerCard.HAND_ORDER).toList(), hand);
                dealt.addAll(hand);
            }
            assertEquals("seed=" + seed, standard, dealt);
        }
    }

    @Test
    public void fixedDealRejectsExtraMissingDuplicateAndNullCards() {
        var deck = new ArrayList<>(PokerCard.deck());
        assertThrows(IllegalArgumentException.class, () -> PokerDeal.fixed(deck.subList(1, 54), SEATS));
        deck.add(deck.get(0));
        assertThrows(IllegalArgumentException.class, () -> PokerDeal.fixed(deck, SEATS));
        deck.remove(1);
        assertThrows(IllegalArgumentException.class, () -> PokerDeal.fixed(deck, SEATS));
        deck.set(0, null);
        assertThrows(NullPointerException.class, () -> PokerDeal.fixed(deck, SEATS));
    }

    @Test
    public void requiresThreeDistinctLogicalSeats() {
        for (var invalid : List.of(List.of(0, 1), List.of(0, 1, 2, 3), List.of(1, 2, 1),
                List.of(1, -1, 2), Arrays.asList(1, null, 2))) {
            assertThrows(IllegalArgumentException.class, () -> PokerDeal.seeded(81, invalid));
            assertThrows(IllegalArgumentException.class, () -> PokerDeal.fixed(PokerCard.deck(), invalid));
        }
    }
}
