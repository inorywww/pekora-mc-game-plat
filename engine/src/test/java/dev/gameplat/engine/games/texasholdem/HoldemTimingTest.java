package dev.gameplat.engine.games.texasholdem;

import org.junit.Test;

import java.util.List;
import java.util.Map;

import static dev.gameplat.engine.games.texasholdem.BettingScenario.*;
import static dev.gameplat.engine.games.texasholdem.HoldemScenario.*;
import static dev.gameplat.engine.games.texasholdem.betting.BetDecision.Action.*;
import static org.junit.Assert.*;

public class HoldemTimingTest {
    @Test
    public void decisionAgeExcludesDealAndPauseAndResetsOnEachNewOffer() {
        var clock = new Clock();
        var match = headsUp(clock);
        clock.millis = 7_000;
        assertEquals(0, match.decisionElapsedMillis());
        turn(match, 0);
        clock.millis += 1_500;
        assertEquals(1_500, match.decisionElapsedMillis());
        match.pause();
        clock.millis += 34_000;
        assertEquals(0, match.decisionElapsedMillis());
        match.resume();
        assertEquals(1_500, match.decisionElapsedMillis());
        play(match, 0, CALL);
        assertEquals(0, match.decisionElapsedMillis());
        clock.millis += 45_000;
        assertEquals(0, match.decisionElapsedMillis());
    }

    @Test
    public void delayedOpeningAndFlopEachGetFullTimeOnlyAfterServerRelease() {
        var clock = new Clock();
        var match = headsUp(clock);
        clock.millis = 60_000;
        assertTrue(match.showingDeal());
        assertFalse(match.tick());
        assertTrue(match.actor().isEmpty());
        assertTrue(match.decisionFor(0).isEmpty());
        assertEquals(0, match.remainingMillis());
        assertFalse(match.finishDeal(2, 0));
        assertFalse(match.finishDeal(1, 3));
        assertTrue(match.finishDeal(1, 0));
        assertEquals(45_000, match.remainingMillis());
        clock.millis += 3_000;
        assertFalse(match.tick());
        assertEquals(42_000, match.remainingMillis());
        assertFalse(match.finishDeal(1, 0));
        var first = turn(match, 0);
        reject(match, 0, first.id(), RAISE, 39);
        assertEquals(42_000, match.remainingMillis());
        clock.millis += 41_999;
        assertEquals(1, match.remainingMillis());
        assertTrue(match.submit(0, first.id(), CALL, 0));
        assertFalse(match.submit(0, first.id(), CALL, 0));
        assertFalse(match.tick());
        assertEquals(40, match.hand().pot());
        assertEquals(45_000, match.remainingMillis());
        play(match, 1, CHECK);
        assertTrue(match.showingDeal());
        clock.millis += 35_000;
        assertFalse(match.tick());
        assertFalse(match.finishDeal(1, 0));
        assertTrue(match.finishDeal(1, 3));
        assertEquals(45_000, match.remainingMillis());
        turn(match, 1);
    }

    @Test
    public void timeoutAndLateRaiseOnSameTickOnlyFoldOnceInEitherOrder() {
        for (boolean tickFirst : List.of(false, true)) {
            for (long elapsed : List.of(45_000L, 45_001L, 80_000L)) {
                var clock = new Clock();
                var match = fixed(FOUR, FOUR_PLAYER_DECK, clock);
                var first = turn(match, 37);
                clock.millis = elapsed;
                if (tickFirst) assertTrue(match.tick());
                assertFalse(match.submit(37, first.id(), RAISE, 60));
                assertFalse(match.tick());
                assertFalse(match.submit(37, first.id(), CALL, 0));
                assertTrue(row(match, 37).folded());
                assertEquals(30, match.hand().pot());
                assertEquals(1000, row(match, 37).balance());
                turn(match, 12);
                assertEquals(45_000, match.remainingMillis());
            }
        }
    }

