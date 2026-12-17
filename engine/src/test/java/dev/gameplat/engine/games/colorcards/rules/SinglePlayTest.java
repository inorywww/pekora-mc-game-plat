package dev.gameplat.engine.games.colorcards.rules;

import dev.gameplat.engine.games.colorcards.card.Card;
import dev.gameplat.engine.games.colorcards.card.CardKind;
import dev.gameplat.engine.games.colorcards.card.StandardDeck;
import org.junit.Test;

import java.util.List;

import static dev.gameplat.engine.games.colorcards.card.Card.NO_NUMBER;
import static dev.gameplat.engine.games.colorcards.card.CardColor.*;
import static dev.gameplat.engine.games.colorcards.card.CardKind.*;
import static dev.gameplat.engine.games.colorcards.rules.SinglePlay.matches;
import static org.junit.Assert.*;

public class SinglePlayTest {
    private final Card redFive = new Card(RED, NUMBER, 5, 1);
    private final TableColors red = TableColors.opening(redFive);

    @Test
    public void numbersMatchByColorOrValueButNotByKindAlone() {
        assertTrue(matches(redFive, red, new Card(RED, NUMBER, 0, 1), false));
        assertTrue(matches(redFive, red, new Card(BLUE, NUMBER, 5, 1), false));
        assertFalse(matches(redFive, red, new Card(BLUE, NUMBER, 6, 1), false));
        assertFalse(matches(redFive, red, new Card(BLUE, SKIP, NO_NUMBER, 1), false));
    }

    @Test
    public void coloredActionsMatchByColorOrExactFunction() {
        var actions = List.of(REVERSE, SKIP, DRAW_TWO, CLEAR_COLOR);
        for (CardKind kind : actions) {
            Card top = new Card(RED, kind, NO_NUMBER, 1);
            assertTrue(matches(redFive, red, top, false));
            assertFalse(matches(top, red, new Card(GREEN, NUMBER, 0, 1), false));
            for (CardKind next : actions) {
                assertEquals(kind == next, matches(top, red, new Card(GREEN, next, NO_NUMBER, 1), false));
            }
        }
    }

    @Test
    public void colorlessCardsAreUnrestrictedExceptForSecondLightning() {
        for (CardKind kind : List.of(WILD, WILD_DRAW_FOUR, SHIELD, LIGHTNING)) {
            Card card = new Card(NONE, kind, NO_NUMBER, 1);
            assertTrue(matches(redFive, red, card, false));
            assertEquals(kind != LIGHTNING, matches(redFive, red, card, true));
        }
    }

    @Test
    public void chosenColorReplacesOldMatchAndFreePlayStillBlocksLightning() {
        Card wild = new Card(NONE, WILD, NO_NUMBER, 1);
        TableColors blue = red.afterChoice(wild, BLUE);
        assertTrue(matches(wild, blue, new Card(BLUE, NUMBER, 2, 1), false));
        assertFalse(matches(wild, blue, redFive, false));

        TableColors free = blue.afterPlay(new Card(NONE, LIGHTNING, NO_NUMBER, 1));
        for (Card card : StandardDeck.cards()) {
            assertEquals(card.kind() != LIGHTNING, matches(wild, free, card, true));
        }
    }
}
