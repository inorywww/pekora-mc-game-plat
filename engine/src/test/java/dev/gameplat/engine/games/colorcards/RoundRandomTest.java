package dev.gameplat.engine.games.colorcards;

import dev.gameplat.engine.games.colorcards.card.Card;
import dev.gameplat.engine.games.colorcards.card.CardColor;
import dev.gameplat.engine.games.colorcards.card.DeckOrder;
import dev.gameplat.engine.games.colorcards.card.StandardDeck;
import org.junit.Test;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;

import static dev.gameplat.engine.games.colorcards.card.CardColor.*;
import static org.junit.Assert.*;

public class RoundRandomTest {
    private static final List<Integer> SEATS = List.of(3, 1);
    private final List<Card> deck = StandardDeck.cards();
    private final List<String> ids = new ArrayList<>(deck.stream().map(Card::id).toList());

    @Test
    public void seedReproducesDeckSeatAndSubsequentShuffles() {
        RoundRandom a = RoundRandom.seeded(42, SEATS);
        RoundRandom b = RoundRandom.seeded(42, SEATS);
        assertEquals(a.initialDeck(), b.initialDeck());
        assertEquals(deck.size(), a.initialDeck().size());
        assertEquals(new HashSet<>(deck), new HashSet<>(a.initialDeck()));
        assertNotEquals(a.initialDeck(), RoundRandom.seeded(43, SEATS).initialDeck());
        assertTrue(SEATS.contains(a.firstSeat()));
        assertEquals(a.firstSeat(), b.firstSeat());
        assertEquals(a.reshuffle(deck), b.reshuffle(deck));
    }

    @Test
    public void lightningUsesOnlyFourColorsAndDoesNotDependOnShuffling() {
        RoundRandom a = RoundRandom.seeded(17, SEATS);
        RoundRandom b = RoundRandom.seeded(17, SEATS);
        var seen = new HashSet<CardColor>();
        for (int i = 0; i < 64; i++) {
            a.reshuffle(deck);
            CardColor color = a.nextLightningColor();
            assertEquals(color, b.nextLightningColor());
            seen.add(color);
        }
        assertEquals(new HashSet<>(List.of(RED, BLUE, GREEN, YELLOW)), seen);
    }

    @Test
    public void scriptLocksOrderSeatAndColorsEvenIfInputsChange() {
        Collections.reverse(ids);
        var colors = new ArrayList<>(List.of(BLUE, RED));
        RoundRandom round = RoundRandom.scripted(7, SEATS, ids, 3, colors);
        colors.clear();
        ids.clear();
        var expected = new ArrayList<>(deck);
        Collections.reverse(expected);
        assertEquals(expected, round.initialDeck());
        assertEquals(3, round.firstSeat());
        assertEquals(BLUE, round.nextLightningColor());
        assertEquals(RED, round.nextLightningColor());
        assertThrows(IllegalStateException.class, round::nextLightningColor);
        assertThrows(UnsupportedOperationException.class, round.initialDeck()::clear);
    }

    @Test
    public void rejectsMissingExtraDuplicateAndUnknownCards() {
        ids.add(ids.get(0));
        assertThrows(IllegalArgumentException.class, () -> DeckOrder.fromIds(ids));
        ids.remove(0);
        ids.set(0, ids.get(1));
        assertThrows(IllegalArgumentException.class, () -> DeckOrder.fromIds(ids));
        ids.set(0, "red/5/3");
        assertThrows(IllegalArgumentException.class, () -> DeckOrder.fromIds(ids));
        ids.remove(0);
        assertThrows(IllegalArgumentException.class, () -> DeckOrder.fromIds(ids));
    }

    @Test
    public void rejectsInvalidSeatsAndColorlessLightning() {
        assertThrows(IllegalArgumentException.class, () -> RoundRandom.seeded(1, List.of(1, 1)));
        assertThrows(IllegalArgumentException.class,
                () -> RoundRandom.seeded(1, List.of(0, 1, 2, 3, 4, 5, 6, 7, 8)));
        assertThrows(IllegalArgumentException.class, () -> RoundRandom.seeded(1, List.of(0)));
        assertThrows(IllegalArgumentException.class, () -> RoundRandom.scripted(1, SEATS, ids, 2, List.of()));
        assertThrows(IllegalArgumentException.class, () -> RoundRandom.scripted(1, SEATS, ids, 1, List.of(NONE)));
    }
}
