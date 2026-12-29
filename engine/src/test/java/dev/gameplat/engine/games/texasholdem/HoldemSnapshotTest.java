package dev.gameplat.engine.games.texasholdem;

import org.junit.Test;

import java.util.List;
import java.util.Set;

import static dev.gameplat.engine.games.texasholdem.BettingScenario.*;
import static dev.gameplat.engine.games.texasholdem.HoldemScenario.*;
import static dev.gameplat.engine.games.texasholdem.betting.BetDecision.Action.*;
import static org.junit.Assert.*;

public class HoldemSnapshotTest {
    @Test
    public void recoverShortRaiseRightsAndRemainingClock() {
        var clock = new Clock();
        var match = carried(FOUR_PLAYER_DECK, clock, 85, 1915, 1000, 1000);
        play(match, 3, RAISE, 60);
        play(match, 0, ALL_IN, 85);
        play(match, 1, CALL);
        play(match, 2, CALL);
        clock.millis = 4_900;
        var loaded = restore(match, clock);
        assertTrue(loaded.paused());
        assertTrue(loaded.actor().isEmpty());
        clock.millis += 75_000;
        assertFalse(loaded.tick());
        loaded.resume();
        assertEquals(40_100, loaded.remainingMillis());
        assertEquals(Set.of(CALL, FOLD), turn(loaded, 3).actions());
        assertEquals(25, turn(loaded, 3).amounts().callCost());
    }

    @Test
    public void refundRunoutAndEachPoolSurviveWithoutRedistributing() {
        var clock = new Clock();
        var match = carried(FOUR_PLAYER_DECK, clock, 500, 500, 1000, 2000);
        play(match, 3, ALL_IN, 2000);
        play(match, 0, ALL_IN, 500);
        play(match, 1, ALL_IN, 500);
        play(match, 2, ALL_IN, 1000);
        assertEquals(1000, match.bettingEnd().orElseThrow().refund(3));
        for (int size : List.of(0, 3, 4, 5)) {
            assertEquals(size, match.viewFor(null).board().size());
            match = restore(match, clock);
            match.resume();
            if (size == 5) break;
            clock.millis++;
            assertTrue(match.tick());
        }
        var result = match.viewFor(member(0, 0).playerId()).result().orElseThrow();
        assertEquals(2, result.pools().size());
        assertEquals(1000, result.changes().get(3).refund());
        clock.millis += 2000;
        var restored = restore(match, clock);
        assertEquals(15_140, restored.resultRemainingMillis());
        assertEquals(result, restored.viewFor(member(0, 0).playerId()).result().orElseThrow());
    }

    @Test
    public void shortBlindWithoutActionAndBoardStreetsResumeWithSameDeck() {
        var clock = new Clock();
        var match = restore(carried(FOUR_PLAYER_DECK, clock, 1992, 8), clock);
        assertEquals(16, match.viewFor(null).pot());
        assertTrue(match.bettingEnd().isPresent());
        match = headsUp(clock);
        play(match, 0, CALL);
        play(match, 1, CHECK);
        for (int size : List.of(3, 4, 5)) {
            match = restore(match, clock);
            assertTrue(match.showingDeal());
            assertEquals(size, match.viewFor(null).board().size());
            match.resume();
            play(match, 1, CHECK);
            play(match, 0, CHECK);
        }
        assertEquals(0, restore(match, clock).viewFor(null).pot());
    }

    private static HoldemMatch restore(HoldemMatch match, Clock clock) {
        var lineup = match.viewFor(null).seats().stream().map(s -> member(s.seatId(), s.chairIndex())).toList();
        var saved = match.snapshot();
        var loaded = new HoldemMatch(lineup, saved, clock);
        assertEquals(saved, loaded.snapshot());
        assertEquals(match.bettingEnd(), loaded.bettingEnd());
        assertEquals(match.finalScore(), loaded.finalScore());
        for (var m : lineup) assertEquals(match.viewFor(m.playerId()), loaded.viewFor(m.playerId()));
        return loaded;
    }
}
