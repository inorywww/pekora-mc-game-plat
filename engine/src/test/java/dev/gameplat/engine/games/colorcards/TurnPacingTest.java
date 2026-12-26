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
        assertEquals(7, round.handSize(B.seatId()));
        assertTrue(round.automatic());
        assertEquals(15000, round.publicRemainingMillis());
        assertEquals(3000, round.remainingMillis());
        time.now = 2999;
        assertFalse(round.tick());
        time.now++;
        assertTrue(round.tick());
        assertEquals(9, round.handSize(B.seatId()));
        assertEquals(2000, round.remainingMillis());
        assertFalse(round.publicTimer().hasDecision());
        time.now = 4999;
        assertFalse(round.tick());
        assertEquals(ColorCardsRound.Result.REJECTED, round.draw(A.playerId(), token));
        time.now++;
        assertTrue(round.tick());
        assertFalse(round.tick());
        assertEquals(9, round.handSize(B.seatId()));
        assertEquals(30000, round.remainingMillis());
    }

    @Test
    public void manualAcceptanceUsesSameHoldAndDoesNotAdvanceTwice() {
        var time = new Time();
        var round = time.start(List.of(A, B), List.of("red/draw_two/1", "none/shield/1"));
        play(round, A, "red/draw_two/1");
        var response = round.current().orElseThrow();
        assertEquals(ColorCardsRound.Result.ACCEPTED, round.acceptPenalty(B.playerId(), response));
        assertEquals(2000, round.remainingMillis());
        assertEquals(ColorCardsRound.Result.REJECTED, round.acceptPenalty(B.playerId(), response));
        time.finish(round);
        assertEquals(A.seatId(), round.current().orElseThrow().seat());
        assertEquals(9, round.handSize(B.seatId()));
    }

    @Test
    public void shieldAndSkipIncludeFlightWithinTwoSeconds() {
        var time = new Time();
        var round = time.start(List.of(A, B), List.of("red/draw_two/1", "none/shield/1", "red/skip/1"));
        play(round, A, "red/draw_two/1");
        play(round, B, "none/shield/1");
        assertEquals(2000, round.remainingMillis());
        time.finish(round);
        play(round, A, "red/skip/1");
        assertEquals(2000, round.remainingMillis());
        time.finish(round);
        assertEquals(4000, time.now);
    }

    @Test
    public void amountDoesNotAddExtraTimeToPenalty() {
        var time = new Time();
        var round = time.start(List.of(A, B), List.of("none/wild_draw_four/1", "none/wild_draw_four/2",
                "none/wild_draw_four/3", "none/shield/1"));
        for (int i = 1; i <= 3; i++) {
            var actor = i == 2 ? B : A;
            play(round, actor, "none/wild_draw_four/" + i);
            round.chooseColor(actor.playerId(), round.current().orElseThrow(),
                    dev.gameplat.engine.games.colorcards.card.CardColor.RED);
        }
        assertEquals(12, round.penaltyAmount());
        assertEquals(ColorCardsRound.Result.ACCEPTED, round.acceptPenalty(B.playerId(), round.current().orElseThrow()));
        assertEquals(2000, round.remainingMillis());
        assertEquals(18, round.handSize(B.seatId()));
        round.verifyOwnership();
    }
}
