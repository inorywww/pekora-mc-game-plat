package dev.gameplat.engine.games.colorcards;

import org.junit.Test;

import java.util.ArrayList;
import java.util.List;

import static dev.gameplat.engine.games.colorcards.RoundFixture.*;
import static org.junit.Assert.*;

public class TurnPacingTest {
    @Test
    public void unopposedDrawTwoIncludesFlightThenGrantsAFullDecision() {
        var cards = new ArrayList<String>();
        for (int i = 0; i < 7; i++) {
            cards.add(i == 0 ? "red/draw_two/1" : "red/" + i + "/1");
            cards.add("blue/" + i + "/1");
        }
        var time = new Time();
        var round = time.start(List.of(A, B), cards);
        var token = round.current().orElseThrow();
        play(round, A, "red/draw_two/1");
        assertEquals(B.seatId(), round.turn().seat());
        assertEquals(9, round.handSize(B.seatId()));
        assertEquals(2850, round.remainingMillis());
        assertFalse(round.publicTimer().hasDecision());
        time.now = 2849;
        assertFalse(round.tick());
        assertEquals(ColorCardsRound.Result.REJECTED, round.draw(A.playerId(), token));
        time.now++;
        assertTrue(round.tick());
        assertFalse(round.tick());
        assertEquals(9, round.handSize(B.seatId()));
        assertEquals(30000, round.remainingMillis());
    }

    @Test
    public void manualAcceptanceUsesShorterHoldAndDoesNotAdvanceTwice() {
        var time = new Time();
        var round = time.start(List.of(A, B), List.of("red/draw_two/1", "none/shield/1"));
        play(round, A, "red/draw_two/1");
        var response = round.current().orElseThrow();
        assertEquals(ColorCardsRound.Result.ACCEPTED, round.acceptPenalty(B.playerId(), response));
        assertEquals(2350, round.remainingMillis());
        assertEquals(ColorCardsRound.Result.REJECTED, round.acceptPenalty(B.playerId(), response));
        time.finish(round);
        assertEquals(A.seatId(), round.current().orElseThrow().seat());
        assertEquals(9, round.handSize(B.seatId()));
    }

    @Test
    public void largePenaltiesAndRecyclesUseActualFlightSegments() {
        assertEquals(2550, TurnPacing.penalty(4, false, 400).after(0));
        assertEquals(2350, TurnPacing.penalty(4, true, 400).after(0));
        assertEquals(1750, TurnPacing.penalty(8, true, 600).after(0));
        assertEquals(1950, TurnPacing.penalty(12, false, 800).after(0));
        assertEquals(1600, TurnPacing.flight(5, 12));
        assertEquals(0, TurnPacing.flight(0, 0));
        assertEquals(3000, TurnPacing.penalty(4, false, TurnPacing.flight(2, 4)).after(400));
    }

    @Test
    public void onlyOneExtendedHoldPerSeatAndNoExtraDelayForSodaHit() {
        assertEquals(2150, TurnPacing.AUTO_DRAW.after(0));
        assertEquals(2250, TurnPacing.SKIP.after(0));
        assertEquals(2150, TurnPacing.SHIELD.after(0));
        assertEquals(2050, TurnPacing.SODA_MISS.after(0));
        assertEquals(2550, TurnPacing.SODA_MISS.then(TurnPacing.AUTO_DRAW).after(0));
        assertEquals(1850, TurnPacing.SODA_CHECK.then(new TurnPacing.Hold(1200, false)).after(0));
        assertEquals(3000, TurnPacing.SHIELD.then(TurnPacing.penalty(2, false, 400)).after(300));
    }
}
