package dev.gameplat.common.game.texasholdem.session;

import dev.gameplat.engine.Presence;
import dev.gameplat.engine.control.ComputerAppearance;
import dev.gameplat.engine.control.ComputerRoster;
import dev.gameplat.engine.games.texasholdem.ai.HoldemStrategy.Intent;
import dev.gameplat.engine.room.GameRoom.Member;
import org.junit.Test;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicLong;

import static dev.gameplat.engine.games.texasholdem.betting.BetDecision.Action.*;
import static org.junit.Assert.*;

public class HoldemCompanionTest {
    private static final UUID A = UUID.randomUUID(), B = UUID.randomUUID(), C = UUID.randomUUID();
    private static final List<Member> PLAYERS = List.of(new Member(A, 0, 4),
            new Member(B, 2, 8), new Member(C, 7, 1));
    private static final ComputerRoster MAIDS = new ComputerRoster(Map.of(), Map.of(8, B, 1, C));
    private final AtomicLong clock = new AtomicLong(-4_450);

    private HoldemSession open(ComputerRoster roster) {
        var session = HoldemSession.start(UUID.randomUUID(), PLAYERS, Map.of(B, "乙", C, "丙"),
                roster, 0, clock::get, () -> fail(), () -> {});
        clock.set(0);
        assertTrue(session.serverTick());
        assertEquals(4, session.match().actor().orElseThrow());
        return session;
    }

    @Test
    public void twoMaidsSeeOnlyOwnCardsAndEachWaitsThreeSeconds() {
        var s = open(MAIDS);
        var port = new HoldemControlPort(s);
        var view = s.match().viewFor(A);
        assertTrue(view.showdown().isEmpty());
        for (var m : PLAYERS.subList(1, 3)) {
            var seat = m.seatId();
            var control = s.controls().current(seat).orElseThrow();
            assertEquals(m.playerId(), control.entityId().orElseThrow());
            assertTrue(s.controls().assign(seat, control, input -> {
                assertEquals(s.match().viewFor(m.playerId()).ownCards(), input.ownCards());
                assertTrue(input.ownCards().stream().noneMatch(view.ownCards()::contains));
                assertEquals(s.match().decisionFor(seat).orElseThrow().actions(), input.actions());
                return new Intent(seat == 8 ? CALL : CHECK, 0);
            }));
        }
        assertTrue(s.submit(A, s.token(), CALL, 0));
        assertFalse(s.submit(B, s.token(), CALL, 0));
        assertFalse(s.submit(A, s.token(), CALL, 0));
        assertTrue(port.input(8, C).isEmpty());
        assertTrue(port.input(8, A).isEmpty());
        for (int actor : List.of(8, 1)) {
            clock.addAndGet(2_999);
            assertFalse(s.serverTick());
            assertEquals(actor, s.match().actor().orElseThrow());
            clock.incrementAndGet();
            assertTrue(s.serverTick());
        }
        assertTrue(s.match().showingDeal());
        assertEquals(60, s.match().viewFor(null).pot());
    }

    @Test
    public void computerKeepsSeatAppearanceAndWinningsBetweenHands() {
        var roster = new ComputerRoster(Map.of(1, ComputerAppearance.CAT));
        var s = open(roster);
        var control = s.controls().current(1);
        assertTrue(s.submit(A, s.token(), FOLD, 0));
        assertTrue(s.submit(B, s.token(), FOLD, 0));
        var result = s.match().viewFor(A).result().orElseThrow();
        assertEquals(10, result.changes().get(1).net());
        clock.addAndGet(result.displayMillis());
        assertTrue(s.serverTick());
        assertEquals(2, s.match().snapshot().hand());
        assertEquals(1010, s.match().snapshot().round().stakes().get(1).opening());
        assertEquals(10, s.match().snapshot().round().stakes().get(1).paid());
        assertEquals(7, s.chairOfSeat(1).orElseThrow());
        assertEquals(control, s.controls().current(1));
        assertEquals(roster, s.computers());
        assertEquals(ComputerAppearance.CAT.publicName(), s.names().get(C));
    }

