package dev.gameplat.common.game.texasholdem.session;

import dev.gameplat.engine.Presence;
import dev.gameplat.engine.control.ComputerRoster;
import dev.gameplat.engine.games.texasholdem.HoldemCard;
import dev.gameplat.engine.games.texasholdem.HoldemSnapshot;
import dev.gameplat.engine.games.texasholdem.HoldemSnapshot.Stake;
import dev.gameplat.engine.room.GameRoom.Member;
import org.junit.Test;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicLong;

import static dev.gameplat.engine.games.texasholdem.betting.BetDecision.Action.*;
import static org.junit.Assert.*;

public class HoldemDisconnectTest {
    private static final UUID A = UUID.randomUUID(), B = UUID.randomUUID();
    private static final List<Member> PLAYERS = List.of(new Member(A, 0, 0), new Member(B, 7, 1));
    private final AtomicLong clock = new AtomicLong(-4_200);
    private final HoldemSession session = HoldemSession.start(UUID.randomUUID(), PLAYERS, Map.of(),
            ComputerRoster.EMPTY, 4096, clock::get, () -> fail(), () -> {});

    private void deal() {
        clock.set(0);
        assertTrue(session.serverTick());
        assertEquals(0, session.match().actor().orElseThrow());
    }

    @Test
    public void twelveSecondsRemainingFoldsImmediatelyAfterFiveOfflineAndPostsNextBlind() {
        deal();
        clock.set(33_000);
        session.updatePresence(A, Presence.OFFLINE);
        assertEquals(12_000, session.match().remainingMillis());
        clock.set(37_999);
        assertFalse(session.serverTick());
        assertFalse(session.isManaged(0));
        clock.incrementAndGet();
        assertTrue(session.serverTick());
        assertTrue(session.isManaged(0));
        assertTrue(session.computers().ranked());
        assertFalse(session.controls().allowsPlayer(0, A));
        assertEquals(Map.of(0, 10, 1, 20), session.match().bettingEnd().orElseThrow().invested());
        assertEquals(1, session.match().bettingEnd().orElseThrow().soleWinner().orElseThrow());

        clock.addAndGet(session.match().resultRemainingMillis());
        assertTrue(session.serverTick());
        var next = session.match().snapshot();
        assertEquals(2, next.hand());
        assertEquals(new Stake(990, 20, 20, false, false), next.round().stakes().get(0));
        assertTrue(session.isManaged(0));
    }

    @Test
    public void threeSecondsRemainingExpiresOnceBeforeTakeover() {
        deal();
        clock.set(42_000);
        session.updatePresence(A, Presence.OFFLINE);
        assertEquals(3_000, session.match().remainingMillis());
        clock.set(45_000);
        assertTrue(session.serverTick());
        assertFalse(session.isManaged(0));
        var result = session.match().bettingEnd().orElseThrow();
        clock.set(47_000);
        assertTrue(session.serverTick());
        assertTrue(session.isManaged(0));
        assertEquals(14_420, session.match().resultRemainingMillis());
        assertEquals(result, session.match().bettingEnd().orElseThrow());
        assertFalse(session.serverTick());
    }

    @Test
    public void freeChecksHaveIndependentTwoSecondTargetsEvenAcrossTheFlop() {
        deal();
        session.updatePresence(B, Presence.OFFLINE);
        clock.set(5_000);
        assertTrue(session.serverTick());
        assertTrue(session.isManaged(1));
        assertTrue(session.submit(A, session.token(), CALL, 0));
        clock.set(7_999);
        assertFalse(session.serverTick());
        assertEquals(1, session.match().actor().orElseThrow());
        clock.incrementAndGet();
        assertTrue(session.serverTick());
        assertTrue(session.match().showingDeal());
        assertEquals(40, session.match().viewFor(null).pot());
        clock.addAndGet(3_000);
        assertTrue(session.serverTick());
        assertEquals(1, session.match().actor().orElseThrow());
        clock.addAndGet(2_999);
        assertFalse(session.serverTick());
        clock.incrementAndGet();
        assertTrue(session.serverTick());
        assertEquals(0, session.match().actor().orElseThrow());
        assertEquals(40, session.match().viewFor(null).pot());
    }

