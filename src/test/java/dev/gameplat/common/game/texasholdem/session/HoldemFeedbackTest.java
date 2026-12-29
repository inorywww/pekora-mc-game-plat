package dev.gameplat.common.game.texasholdem.session;

import dev.gameplat.common.game.texasholdem.network.HoldemAction;
import dev.gameplat.common.game.texasholdem.network.HoldemAction.Kind;
import dev.gameplat.engine.Presence;
import dev.gameplat.engine.control.ComputerAppearance;
import dev.gameplat.engine.control.ComputerRoster;
import dev.gameplat.engine.games.texasholdem.HoldemCard;
import dev.gameplat.engine.games.texasholdem.HoldemSnapshot;
import dev.gameplat.engine.games.texasholdem.HoldemSnapshot.Stake;
import dev.gameplat.engine.games.texasholdem.ai.HoldemStrategy.Intent;
import dev.gameplat.engine.room.GameRoom.Member;
import org.junit.Test;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicLong;

import static dev.gameplat.common.game.texasholdem.network.HoldemAction.Source.*;
import static dev.gameplat.engine.games.texasholdem.betting.BetDecision.Action.*;
import static org.junit.Assert.*;

/** 通过服务端真实决定及其投影核对动作，不从余额变化推测操作。 */
public class HoldemFeedbackTest {
    private static final UUID A = UUID.randomUUID(), B = UUID.randomUUID(), C = UUID.randomUUID();
    private static final List<Member> PLAYERS = List.of(new Member(A, 0, 4),
            new Member(B, 2, 8), new Member(C, 7, 1));
    private final AtomicLong clock = new AtomicLong();

    private HoldemSession three() {
        // 庄 A，小盲 B，大盲 C。物理椅号与逻辑席号故意不同。
        var s = HoldemSession.start(UUID.randomUUID(), PLAYERS, Map.of(), ComputerRoster.EMPTY, 0,
                clock::get, () -> fail(), () -> {});
        assertEquals(List.of(new HoldemAction(1, 240, 8, Kind.SMALL_BLIND, 10, 10, SYSTEM),
                new HoldemAction(2, 480, 1, Kind.BIG_BLIND, 20, 20, SYSTEM)), s.motion().actions());
        clock.set(4_450);
        assertTrue(s.tick());
        assertEquals(45_000, s.time().remaining());
        return s;
    }

    private static HoldemAction last(HoldemSession s) {
        var rows = s.motion().actions();
        return rows.get(rows.size() - 1);
    }

    private static void recent(HoldemSession s, Kind... expected) {
        assertEquals(List.of(expected), s.motion().actions().stream().map(HoldemAction::kind).toList());
    }

    private void flip(HoldemSession s, Kind kind) {
        var motion = s.motion();
        int size = s.match().boardSize();
        int at = motion.flipStart(size - 1) + motion.flipDuration() / 2;
        var rows = motion.actions();
        long id = last(s).id() + 1;
        clock.addAndGet(at - 1);
        assertFalse(s.tick());
        assertEquals(rows, s.motion().actions());
        clock.incrementAndGet();
        assertFalse(s.tick());
        assertEquals(new HoldemAction(id, at, -1, kind, 0, 0, SYSTEM), last(s));
        assertEquals(4, s.motion().actions().size());
        assertEquals(rows.subList(1, 4), s.motion().actions().subList(0, 3));
        clock.addAndGet(motion.displayMillis(size) - at);
        assertTrue(s.tick());
        assertEquals(id, last(s).id());
        assertEquals(45_000, s.time().remaining());
    }