    @Test
    public void ownerDisconnectDoesNotDismissMaidAndConfirmedExitKeepsExistingDecisionClock() {
        var s = open(new ComputerRoster(Map.of(), Map.of(8, B)));
        assertTrue(s.submit(A, s.token(), CALL, 0));
        assertTrue(s.updatePresence(A, Presence.OFFLINE));
        assertFalse(s.paused());
        assertEquals(B, s.computers().maids().get(8));
        assertFalse(s.updatePresence(B, Presence.OFFLINE));
        assertTrue(s.updateComputerPresence(8, false));
        clock.set(2_990);
        assertFalse(s.serverTick());
        var original = s.match().snapshot();
        assertTrue(s.replaceMaid(8, ComputerAppearance.WOLF));
        assertEquals(original, s.match().snapshot());
        assertFalse(s.controls().allowsPlayer(8, B));
        assertEquals(B, s.controls().current(8).orElseThrow().participant());
        assertTrue(s.controls().current(8).orElseThrow().entityId().isEmpty());
        assertTrue(s.computers().maids().isEmpty());
        assertFalse(s.replaceMissingMaid(8));
        assertFalse(s.computers().ranked());
        assertEquals(ComputerAppearance.WOLF.publicName(), s.names().get(B));
        assertFalse(s.updatePresence(B, Presence.SEATED));
        clock.set(2_999);
        assertFalse(s.serverTick());
        clock.incrementAndGet();
        assertTrue(s.serverTick());
        assertEquals(1, s.match().actor().orElseThrow());
    }

    @Test
    public void confirmedExitKeepsAllInAndFoldedSeatsAndPotEligibility() {
        var s = open(MAIDS);
        assertTrue(s.submit(A, s.token(), ALL_IN, 1_000));
        assertTrue(s.controls().assign(8, s.controls().current(8).orElseThrow(), i -> new Intent(FOLD, 0)));
        assertTrue(s.controls().assign(1, s.controls().current(1).orElseThrow(), i -> new Intent(ALL_IN, 1_000)));
        clock.addAndGet(3_000);
        assertTrue(s.serverTick());
        clock.addAndGet(3_000);
        assertTrue(s.serverTick());
        var original = s.match().snapshot();
        var before = s.match().viewFor(A);
        assertTrue(s.replaceMaid(8, ComputerAppearance.WOLF));
        assertFalse(s.replaceMaid(1, ComputerAppearance.WOLF));
        assertTrue(s.replaceMaid(1, ComputerAppearance.CAT));
        assertEquals(original, s.match().snapshot());
        assertEquals(before, s.match().viewFor(A));
        assertEquals(Set.of(4, 1), before.showdown().keySet());
        assertEquals(2_010, s.match().bettingEnd().orElseThrow().matchedPot());
    }

    @Test
    public void lastHumanLeavingFreezesMaidAndComputerAndMissingChairDoesNotCauseReplacement() {
        var s = open(new ComputerRoster(Map.of(1, ComputerAppearance.CAT), Map.of(8, B)));
        assertTrue(s.submit(A, s.token(), CALL, 0));
        clock.set(1_000);
        s.updatePresence(A, Presence.AWAY);
        assertTrue(s.paused());
        s.disconnects().updateChairs(0x81);
        s.updateComputerPresence(8, false);
        clock.set(99_000);
        assertFalse(s.serverTick());
        assertEquals(44_000, s.match().remainingMillis());
        s.updatePresence(A, Presence.SEATED);
        assertFalse(s.needsMaidReplacement());
        assertFalse(s.resumeWithMaidReplacement(A));
        assertTrue(s.resume(A));
        clock.addAndGet(2_000);
        assertFalse(s.serverTick());
        assertEquals(B, s.computers().maids().get(8));
        clock.addAndGet(42_000);
        assertTrue(s.serverTick());
        assertTrue(s.match().snapshot().round().stakes().get(8).folded());
    }

    @Test
    public void absentMaidWithChairRequiresConfirmationBySeatedHuman() {
        var s = open(MAIDS);
        s.updatePresence(A, Presence.AWAY);
        assertTrue(s.updateComputerPresence(8, false));
        assertFalse(s.resumeWithMaidReplacement(A));
        s.updatePresence(A, Presence.SEATED);
        assertTrue(s.needsMaidReplacement());
        assertFalse(s.resume(A));
        assertFalse(s.resumeWithMaidReplacement(C));
        assertEquals(MAIDS, s.computers());
        assertTrue(s.resumeWithMaidReplacement(A));
        assertFalse(s.paused());
        assertEquals(Map.of(1, C), s.computers().maids());
        assertTrue(s.computers().bySeat().containsKey(8));
    }

    @Test
    public void invalidComputerIntentUsesTheSameLegalActionChecksAsAHuman() {
        var s = open(new ComputerRoster(Map.of(8, ComputerAppearance.ZOMBIE)));
        assertTrue(s.submit(A, s.token(), CALL, 0));
        assertTrue(s.controls().assign(8, s.controls().current(8).orElseThrow(), i -> new Intent(RAISE, 39)));
        clock.set(3_000);
        assertFalse(s.serverTick());
        assertEquals(8, s.match().actor().orElseThrow());
        assertEquals(50, s.match().viewFor(null).pot());
    }
}