    @Test
    public void reconnectedPlayerOnlyTakesBackControlUponActualSeating() {
        deal();
        session.updatePresence(B, Presence.OFFLINE);
        clock.set(5_000);
        session.serverTick();
        session.markOnline(B);
        assertTrue(session.isManaged(1));
        assertTrue(session.submit(A, session.token(), CALL, 0));
        long old = session.token();
        assertFalse(session.submit(B, old, CHECK, 0));
        clock.addAndGet(2_999);
        assertTrue(session.updatePresence(B, Presence.SEATED));
        assertFalse(session.isManaged(1));
        clock.incrementAndGet();
        assertFalse(session.serverTick());
        assertEquals(1, session.match().actor().orElseThrow());
        assertFalse(session.submit(B, old, CHECK, 0));
        assertTrue(session.submit(B, session.token(), RAISE, 60));
    }

    @Test
    public void onlineAwayAndInterruptedDisconnectNeverTriggerTakeover() {
        deal();
        session.updatePresence(A, Presence.AWAY);
        clock.set(6_000);
        assertFalse(session.serverTick());
        session.updatePresence(A, Presence.OFFLINE);
        clock.addAndGet(4_999);
        session.markOnline(A);
        assertFalse(session.isManaged(0));
        session.updatePresence(A, Presence.OFFLINE);
        clock.incrementAndGet();
        assertFalse(session.serverTick());
        assertFalse(session.isManaged(0));
        session.markOnline(A);
        clock.set(45_000);
        assertTrue(session.serverTick());
        assertFalse(session.isManaged(0));
    }

    @Test
    public void lastHumanAwayFreezesDisconnectProgressAndNextHand() {
        deal();
        session.updatePresence(A, Presence.OFFLINE);
        clock.set(4_000);
        session.updatePresence(B, Presence.AWAY);
        assertTrue(session.paused());
        clock.addAndGet(80_000);
        assertFalse(session.serverTick());
        assertEquals(41_000, session.match().remainingMillis());
        session.updatePresence(B, Presence.SEATED);
        assertTrue(session.resume(B));
        clock.addAndGet(999);
        assertFalse(session.serverTick());
        clock.incrementAndGet();
        assertTrue(session.serverTick());
        assertTrue(session.isManaged(0));
        session.updatePresence(B, Presence.AWAY);
        clock.addAndGet(80_000);
        assertFalse(session.serverTick());
        assertEquals(1, session.match().snapshot().hand());
        assertEquals(16_420, session.match().resultRemainingMillis());
    }

    @Test
    public void oneChipCallIsStillAFold() {
        // 第二手小盲仅剩 21，短码全下后大盲只差 1 枚。
        var stakes = Map.of(0, new Stake(21, 10, 10, false, false), 1, new Stake(1979, 20, 20, false, false));
        var round = new HoldemSnapshot.Round(0, 1, 0, 20, stakes);
        var state = new HoldemSnapshot(2, 1, HoldemCard.deck(), round, 0, HoldemSnapshot.Phase.DECISION, 20_000);
        var shortStack = HoldemSession.restore(UUID.randomUUID(), UUID.randomUUID(), PLAYERS, Map.of(),
                state, false, clock::get, () -> fail(), () -> {});
        shortStack.updatePresence(A, Presence.SEATED);
        assertTrue(shortStack.resume(A));
        clock.addAndGet(5_000);
        assertTrue(shortStack.serverTick());
        assertTrue(shortStack.isManaged(1));
        assertTrue(shortStack.submit(A, shortStack.token(), ALL_IN, 21));
        assertEquals(1, shortStack.match().decisionFor(1).orElseThrow().amounts().callCost());
        clock.addAndGet(3_000);
        assertTrue(shortStack.serverTick());
        var end = shortStack.match().bettingEnd().orElseThrow();
        assertEquals(0, end.soleWinner().orElseThrow());
        assertEquals(20, end.invested().get(1).intValue());
    }

    @Test
    public void acceptedAllInSurvivesDisconnectAndKeepsShowdownEligibility() {
        deal();
        assertTrue(session.submit(A, session.token(), ALL_IN, 1_000));
        session.updatePresence(A, Presence.OFFLINE);
        clock.set(5_000);
        assertTrue(session.serverTick());
        assertTrue(session.isManaged(0));
        assertTrue(session.submit(B, session.token(), ALL_IN, 1_000));
        var end = session.match().bettingEnd().orElseThrow();
        assertEquals(Set.of(0, 1), end.contenders());
        assertEquals(2_000, end.matchedPot());
        assertEquals(Set.of(0, 1), session.match().viewFor(B).showdown().keySet());
    }
}
