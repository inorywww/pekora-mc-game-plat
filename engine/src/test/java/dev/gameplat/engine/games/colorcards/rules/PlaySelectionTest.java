package dev.gameplat.engine.games.colorcards.rules;

import dev.gameplat.engine.games.colorcards.card.Card;
import dev.gameplat.engine.games.colorcards.card.CardColor;
import org.junit.Test;

import java.util.List;

import static dev.gameplat.engine.games.colorcards.card.Card.NO_NUMBER;
import static dev.gameplat.engine.games.colorcards.card.CardColor.*;
import static dev.gameplat.engine.games.colorcards.card.CardKind.*;
import static dev.gameplat.engine.games.colorcards.rules.PlaySelection.Status.*;
import static org.junit.Assert.*;

public class PlaySelectionTest {
    private static final Card TOP = red(3);
    private static final TableColors COLORS = TableColors.opening(TOP);
    private static final Card BLUE_FIVE = number(BLUE, 5);
    private static final Card SECOND_FIVE = new Card(RED, NUMBER, 5, 2);

    private static Card red(int n) {
        return number(RED, n);
    }

    private static Card number(CardColor color, int n) {
        return new Card(color, NUMBER, n, 1);
    }

    private static PlaySelection select(List<Card> hand, Card... selected) {
        return PlaySelection.evaluate(TOP, COLORS, false, hand, List.of(selected));
    }

    @Test
    public void emptySelectionUsesSinglePlayAndCannotSubmit() {
        Card bolt = new Card(NONE, LIGHTNING, NO_NUMBER, 1);
        Card wild = new Card(NONE, WILD, NO_NUMBER, 1);
        Card greenThree = number(GREEN, 3);
        var hand = List.of(BLUE_FIVE, red(5), bolt, greenThree, wild);
        var empty = PlaySelection.evaluate(TOP, COLORS, true, hand, List.of());
        assertEquals(EMPTY, empty.status());
        assertFalse(empty.canSubmit());
        assertEquals(List.of(red(5), greenThree, wild), empty.candidates());
        assertEquals(FIRST_MISMATCH, PlaySelection.evaluate(TOP, COLORS, true, hand, List.of(bolt)).status());
    }

    @Test
    public void firstMustMatchAndLastSetsNextFaceRegardlessOfHandOrder() {
        var hand = List.of(BLUE_FIVE, red(5));
        var play = select(hand, red(5), BLUE_FIVE);
        assertEquals(SAME_NUMBER, play.status());
        assertTrue(play.canSubmit());
        assertEquals(BLUE_FIVE, play.finalCard().orElseThrow());
        assertEquals(BLUE, COLORS.afterPlay(play.finalCard().orElseThrow()).current());
        var reversed = select(hand, BLUE_FIVE, red(5));
        assertEquals(FIRST_MISMATCH, reversed.status());
        assertFalse(reversed.canSubmit());
        assertTrue(reversed.finalCard().isEmpty());
    }

    @Test
    public void sameNumberAllowsTwoCopiesButStopsAtFour() {
        Card yellow = number(YELLOW, 5);
        Card green = number(GREEN, 5);
        var hand = List.of(red(5), SECOND_FIVE, BLUE_FIVE, yellow, green);
        assertEquals(List.of(BLUE_FIVE, yellow, green), select(hand, red(5), SECOND_FIVE).candidates());
        var four = select(hand, red(5), SECOND_FIVE, BLUE_FIVE, green);
        assertTrue(four.canSubmit());
        assertTrue(four.candidates().isEmpty());
        assertEquals(INVALID_COMBINATION, select(hand, red(5), SECOND_FIVE, BLUE_FIVE, green, yellow).status());
    }

    @Test
    public void onlyOffersSecondCardWhenThirdIsAvailableInSameDirection() {
        var hand = List.of(red(5), red(4), red(6), red(7), number(BLUE, 7), BLUE_FIVE);
        var single = select(hand, red(5));
        assertTrue(single.canSubmit());
        assertEquals(List.of(red(6), BLUE_FIVE), single.candidates());
        assertEquals(NO_COMPLETION, select(hand, red(5), red(4)).status());
        var pair = select(hand, red(5), red(6));
        assertEquals(NEEDS_THIRD, pair.status());
        assertFalse(pair.canSubmit());
        assertEquals(List.of(red(7)), pair.candidates());
        assertEquals(STRAIGHT, select(hand, red(5), red(6), red(7)).status());
    }

    @Test
    public void descendingStraightStopsAtFiveAndKeepsLastNumber() {
        var hand = List.of(red(4), red(5), red(6), red(7), red(8), red(9));
        var three = select(hand, red(9), red(8), red(7));
        assertEquals(List.of(red(6)), three.candidates());
        assertTrue(three.canSubmit());
        var five = select(hand, red(9), red(8), red(7), red(6), red(5));
        assertEquals(red(5), five.finalCard().orElseThrow());
        assertTrue(five.candidates().isEmpty());
        assertFalse(select(hand, red(9), red(8), red(7), red(6), red(5), red(4)).canSubmit());
    }

    @Test
    public void rejectsWraparoundMixedColorsAndDirectionChanges() {
        var hand = List.of(red(8), red(9), red(0), red(1), red(5), red(6), SECOND_FIVE, number(BLUE, 7));
        assertFalse(select(hand, red(8), red(9), red(0)).canSubmit());
        assertFalse(select(hand, red(1), red(0), red(9)).canSubmit());
        assertFalse(select(hand, red(5), red(6), number(BLUE, 7)).canSubmit());
        assertFalse(select(hand, red(5), red(6), SECOND_FIVE).canSubmit());
        assertFalse(select(hand, red(5), SECOND_FIVE, red(6)).canSubmit());
    }

    @Test
    public void cancellationKeepsInvalidSelectionAndRejectsDuplicateOrForeignCards() {
        var hand = List.of(red(5), red(6), red(7));
        var gap = select(hand, red(5), red(7));
        assertEquals(List.of(red(5), red(7)), gap.selected());
        assertFalse(gap.canSubmit());
        assertTrue(gap.candidates().isEmpty());
        assertEquals(DUPLICATE, select(hand, red(5), red(5)).status());
        assertEquals(NOT_IN_HAND, select(hand, red(5), SECOND_FIVE).status());
    }

    @Test
    public void specialCardsCanOnlyBePlayedAlone() {
        Card skip = new Card(RED, SKIP, NO_NUMBER, 1);
        Card wild = new Card(NONE, WILD, NO_NUMBER, 1);
        Card wheel = new Card(NONE, WHEEL, NO_NUMBER, 1);
        Card otherWheel = new Card(NONE, WHEEL, NO_NUMBER, 2);
        var hand = List.of(skip, wild, red(5), wheel, otherWheel);
        for (Card special : List.of(skip, wild, wheel)) {
            assertTrue(select(hand, special).canSubmit());
            assertTrue(select(hand, special).candidates().isEmpty());
            assertFalse(select(hand, red(5), special).canSubmit());
            assertFalse(select(hand, special, red(5)).canSubmit());
        }
        assertFalse(select(hand, wheel, otherWheel).canSubmit());
    }
}
