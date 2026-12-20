package dev.gameplat.engine.games.colorcards;

import org.junit.Test;

import java.util.List;

import static dev.gameplat.engine.games.colorcards.ColorCardsRound.Result.*;
import static dev.gameplat.engine.games.colorcards.RoundFixture.*;
import static org.junit.Assert.*;

public class OpeningEffectTest {
    @Test
    public void reverseKeepsFirstSeatWithoutTwoPlayerBonus() {
        for (var members : List.of(List.of(A, B), List.of(C, A, B))) {
            var round = withOpening(members, List.of("red/0/1"), "red/reverse/1");
            assertFalse(round.clockwise());
            assertFalse(round.bonusAvailable());
            assertEquals(A.seatId(), round.current().orElseThrow().seat());
            assertEquals(PLAYED, play(round, A, "red/0/1"));
            assertEquals((members.size() == 2 ? B : C).seatId(), round.current().orElseThrow().seat());
        }
    }

    @Test
    public void skipConsumesOnlyFirstSeatAcrossEmptyChairs() {
        var round = withOpening(List.of(C, A), List.of("red/1/1", "red/2/1"), "red/skip/1");
        assertEquals(2, round.turn().number());
        assertEquals(C.seatId(), round.current().orElseThrow().seat());
        assertEquals(REJECTED, play(round, A, "red/1/1"));
        assertEquals(PLAYED, play(round, C, "red/2/1"));
        assertEquals(A.seatId(), round.current().orElseThrow().seat());
    }

    @Test
    public void firstSeatCanAcceptOrReflectOpeningDrawTwo() {
        var members = List.of(A, B, C);
        var round = withOpening(members, List.of("red/reverse/1"), "red/draw_two/1");
        assertEquals(2, round.penaltyAmount());
        assertEquals(ACCEPTED, round.acceptPenalty(A.playerId(), round.current().orElseThrow()));
        assertEquals(9, round.hand(A.seatId()).size());
        assertEquals(B.seatId(), round.current().orElseThrow().seat());
        var reflect = withOpening(members, List.of("red/reverse/1", "blue/1/1", "none/shield/1"), "red/draw_two/1");
        assertEquals(EFFECT_PENDING, play(reflect, A, "red/reverse/1"));
        assertEquals(C.seatId(), reflect.current().orElseThrow().seat());
        assertEquals(2, reflect.penaltyAmount());
    }

    @Test
    public void clearOpeningOnlyProvidesMatchAndKeepsAllHands() {
        var round = withOpening(List.of(A, B), List.of("red/1/1", "red/2/1", "blue/3/1"), "red/clear_color/1");
        assertEquals(7, round.hand(A.seatId()).size());
        assertEquals(7, round.hand(B.seatId()).size());
        assertEquals(REJECTED, play(round, A, "blue/3/1"));
        assertEquals(PLAYED, play(round, A, "red/1/1"));
        round.verifyOwnership();
    }
}