    @Test
    public void freeTimeoutChecksExactlyOnceAndNeverFoldsOrRaises() {
        var clock = new Clock();
        var match = headsUp(clock);
        play(match, 0, CALL);
        var blind = turn(match, 1);
        clock.millis = 44_999;
        assertFalse(match.tick());
        clock.millis++;
        assertFalse(match.submit(1, blind.id(), ALL_IN, 1000));
        assertTrue(match.showingDeal());
        assertEquals(3, match.viewFor(null).board().size());
        assertEquals(40, match.hand().pot());
        assertFalse(row(match, 1).folded());
        assertFalse(match.tick());
        assertTrue(match.finishDeal(1, 3));
        reject(match, 1, blind.id(), CHECK, 0);
        clock.millis += 45_000;
        assertTrue(match.tick());
        assertFalse(match.tick());
        turn(match, 0);
        assertEquals(45_000, match.remainingMillis());
        assertEquals(3, match.viewFor(null).board().size());
    }

    @Test
    public void pauseFreezesOnlyRemainingBudgetAndInvalidatesOldRequests() {
        var clock = new Clock();
        var match = headsUp(clock);
        var first = turn(match, 0);
        clock.millis = 8_000;
        match.pause();
        assertTrue(match.paused());
        clock.millis += 60_000;
        match.pause();
        assertFalse(match.tick());
        assertEquals(37_000, match.remainingMillis());
        assertTrue(match.actor().isEmpty());
        reject(match, 0, first.id(), CALL, 0);
        match.resume();
        assertNotEquals(first.id(), turn(match, 0).id());
        reject(match, 0, first.id(), CALL, 0);
        clock.millis += 34_000;
        match.resume();
        assertEquals(3_000, match.remainingMillis());
        match.pause();
        clock.millis += 120_000;
        match.resume();
        clock.millis += 2_999;
        assertFalse(match.tick());
        assertEquals(1, match.remainingMillis());
        clock.millis++;
        assertTrue(match.tick());
        assertFalse(match.tick());
        assertEquals(1, match.bettingEnd().orElseThrow().soleWinner().orElseThrow());
        assertEquals(0, match.remainingMillis());
    }

    @Test
    public void pauseDuringDealCannotStartTimerAndDueActionPrecedesPause() {
        var clock = new Clock();
        var match = fixed(FOUR, FOUR_PLAYER_DECK, clock);
        match.pause();
        clock.millis = 42_000;
        assertFalse(match.finishDeal(1, 0));
        match.resume();
        assertTrue(match.finishDeal(1, 0));
        clock.millis += 45_000;
        match.pause();
        assertTrue(row(match, 37).folded());
        assertEquals(45_000, match.remainingMillis());
        clock.millis += 45_000;
        match.resume();
        turn(match, 12);
        assertEquals(45_000, match.remainingMillis());
        assertFalse(match.tick());
    }

    @Test
    public void newHandRejectsPriorTokenAndStaleDealRelease() {
        var clock = new Clock();
        var match = headsUp(clock);
        var first = turn(match, 0);
        play(match, 0, FOLD);
        assertThrows(IllegalStateException.class, () -> match.nextHand(1, Map.of(0, 990, 1, 1010)));
        clock.millis += match.resultRemainingMillis();
        assertTrue(match.tick());
        assertFalse(match.finishDeal(1, 0));
        play(match, 1, CALL);
        var big = turn(match, 0);
        assertNotEquals(first.id(), big.id());
        reject(match, 0, first.id(), CHECK, 0);
        play(match, 0, CHECK);
        assertEquals(40, match.hand().pot());
    }

    @Test
    public void ifOnlyAllInPlayersRemainNoTimerOrDealReleaseIsNeeded() {
        var match = carried(1992, 8);
        assertFalse(match.showingDeal());
        assertFalse(match.finishDeal(2, 0));
        assertEquals(0, match.remainingMillis());
        assertFalse(match.tick());
        assertTrue(match.bettingEnd().isPresent());
    }
}
