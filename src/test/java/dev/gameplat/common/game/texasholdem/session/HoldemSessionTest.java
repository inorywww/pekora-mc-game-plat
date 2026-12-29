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
    private final AtomicLong clock = new AtomicLong(-4_200);
    private final HoldemSession session = HoldemSession.start(UUID.randomUUID(), PLAYERS, Map.of(A, "甲"),
            ComputerRoster.EMPTY, 4096, clock::get, () -> fail("Unexpected settlement"), () -> {});

    @Test
    public void onlyBoundSeatedActorCanCommitOnce() {
        clock.set(0);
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
        clock.set(0);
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
        assertEquals(37_000, session.match().remainingMillis());
        assertFalse(session.resume(A));
        assertTrue(session.updatePresence(A, Presence.SEATED));
        assertFalse(session.resume(B));
        assertFalse(session.resume(OTHER));
        assertTrue(session.resume(A));
        assertFalse(session.resume(A));
        assertFalse(session.submit(A, initial, CALL, 0));
        assertEquals(37_000, session.match().remainingMillis());
        assertTrue(session.submit(A, session.token(), CALL, 0));
        long old = session.token();
        assertTrue(session.updatePresence(B, Presence.SEATED));
        assertFalse(session.submit(B, old, CHECK, 0));
        assertTrue(session.submit(B, session.token(), CHECK, 0));
    }

    @Test
    public void deadlineBeatsLateRaiseAndTimeoutIsNotReapplied() {
        clock.set(0);
        session.tick();
        clock.set(45_000);
        assertFalse(session.submit(A, session.token(), RAISE, 160));
        assertFalse(session.tick());
        assertEquals(21, session.match().bettingEnd().orElseThrow().soleWinner().orElseThrow());
        assertEquals(17_220, session.match().resultRemainingMillis());
    }

    @Test
    public void rejectMissingHumansUnknownComputersAndForeignNamesBeforeOpening() {
        assertThrows(IllegalArgumentException.class, () -> HoldemSession.start(UUID.randomUUID(), PLAYERS,
                Map.of(), new ComputerRoster(Map.of(21, ComputerAppearance.CAT), Map.of(42, A)), 1, () -> {}, () -> {}));
        assertThrows(IllegalArgumentException.class, () -> HoldemSession.start(UUID.randomUUID(), PLAYERS,
                Map.of(), new ComputerRoster(Map.of(72, ComputerAppearance.CAT)), 1, () -> {}, () -> {}));
        assertThrows(IllegalArgumentException.class, () -> HoldemSession.start(UUID.randomUUID(), PLAYERS,
                Map.of(), new ComputerRoster(Map.of(), Map.of(21, A)), 1, () -> {}, () -> {}));
        assertThrows(IllegalArgumentException.class, () -> HoldemSession.start(UUID.randomUUID(), PLAYERS,
                Map.of(OTHER, "丙"), ComputerRoster.EMPTY, 1, () -> {}, () -> {}));
    }

    @Test
    public void blockedDealFreezesAndEveryStreetStartsWithFullClock() {
        assertTrue(session.motion().dealing());
        clock.set(-100);
        assertFalse(session.tick());
        assertEquals(4_100, session.time().elapsed());
        session.updatePresence(A, Presence.AWAY);
        session.updatePresence(B, Presence.AWAY);
        clock.set(50_000);
        session.updatePresence(A, Presence.SEATED);
        session.updatePresence(B, Presence.SEATED);
        assertFalse(session.tick());
        clock.addAndGet(100);
        assertTrue(session.tick());
        assertEquals(45_000, session.time().remaining());
        assertTrue(session.submit(A, session.token(), CALL, 0));
        assertEquals(10, session.motion().added());
        assertEquals(42, session.motion().pusher());
        assertTrue(session.submit(B, session.token(), CHECK, 0));
        assertEquals(Map.of(42, 20, 21, 20), session.motion().collecting());
        assertEquals(40, session.match().viewFor(null).pot());
        assertFalse(session.tick());
        assertTrue(session.match().actor().isEmpty());
        clock.addAndGet(8_000);
        assertTrue(session.tick());
        assertEquals(45_000, session.match().remainingMillis());
        assertEquals(3, session.motion().fromBoard());
        assertEquals(40, session.match().viewFor(null).pot());
    }

    @Test
    public void showdownSweepsMatchedBetsOnlyAndRevealsOneStreetPerAdvance() {
        clock.set(0);
        assertTrue(session.tick());
        assertTrue(session.submit(A, session.token(), RAISE, 160));
        assertTrue(session.submit(B, session.token(), FOLD, 0));
        assertEquals(140, session.motion().refundAmount());
        assertEquals(42, session.motion().refundSeat());
        assertEquals(Map.of(42, 20, 21, 20), session.motion().collecting());
        assertEquals(2_000, session.motion().refundEnd());
        assertEquals(2_000, session.motion().sweepStart());
        assertEquals(session.motion().sweepEnd(),
                session.match().viewFor(A).result().orElseThrow().payoutStartMillis(0));
        clock.addAndGet(session.match().resultRemainingMillis());
        assertTrue(session.tick());
        clock.addAndGet(4_200);
        assertTrue(session.tick());
        assertTrue(session.submit(B, session.token(), RAISE, 960));
        assertTrue(session.submit(A, session.token(), ALL_IN, 1020));
        assertTrue(session.submit(B, session.token(), ALL_IN, 980));
        assertEquals(40, session.motion().refundAmount());
        assertEquals(1960, session.match().viewFor(null).pot());
        for (int size : List.of(3, 4, 5)) {
            clock.incrementAndGet();
            assertFalse(session.tick());
            clock.addAndGet(session.motion().displayMillis(session.match().boardSize()) - 1);
            assertTrue(session.tick());
            assertEquals(size, session.match().viewFor(null).board().size());
            assertEquals(0, session.motion().refundAmount());
        }
        assertTrue(session.match().viewFor(A).result().isEmpty());
        clock.addAndGet(3_199);
        assertFalse(session.tick());
        clock.incrementAndGet();
        assertTrue(session.tick());
        // 洗牌不固定，短码可能出局、平分或赢回筹码。
        var result = session.match().viewFor(A).result().orElseThrow();
        assertTrue(result.revealed());
        assertEquals(0, result.refundMillis());
        var pool = result.pools().get(0);
        int comparison = pool.pot().awards().size() > 1 ? 3_000 : pool.sameCategory() ? 3_500 : 2_000;
        long expected = 2_000 + comparison + 1_500 + 140 +
                (result.readingMillis() == 0 ? 0 : 940 + result.readingMillis());
        assertEquals(expected, session.match().resultRemainingMillis());
        assertEquals(session.match().finalScore().isPresent(), result.readingMillis() == 0);
    }
}