    @Test
    public void onlyConfirmedActionsCountAndThreeFlopCardsOccupyOneOfFourRows() {
        var s = three();
        var blinds = s.motion().actions();
        long token = s.token();
        assertFalse(s.submit(A, token, RAISE, 39));
        assertEquals(blinds, s.motion().actions());
        assertTrue(s.submit(A, token, RAISE, 60));
        assertFalse(s.submit(A, token, RAISE, 60));
        assertFalse(s.submit(B, token, CALL, 0));
        assertEquals(new HoldemAction(3, 0, 4, Kind.RAISE, 60, 60, PLAYER), last(s));
        clock.addAndGet(700);
        assertTrue(s.submit(B, s.token(), CALL, 0));
        assertEquals(new HoldemAction(4, 0, 8, Kind.CALL, 50, 50, PLAYER), last(s));
        assertEquals(50, s.motion().added());
        assertEquals(60, s.match().snapshot().round().stakes().get(8).paid());
        assertEquals(-700, s.motion().actions().get(2).at());
        var folded = s.match().viewFor(C).ownCards();
        clock.addAndGet(600);
        assertTrue(s.submit(C, s.token(), FOLD, 0));
        assertEquals(new HoldemAction(5, 0, 1, Kind.FOLD, 0, 0, PLAYER), last(s));
        assertEquals(140, s.match().viewFor(null).pot());
        recent(s, Kind.BIG_BLIND, Kind.RAISE, Kind.CALL, Kind.FOLD);
        assertEquals(3, s.match().boardSize());
        flip(s, Kind.FLOP);
        recent(s, Kind.RAISE, Kind.CALL, Kind.FOLD, Kind.FLOP);
        assertTrue(s.submit(B, s.token(), BET, 100));
        assertEquals(new HoldemAction(7, 0, 8, Kind.BET, 100, 100, PLAYER), last(s));
        assertTrue(s.submit(A, s.token(), RAISE, 300));
        assertTrue(s.submit(B, s.token(), CALL, 0));
        assertEquals(200, last(s).amount());
        assertEquals(740, s.match().viewFor(null).pot());
        flip(s, Kind.TURN);
        for (int size : List.of(4, 5)) {
            assertEquals(size, s.match().boardSize());
            assertTrue(s.submit(B, s.token(), CHECK, 0));
            assertTrue(s.submit(A, s.token(), CHECK, 0));
            if (size == 4) flip(s, Kind.RIVER);
        }
        recent(s, Kind.CHECK, Kind.RIVER, Kind.CHECK, Kind.CHECK);
        assertEquals(folded, s.match().viewFor(C).ownCards());
        for (var viewer : List.of(A, B, C)) {
            var view = s.match().viewFor(viewer);
            assertEquals(Set.of(4, 8), view.showdown().keySet());
            assertEquals(740, view.result().orElseThrow().pools().get(0).pot().amount());
        }
        assertTrue(s.match().viewFor(null).showdown().isEmpty());
        assertTrue(s.match().viewFor(null).result().isEmpty());
        clock.addAndGet(s.match().resultRemainingMillis());
        assertTrue(s.tick());
        recent(s, Kind.SMALL_BLIND, Kind.BIG_BLIND);
        assertEquals(1, s.motion().actions().get(0).seat());
        assertEquals(4, last(s).seat());
    }

    @Test
    public void smallBlindRaiseShowsTargetAndActualChargeThenUncalledRemainderReturnsOnce() {
        var s = three();
        assertTrue(s.submit(A, s.token(), RAISE, 60));
        assertTrue(s.submit(B, s.token(), RAISE, 160));
        assertEquals(new HoldemAction(4, 0, 8, Kind.RAISE, 160, 150, PLAYER), last(s));
        assertEquals(150, s.motion().added());
        assertEquals(840, s.match().viewFor(B).seats().stream()
                .filter(seat -> seat.seatId() == 8).findFirst().orElseThrow().balance());
        assertTrue(s.submit(C, s.token(), FOLD, 0));
        assertTrue(s.submit(A, s.token(), FOLD, 0));
        recent(s, Kind.RAISE, Kind.FOLD, Kind.FOLD, Kind.REFUND);
        assertEquals(new HoldemAction(7, 0, 8, Kind.REFUND, 100, 0, SYSTEM), last(s));
        assertFalse(s.motion().runout());
        assertEquals(0, s.match().boardSize());
        assertTrue(s.match().viewFor(A).showdown().isEmpty());
        assertEquals(100, s.match().viewFor(B).result().orElseThrow().changes().get(8).refund());
        clock.addAndGet(3_000);
        assertFalse(s.tick());
        assertEquals(7, last(s).id());
    }

