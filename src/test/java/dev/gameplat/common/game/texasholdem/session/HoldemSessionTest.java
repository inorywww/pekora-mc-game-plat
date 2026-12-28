package dev.gameplat.common.game.texasholdem.session;

import dev.gameplat.engine.Presence;
import dev.gameplat.engine.control.ComputerAppearance;
import dev.gameplat.engine.control.ComputerRoster;
import dev.gameplat.engine.room.GameRoom.Member;
import org.junit.Test;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicLong;

import static dev.gameplat.engine.games.texasholdem.betting.BetDecision.Action.*;
import static org.junit.Assert.*;

public class HoldemSessionTest {
    private static final UUID A = UUID.randomUUID(), B = UUID.randomUUID(), OTHER = UUID.randomUUID();
    private static final List<Member> PLAYERS = List.of(new Member(B, 7, 21), new Member(A, 3, 42));
    private final AtomicLong clock = new AtomicLong();
    private final HoldemSession session = HoldemSession.start(UUID.randomUUID(), PLAYERS, Map.of(A, "甲"),
            ComputerRoster.EMPTY, 4096, clock::get, () -> fail("Unexpected settlement"), () -> {});

    @Test
    public void onlyBoundSeatedActorCanCommitOnce() {
        assertTrue(session.tick());
        long token = session.token();
        assertEquals(42, session.match().actor().orElseThrow());
        assertEquals(3, session.chairOfSeat(42).orElseThrow());
        assertEquals(4, session.match().viewFor(null).handLimit());
        assertFalse(session.updatePresence(OTHER, Presence.SEATED));
        assertFalse(session.submit(OTHER, token, CALL, 0));
        assertFalse(session.submit(B, token, CALL, 0));
        assertFalse(session.submit(A, token, RAISE, Long.MAX_VALUE));
        assertFalse(session.submit(A, token, RAISE, 39));
        assertTrue(session.submit(A, token, RAISE, 160));
        assertFalse(session.submit(A, token, RAISE, 160));
        assertFalse(session.submit(B, token, CALL, 0));
        assertEquals(180, session.match().viewFor(null).pot());
        long live = session.token();
        session.controls().close();
        assertFalse(session.submit(B, live, CALL, 0));
        assertFalse(session.tick());
    }

    @Test
    public void originalSeatsSurviveOfflinePauseAndEarlyResumeWithoutReset() {
        session.tick();
        long initial = session.token();
        long revision = session.revision();
        clock.set(6_000);
        assertTrue(session.updatePresence(A, Presence.OFFLINE));
        assertFalse(session.paused());
        assertNotEquals(revision, session.revision());
        assertFalse(session.submit(A, session.token(), CALL, 0));
        clock.set(8_000);
        assertTrue(session.updatePresence(B, Presence.AWAY));
        assertTrue(session.paused());
        clock.set(80_000);
        session.markOnline(A);
        assertTrue(session.paused());
        assertEquals(12_000, session.match().remainingMillis());
        assertFalse(session.resume(A));
        assertTrue(session.updatePresence(A, Presence.SEATED));
        assertFalse(session.resume(B));
        assertFalse(session.resume(OTHER));
        assertTrue(session.resume(A));
        assertFalse(session.resume(A));
        assertFalse(session.submit(A, initial, CALL, 0));
        assertEquals(12_000, session.match().remainingMillis());
        assertTrue(session.submit(A, session.token(), CALL, 0));
        long old = session.token();
        assertTrue(session.updatePresence(B, Presence.SEATED));
        assertFalse(session.submit(B, old, CHECK, 0));
        assertTrue(session.submit(B, session.token(), CHECK, 0));
    }

    @Test
    public void deadlineBeatsLateRaiseAndTimeoutIsNotReapplied() {
        session.tick();
        clock.set(20_000);
        assertFalse(session.submit(A, session.token(), RAISE, 160));
        assertFalse(session.tick());
        assertEquals(21, session.match().bettingEnd().orElseThrow().soleWinner().orElseThrow());
        assertEquals(3_000, session.match().resultRemainingMillis());
    }

    @Test
    public void rejectComputersAndForeignNamesBeforeOpening() {
        assertThrows(IllegalArgumentException.class, () -> HoldemSession.start(UUID.randomUUID(), PLAYERS,
                Map.of(), new ComputerRoster(Map.of(21, ComputerAppearance.values()[0])), 1, () -> {}, () -> {}));
        assertThrows(IllegalArgumentException.class, () -> HoldemSession.start(UUID.randomUUID(), PLAYERS,
                Map.of(OTHER, "丙"), ComputerRoster.EMPTY, 1, () -> {}, () -> {}));
    }
}
