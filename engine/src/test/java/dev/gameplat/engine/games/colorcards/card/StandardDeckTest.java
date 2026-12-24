package dev.gameplat.engine.games.colorcards.card;

import org.junit.Test;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import static dev.gameplat.engine.games.colorcards.card.Card.NO_NUMBER;
import static dev.gameplat.engine.games.colorcards.card.CardColor.*;
import static dev.gameplat.engine.games.colorcards.card.CardKind.*;
import static org.junit.Assert.*;

public class StandardDeckTest {
    private final List<Card> cards = StandardDeck.cards();

    @Test
    public void matchesEveryFaceInDefaultRules() {
        assertEquals(124, cards.size());
        for (CardColor color : List.of(RED, YELLOW, BLUE, GREEN)) {
            for (int number = 0; number <= 9; number++) {
                checkCopies(color, NUMBER, number, 2);
            }
            checkCopies(color, REVERSE, NO_NUMBER, 2);
            checkCopies(color, SKIP, NO_NUMBER, 2);
            checkCopies(color, DRAW_TWO, NO_NUMBER, 2);
            checkCopies(color, CLEAR_COLOR, NO_NUMBER, 1);
        }
        checkCopies(NONE, WILD, NO_NUMBER, 4);
        checkCopies(NONE, WILD_DRAW_FOUR, NO_NUMBER, 4);
        checkCopies(NONE, SHIELD, NO_NUMBER, 4);
        checkCopies(NONE, LIGHTNING, NO_NUMBER, 4);
    }

    private void checkCopies(CardColor color, CardKind kind, int number, int expected) {
        for (int copy = 1; copy <= expected; copy++) {
            Card card = new Card(color, kind, number, copy);
            assertTrue(card.toString(), cards.contains(card));
        }
    }

    @Test
    public void idsAreUniqueAndStableAcrossDecks() {
        Map<Card, String> ids = cards.stream().collect(Collectors.toMap(card -> card, Card::id));
        assertEquals(124, ids.values().stream().distinct().count());
        assertEquals("red/5/1", new Card(RED, NUMBER, 5, 1).id());
        assertEquals("red/5/2", new Card(RED, NUMBER, 5, 2).id());
        assertEquals("none/lightning/2", new Card(NONE, LIGHTNING, NO_NUMBER, 2).id());
        for (Card card : StandardDeck.cards()) {
            assertEquals(card.id(), ids.get(card));
        }
    }

    @Test
    public void onlyTwoNewSodaCopiesDifferFromLegacy() {
        var legacy = StandardDeck.LEGACY.contents();
        assertEquals(122, legacy.size());
        assertTrue(cards.containsAll(legacy));
        assertEquals(List.of("none/lightning/3", "none/lightning/4"),
                cards.stream().filter(card -> !legacy.contains(card)).map(Card::id).toList());
        assertThrows(IllegalArgumentException.class, () -> new Card(NONE, LIGHTNING, NO_NUMBER, 5));
    }

    @Test
    public void rejectsInvalidFacesAndCopies() {
        assertThrows(IllegalArgumentException.class, () -> new Card(NONE, NUMBER, 0, 1));
        assertThrows(IllegalArgumentException.class, () -> new Card(RED, WILD, NO_NUMBER, 1));
        assertThrows(IllegalArgumentException.class, () -> new Card(RED, NUMBER, 10, 1));
        assertThrows(IllegalArgumentException.class, () -> new Card(RED, SKIP, 0, 1));
        assertThrows(IllegalArgumentException.class, () -> new Card(RED, NUMBER, 0, 0));
        assertThrows(IllegalArgumentException.class, () -> new Card(RED, CLEAR_COLOR, NO_NUMBER, 2));
    }

    @Test
    public void standardDeckCannotBeModified() {
        assertThrows(UnsupportedOperationException.class, cards::clear);
    }
}
