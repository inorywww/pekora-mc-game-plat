package dev.gameplat.engine.games.colorcards.card;

import org.junit.Test;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import static dev.gameplat.engine.games.colorcards.card.Card.NO_NUMBER;
import static dev.gameplat.engine.games.colorcards.card.CardColor.*;
import static dev.gameplat.engine.games.colorcards.card.CardKind.*;
import static org.junit.Assert.*;

public class StandardDeckTest {
    private final List<Card> cards = StandardDeck.CURRENT.contents();

    @Test
    public void matchesEveryFaceInFourSodaShieldRules() {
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
        for (var version : StandardDeck.values()) {
            for (Card card : version.contents()) {
                if (card.kind() != WHEEL) assertEquals(card.id(), ids.get(card));
            }
        }
    }

    @Test
    public void onlyTwoNewSodaCopiesDifferFromLegacy() {
        var legacy = StandardDeck.LEGACY.contents();
        assertEquals(122, legacy.size());
        assertEquals(legacy, cards.subList(0, legacy.size()));
        assertEquals(List.of("none/lightning/3", "none/lightning/4"),
                cards.stream().filter(card -> !legacy.contains(card)).map(Card::id).toList());
        assertThrows(IllegalArgumentException.class, () -> new Card(NONE, LIGHTNING, NO_NUMBER, 5));
    }

    @Test
    public void wheelsReplaceExactlyTheFourShieldsWithoutReorderingOtherCards() {
        var wheel = StandardDeck.WHEEL.contents();
        assertEquals(124, wheel.size());
        assertEquals(List.of("none/wheel/1", "none/wheel/2", "none/wheel/3", "none/wheel/4"),
                wheel.stream().filter(c -> c.kind() == WHEEL).map(Card::id).toList());
        for (int i = 0; i < cards.size(); i++) {
            var before = cards.get(i);
            assertEquals(before.kind() == SHIELD ? new Card(NONE, WHEEL, NO_NUMBER, before.copy()) : before,
                    wheel.get(i));
        }
        assertThrows(IllegalArgumentException.class, () -> new Card(BLUE, WHEEL, NO_NUMBER, 1));
        assertThrows(IllegalArgumentException.class, () -> new Card(NONE, WHEEL, 0, 1));
        assertThrows(IllegalArgumentException.class, () -> new Card(NONE, WHEEL, NO_NUMBER, 5));
    }

    @Test
    public void eachOrderMustBeACompletePermutationOfItsOwnVersion() {
        for (var version : StandardDeck.values()) {
            var reversed = new ArrayList<>(version.contents());
            Collections.reverse(reversed);
            var ids = new ArrayList<>(reversed.stream().map(Card::id).toList());
            assertEquals(reversed.size(), ids.stream().distinct().count());
            assertEquals(reversed, DeckOrder.fromIds(ids, version));
            for (var other : StandardDeck.values()) {
                if (other != version) assertThrows(IllegalArgumentException.class, () -> DeckOrder.fromIds(ids, other));
            }
            assertThrows(IllegalArgumentException.class, () -> DeckOrder.fromIds(ids.subList(1, ids.size()), version));
            String wheel = "none/wheel/1", shield = "none/shield/1";
            int index = ids.indexOf(version == StandardDeck.WHEEL ? wheel : shield);
            ids.set(index, version == StandardDeck.WHEEL ? shield : wheel);
            assertThrows(IllegalArgumentException.class, () -> DeckOrder.fromIds(ids, version));
            ids.set(index, ids.get((index + 1) % ids.size()));
            assertThrows(IllegalArgumentException.class, () -> DeckOrder.fromIds(ids, version));
        }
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
        for (var version : StandardDeck.values()) {
            assertThrows(UnsupportedOperationException.class, version.contents()::clear);
        }
    }
}