    @Test
    public void oneAllInDoesNotRevealCardsWhileTwoOtherSeatsCanStillBet() {
        var round = new HoldemSnapshot.Round(0, 1, 4, 20, Map.of(
                4, new Stake(500, 0, 0, false, false), 8, new Stake(1000, 10, 10, false, false),
                1, new Stake(1500, 20, 20, false, false)));
        var state = new HoldemSnapshot(3, 8, HoldemCard.deck(), round, 0, HoldemSnapshot.Phase.DECISION, 45_000);
        var s = HoldemSession.restore(UUID.randomUUID(), UUID.randomUUID(), PLAYERS, Map.of(),
                state, false, clock::get, () -> fail(), () -> {});
        for (var player : List.of(A, B, C)) assertTrue(s.updatePresence(player, Presence.SEATED));
        assertTrue(s.submit(A, s.token(), ALL_IN, 500));
        assertTrue(s.submit(B, s.token(), CALL, 0));
        assertTrue(s.submit(C, s.token(), CALL, 0));
        assertFalse(s.motion().runout());
        assertTrue(s.match().viewFor(A).showdown().isEmpty());
        assertTrue(s.match().finalScore().isEmpty());
        clock.addAndGet(s.motion().displayMillis(3));
        assertTrue(s.tick());
        assertTrue(s.submit(B, s.token(), CHECK, 0));
        assertTrue(s.submit(C, s.token(), BET, 100));
        assertTrue(s.match().viewFor(B).showdown().isEmpty());
        assertTrue(s.submit(B, s.token(), FOLD, 0));
        assertTrue(s.motion().runout());
        assertEquals(100, s.motion().refundAmount());
        assertEquals(Set.of(4, 1), s.match().viewFor(B).showdown().keySet());
        assertEquals(1_500, s.match().viewFor(null).pot());
    }

    @Test
    public void deadlineTakeoverAndReseatingPreserveWhoActuallyActed() {
        var s = three();
        clock.addAndGet(45_000);
        assertFalse(s.submit(A, s.token(), RAISE, 60));
        assertEquals(new HoldemAction(3, 0, 4, Kind.FOLD, 0, 0, TIMEOUT), last(s));
        assertTrue(s.submit(B, s.token(), CALL, 0));
        assertEquals(PLAYER, last(s).source());
        assertTrue(s.updatePresence(C, Presence.OFFLINE));
        clock.addAndGet(5_000);
        assertTrue(s.serverTick());
        assertEquals(new HoldemAction(5, 0, 1, Kind.CHECK, 0, 0, MANAGED), last(s));
        flip(s, Kind.FLOP);
        clock.addAndGet(45_000);
        assertTrue(s.serverTick());
        assertEquals(new HoldemAction(7, 0, 8, Kind.CHECK, 0, 0, TIMEOUT), last(s));
        long stale = s.token();
        clock.addAndGet(2_999);
        assertTrue(s.updatePresence(C, Presence.SEATED));
        clock.incrementAndGet();
        assertFalse(s.serverTick());
        assertFalse(s.submit(C, stale, CHECK, 0));
        assertTrue(s.submit(C, s.token(), CHECK, 0));
        assertEquals(new HoldemAction(8, 0, 1, Kind.CHECK, 0, 0, PLAYER), last(s));
        assertEquals(40, s.match().viewFor(null).pot());
    }

    @Test
    public void sevenCompanionsEachGetThreeSecondsAndPausingDoesNotConsumeTheirTime() {
        var members = new ArrayList<Member>();
        var bots = new HashMap<Integer, ComputerAppearance>();
        for (int chair = 0; chair < 8; chair++) {
            members.add(new Member(chair == 2 ? A : UUID.randomUUID(), chair, chair));
            if (chair != 2) bots.put(chair, ComputerAppearance.values()[bots.size()]);
        }
        var s = HoldemSession.start(UUID.randomUUID(), members, Map.of(), new ComputerRoster(bots), 4096,
                clock::get, () -> fail(), () -> {});
        for (int seat : bots.keySet()) {
            assertTrue(s.controls().assign(seat, s.controls().current(seat).orElseThrow(), in -> new Intent(CALL, 0)));
        }
        clock.set(5_700);
        assertTrue(s.serverTick());
        for (int seat : List.of(3, 4, 5, 6, 7, 0, 1)) {
            assertEquals(seat, s.match().actor().orElseThrow());
            assertEquals(3_000, s.time().remaining());
            clock.addAndGet(2_999);
            assertFalse(s.serverTick());
            if (seat == 5) {
                assertTrue(s.updatePresence(A, Presence.AWAY));
                assertTrue(s.paused());
                clock.addAndGet(60_000);
                assertFalse(s.serverTick());
                assertTrue(s.updatePresence(A, Presence.SEATED));
                assertFalse(s.serverTick());
                assertEquals(1, s.time().remaining());
            }
            clock.incrementAndGet();
            assertTrue(s.serverTick());
            assertEquals(COMPUTER, last(s).source());
            assertEquals(Kind.CALL, last(s).kind());
            assertEquals(seat, last(s).seat());
            assertEquals(seat == 1 ? 10 : 20, last(s).paid());
        }
        assertEquals(21_000, clock.get() - 60_000 - 5_700);
        assertEquals(2, s.match().actor().orElseThrow());
        assertEquals(45_000, s.time().remaining());
        assertEquals(160, s.match().viewFor(null).pot());
        assertEquals(9, last(s).id());
    }
}
