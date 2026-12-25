package dev.gameplat.engine.games.colorcards;

import java.util.List;
import org.junit.Test;

import static dev.gameplat.engine.games.colorcards.ColorCardsRound.Result.*;
import static dev.gameplat.engine.games.colorcards.Presence.*;
import static dev.gameplat.engine.games.colorcards.RoundFixture.*;
import static org.junit.Assert.*;

public class PresenceTest {
    private long now;
    private final ColorCardsRound round = timed(() -> now, List.of(A, B), List.of("red/1/1"),
            "red/9/1", List.of());

    @Test
    public void timelyReturnRestoresOriginalDeadlineButNotOldRequests() {
        var old = round.current().orElseThrow();
        now = 12000;
        round.updatePresence(A.seatId(), OFFLINE);
        assertEquals(5000, round.remainingMillis());
        now += 2000;
        round.updatePresence(A.seatId(), AWAY);
        assertEquals(3000, round.remainingMillis());
        assertEquals(REJECTED, play(round, A, "red/1/1"));
        now += 1000;
        round.updatePresence(A.seatId(), SEATED);
        assertEquals(15000, round.remainingMillis());
        assertEquals(REJECTED, round.play(A.playerId(), old, List.of("red/1/1")));
        assertEquals(PLAYED, play(round, A, "red/1/1"));
    }

    @Test
    public void onlineAwayKeepsTimerAndShorterDeadlineIsNeverExtended() {
        now = 10000;
        round.updatePresence(A.seatId(), AWAY);
        assertEquals(20000, round.remainingMillis());
        now = 29000;
        round.updatePresence(A.seatId(), OFFLINE);
        assertEquals(1000, round.remainingMillis());
        now = 30000;
        round.updatePresence(A.seatId(), SEATED);
        assertTrue(round.tick());
        now += round.remainingMillis();
        assertTrue(round.tick());
        assertEquals(B.seatId(), round.turn().seat());
    }

    @Test
    public void offlineNewDecisionAndLateReturn() {
        round.updatePresence(B.seatId(), OFFLINE);
        play(round, A, "red/1/1");
        assertEquals(5000, round.remainingMillis());
        now = 4999;
        assertFalse(round.updatePresence(B.seatId(), OFFLINE));
        assertFalse(round.tick());
        now++;
        round.updatePresence(B.seatId(), SEATED);
        assertEquals(REJECTED, round.draw(B.playerId(), round.current().orElseThrow()));
        assertTrue(round.tick());
        assertFalse(round.tick());
        assertEquals(8, round.hand(B.seatId()).size());
    }

    @Test
    public void lastDepartureFreezesBeforeCappingAndFullReturnResumes() {
        now = 12000;
        round.updatePresence(B.seatId(), AWAY);
        round.updatePresence(A.seatId(), OFFLINE);
        now += 900000;
        assertTrue(round.paused());
        assertFalse(round.tick());
        assertEquals(18000, round.remainingMillis());
        round.updatePresence(A.seatId(), SEATED);
        assertTrue(round.paused());
        assertEquals(REJECTED, play(round, A, "red/1/1"));
        now += 30000;
        round.updatePresence(B.seatId(), SEATED);
        assertFalse(round.paused());
        assertEquals(18000, round.remainingMillis());
        now += 18000;
        assertTrue(round.tick());
    }

    @Test
    public void onlySeatedPlayerCanResumeAndOfflineCapStaysFrozen() {
        round.updatePresence(A.seatId(), OFFLINE);
        now = 3000;
        round.updatePresence(B.seatId(), OFFLINE);
        now += 60000;
        assertFalse(round.resumeBy(A.seatId()));
        round.updatePresence(B.seatId(), SEATED);
        assertTrue(round.resumeBy(B.seatId()));
        assertEquals(2000, round.remainingMillis());
        now += 1000;
        round.updatePresence(A.seatId(), SEATED);
        assertEquals(26000, round.remainingMillis());
    }
}
