package dev.gameplat.engine.games.doudizhu.round;

import org.junit.Test;

import java.util.List;
import java.util.Set;

import static dev.gameplat.engine.games.doudizhu.round.Action.*;
import static dev.gameplat.engine.games.doudizhu.round.PlayFlowTest.*;
import static org.junit.Assert.*;

public class AutomaticPassTest {
    @Test
    public void possibleAndImpossibleResponsesShareTheSamePublicPhaseAndClock() {
        var blocked = fixed("小", "", "大");
        var legal = fixed("小", "大", "");
        for (var round : List.of(blocked, legal)) {
            play(round, 0, "小");
            round.advance(999);
            assertEquals(Phase.PLAY_PAUSE, round.publicPhase());
            assertTrue(round.actions(1).isEmpty());
            assertFalse(round.act(1, round.window(), PASS));
            round.advance(1);
        }
        assertEquals(Set.of(PLAY, PASS), legal.actions(1));
        assertEquals(Set.of(PASS), blocked.actions(1));
        assertTrue(blocked.phase().isDecision());
        assertTrue(blocked.actions(0).isEmpty());
        assertTrue(blocked.actions(2).isEmpty());
        var previous = blocked.lastMove();
        var hands = blocked.snapshot().hands();
        for (int elapsed : List.of(0, 1_000, 1_000, 999)) {
            blocked.advance(elapsed);
            legal.advance(elapsed);
            assertEquals(Phase.FOLLOW, blocked.publicPhase());
            assertEquals(legal.publicPhase(), blocked.publicPhase());
            assertEquals(legal.publicRemainingMillis(), blocked.publicRemainingMillis());
            assertEquals(previous, blocked.lastMove());
            assertEquals(hands, blocked.snapshot().hands());
        }
        assertEquals(37_001, blocked.publicRemainingMillis());
        assertEquals(1, blocked.remainingMillis());
        long expired = blocked.window();
        blocked.advance(1);
        assertFalse(blocked.act(1, expired, PASS));
        assertEquals(Set.of(PLAY, PASS), blocked.actions(2));
        assertEquals(40_000, blocked.publicRemainingMillis());
    }

    @Test
    public void onlyTheCurrentActorCanPassEarlyAndEachWaitHasItsOwnWindow() {
        var round = fixed("大", "", "");
        play(round, 0, "大");
        round.advance(1_000);
        long first = round.window();
        assertFalse(round.act(2, first, PASS));
        assertFalse(round.act(1, first, CALL));
        assertFalse(round.play(1, first, List.of(round.hand(1).get(0))));
        assertFalse(round.act(1, first - 1, PASS));
        round.advance(2_999);
        assertEquals(1, round.remainingMillis());
        assertEquals(0, round.lastMove().orElseThrow().seat());
        assertTrue(round.act(1, first, PASS));
        assertFalse(round.act(1, first, PASS));
        assertFalse(round.act(2, first, PASS));
        assertEquals(Set.of(PASS), round.actions(2));
        assertEquals(3_000, round.remainingMillis());
        long second = round.window();
        assertNotEquals(first, second);
        assertTrue(round.act(2, second, PASS));
        assertFalse(round.act(2, second, PASS));
        assertEquals(Phase.LEAD, round.phase());
        assertEquals(45_000, round.remainingMillis());
        assertEquals(Set.of(PLAY), round.actions(0));
        assertEquals(new DoudizhuRound.Move(2, List.of()), round.lastMove().orElseThrow());
    }

    @Test
    public void fullThreeSecondsAfterAVoluntaryOrTimedPassEvenIfTheClockJumps() {
        for (boolean timeout : List.of(false, true)) {
            var round = fixed("小", "大", "");
            play(round, 0, "小");
            round.advance(Long.MAX_VALUE);
            if (timeout) round.advance(Long.MAX_VALUE);
            else assertTrue(round.act(1, round.window(), PASS));
            assertEquals(Phase.AUTO_PASS, round.phase());
            assertEquals(3_000, round.remainingMillis());
            assertEquals(Set.of(PASS), round.actions(2));
            round.advance(Long.MAX_VALUE);
            assertEquals(Phase.LEAD, round.phase());
            assertEquals(45_000, round.remainingMillis());
        }
    }

    @Test
    public void bombAndTwoAutomaticPassesTakeEightSecondsIncludingRestartsAndReplacement() {
        var round = fixed("2222小", "", "大");
        play(round, 0, "2222");
        var saved = round.snapshot();
        round = DoudizhuRound.restore(SEATS, saved);
        round.advance(1_999);
        assertEquals(Phase.PLAY_PAUSE, round.phase());
        round.advance(1);
        for (int seat : List.of(1, 2)) {
            assertEquals(Set.of(PASS), round.actions(seat));
            assertEquals(3_000, round.remainingMillis());
            round.advance(2_300);
            long beforeSave = round.window();
            round = DoudizhuRound.restore(SEATS, round.snapshot());
            assertFalse(round.act(seat, beforeSave, PASS));
            long beforeReplacement = round.window();
            round.renewWindow();
            assertFalse(round.act(seat, beforeReplacement, PASS));
            assertEquals(700, round.remainingMillis());
            assertEquals(37_700, round.publicRemainingMillis());
            round.advance(699);
            assertEquals(Phase.AUTO_PASS, round.phase());
            round.advance(1);
            assertEquals(new DoudizhuRound.Move(seat, List.of()), round.lastMove().orElseThrow());
        }
        assertEquals(Phase.LEAD, round.phase());
        assertEquals(45_000, round.remainingMillis());
        assertEquals(1, round.bombs());
        assertEquals(saved.played(), round.played());
    }
}
