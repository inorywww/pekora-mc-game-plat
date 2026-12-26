package dev.gameplat.engine.games.colorcards.rules;

import dev.gameplat.engine.games.colorcards.card.Card;
import dev.gameplat.engine.games.colorcards.card.CardKind;
import org.junit.Test;

import java.util.List;

import static dev.gameplat.engine.games.colorcards.card.Card.NO_NUMBER;
import static dev.gameplat.engine.games.colorcards.card.CardColor.*;
import static dev.gameplat.engine.games.colorcards.card.CardKind.*;
import static org.junit.Assert.*;

public class TableColorsTest {
    private final Card redFive = new Card(RED, NUMBER, 5, 1);
    private final Card shield = new Card(NONE, SHIELD, NO_NUMBER, 1);
    private final TableColors red = TableColors.opening(redFive);

    @Test
    public void bothWildKindsAllowKeepingOrChangingColor() {
        for (CardKind kind : List.of(WILD, WILD_DRAW_FOUR)) {
            Card wild = new Card(NONE, kind, NO_NUMBER, 1);
            assertEquals(red, red.afterChoice(wild, RED));
            assertEquals(new TableColors(BLUE, BLUE), red.afterChoice(wild, BLUE));
            assertThrows(IllegalArgumentException.class, () -> red.afterChoice(wild, NONE));
            assertThrows(IllegalArgumentException.class, () -> red.afterPlay(wild));
        }
    }

    @Test
    public void lightningAndActiveShieldKeepLastChoiceUntilColoredPlay() {
        TableColors blue = red.afterChoice(new Card(NONE, WILD, NO_NUMBER, 1), BLUE);
        TableColors free = blue.afterPlay(new Card(NONE, LIGHTNING, NO_NUMBER, 1));
        assertEquals(new TableColors(NONE, BLUE), free);
        assertEquals(free, free.afterPlay(shield));
        assertEquals(red, free.afterPlay(redFive));
        assertEquals(new TableColors(GREEN, GREEN), free.afterPlay(new Card(GREEN, CLEAR_COLOR, NO_NUMBER, 1)));
    }

    @Test
    public void wheelGivesFreePlayWithoutChangingSodaColorOrAllowingAnotherSoda() {
        var wheel = new Card(NONE, WHEEL, NO_NUMBER, 1);
        var soda = new Card(NONE, LIGHTNING, NO_NUMBER, 1);
        var blue = red.afterChoice(new Card(NONE, WILD, NO_NUMBER, 1), BLUE);
        var free = blue.afterPlay(wheel);
        assertEquals(new TableColors(NONE, BLUE), free);
        assertEquals(free, blue.afterPlay(soda).afterPlay(wheel));
        assertTrue(SinglePlay.matches(wheel, free, redFive, true));
        assertFalse(SinglePlay.matches(wheel, free, soda, true));
        assertEquals(red, free.afterPlay(redFive));
        assertThrows(IllegalArgumentException.class, () -> blue.afterChoice(wheel, GREEN));
        assertThrows(IllegalArgumentException.class, () -> TableColors.opening(wheel));
    }

    @Test
    public void defensiveShieldPreservesBothColorsAndStackedDrawTwoRecolors() {
        assertEquals(red, red.afterDefense(shield));
        TableColors free = red.afterPlay(shield);
        assertEquals(new TableColors(NONE, RED), free);
        assertEquals(free, free.afterDefense(shield));
        assertEquals(new TableColors(YELLOW, YELLOW), red.afterDefense(new Card(YELLOW, DRAW_TWO, NO_NUMBER, 1)));
    }

    @Test
    public void rejectsColorlessOpeningAndInconsistentColors() {
        assertThrows(IllegalArgumentException.class, () -> TableColors.opening(shield));
        assertThrows(IllegalArgumentException.class, () -> new TableColors(RED, BLUE));
        assertThrows(IllegalArgumentException.class, () -> red.afterChoice(redFive, GREEN));
    }
}
