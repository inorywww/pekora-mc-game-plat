package dev.gameplat.common.game.texasholdem.persistence;

import dev.gameplat.common.game.texasholdem.network.HoldemAction;
import dev.gameplat.common.game.texasholdem.network.HoldemAction.Kind;
import dev.gameplat.common.game.texasholdem.network.HoldemMotion;
import dev.gameplat.common.game.texasholdem.session.HoldemSession;
import dev.gameplat.engine.Presence;
import dev.gameplat.engine.SnapshotException;
import dev.gameplat.engine.control.ComputerRoster;
import dev.gameplat.engine.games.texasholdem.HoldemCard;
import dev.gameplat.engine.games.texasholdem.HoldemSnapshot;
import dev.gameplat.engine.games.texasholdem.HoldemSnapshot.Phase;
import dev.gameplat.engine.games.texasholdem.HoldemSnapshot.Round;
import dev.gameplat.engine.games.texasholdem.HoldemSnapshot.Stake;
import dev.gameplat.engine.room.GameRoom.Member;
import net.minecraft.nbt.Tag;
import org.junit.Test;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicLong;

import static dev.gameplat.common.game.texasholdem.network.HoldemAction.Source.*;
import static dev.gameplat.engine.games.texasholdem.betting.BetDecision.Action.*;
import static org.junit.Assert.*;

/** 恢复动作记录时，已发生的退还和翻牌不能再占一行，未结束的展示仍要走完。 */
public class HoldemProgressTest {
    private static final UUID TABLE = UUID.randomUUID(), A = UUID.randomUUID(), B = UUID.randomUUID();
    private static final List<Member> PLAYERS = List.of(new Member(A, 0, 0), new Member(B, 6, 1));
    private final AtomicLong clock = new AtomicLong();

    private HoldemSession duel() {
        var round = new Round(0, 1, 0, 20, Map.of(0, new Stake(1400, 10, 10, false, false),
                1, new Stake(600, 20, 20, false, false)));
        var state = new HoldemSnapshot(2, 1, HoldemCard.deck(), round, 0, Phase.DECISION, 45_000);
        var session = HoldemSession.restore(TABLE, UUID.randomUUID(), PLAYERS, Map.of(), state, false,
                clock::get, () -> fail(), () -> {});
        seatBoth(session);
        return session;
    }

    private void seatBoth(HoldemSession s) {
        assertTrue(s.paused());
        assertTrue(s.updatePresence(A, Presence.SEATED));
        assertTrue(s.updatePresence(B, Presence.SEATED));
        assertFalse(s.paused());
    }

    private HoldemSession reload(HoldemSession s) throws SnapshotException {
        var saved = HoldemNbt.write(s);
        var restored = HoldemNbt.read(TABLE, saved, clock::get, () -> fail(), () -> {});
        clock.addAndGet(70_000);
        assertFalse(restored.tick());
        assertEquals(saved, HoldemNbt.write(restored));
        seatBoth(restored);
        assertEquals(s.match().viewFor(A), restored.match().viewFor(A));
        assertEquals(s.match().viewFor(B), restored.match().viewFor(B));
        if (saved.contains("Presentation")) {
            assertEquals(s.motion(), restored.motion());
            assertEquals(s.time().elapsed(), restored.time().elapsed());
        }
        return restored;
    }

    private void advance(HoldemSession s, int ms, boolean changesStage) {
        clock.addAndGet(ms);
        assertEquals(changesStage, s.tick());
    }

    private static List<Kind> kinds(HoldemSession s) {
        return s.motion().actions().stream().map(HoldemAction::kind).toList();
    }

    @Test
    public void refundOnFoldResumesInPlaceWithoutASecondRecordOrExposingCards() throws SnapshotException {
        var s = duel();
        assertTrue(s.submit(A, s.token(), RAISE, 60));
        assertTrue(s.submit(B, s.token(), FOLD, 0));
        advance(s, 1_234, false);
        s = reload(s);
        assertFalse(s.motion().runout());
        assertEquals(1_234, s.time().elapsed());
        assertEquals(40, s.motion().refundAmount());
        assertEquals(1_200, s.motion().refundEnd());
        assertEquals(Map.of(0, 20, 1, 20), s.motion().collecting());
        assertTrue(s.match().viewFor(B).showdown().isEmpty());
        advance(s, 606, false);
        assertEquals(List.of(Kind.RAISE, Kind.FOLD, Kind.REFUND), kinds(s));
        s = reload(s);
        assertEquals(0, s.motion().refundAmount());
        assertTrue(s.motion().collecting().isEmpty());
        assertEquals(1_840, s.time().elapsed());
        assertEquals(0, s.match().viewFor(A).result().orElseThrow().poolAt(s.time().elapsed()));
    }

    @Test
    public void oldFoldRefundSkipsOnlyTheRemovedWaitAndResavesOnce() throws SnapshotException {
        var s = duel();
        assertTrue(s.submit(A, s.token(), RAISE, 60));
        assertTrue(s.submit(B, s.token(), FOLD, 0));
        var tag = HoldemNbt.write(s);
        assertEquals(1_200, tag.getInt("FoldRefundMs"));
        tag.remove("FoldRefundMs");
        tag.remove("RecentActions"); // 恢复时不依赖最后一行动仍在记录中。
        for (int old : List.of(0, 500, 1199, 1200, 1680, 2000, 2290, 2640, 4130, 6000)) {
            tag.putLong("RemainingMs", 17_220 - old);
            var restored = HoldemNbt.read(TABLE, tag, clock::get, () -> fail(), () -> {});
            int expected = old <= 1200 ? old : Math.max(1200, old - 800);
            assertEquals(expected, restored.time().elapsed());
            assertEquals(16_420 - expected, restored.match().resultRemainingMillis());
            if (expected < 1840) {
                assertTrue(restored.motion().foldRefund());
                assertEquals(1840, restored.motion().sweepEnd());
            } else assertTrue(restored.motion().collecting().isEmpty());
            assertEquals(s.match().viewFor(A), restored.match().viewFor(A));
            var saved = HoldemNbt.write(restored);
            assertEquals(1_200, saved.getInt("FoldRefundMs"));
            assertEquals(saved, HoldemNbt.write(HoldemNbt.read(TABLE, saved, clock::get, () -> fail(), () -> {})));
        }
        tag.putLong("RemainingMs", 17_221);
        assertThrows(SnapshotException.class, () -> HoldemNbt.read(TABLE, tag, clock::get, () -> fail(), () -> {}));
        tag.putLong("RemainingMs", 16_420);
        tag.putInt("FoldRefundMs", 99);
        assertThrows(SnapshotException.class, () -> HoldemNbt.read(TABLE, tag, clock::get, () -> fail(), () -> {}));
    }

    @Test
    public void postingLessThanSmallBlindKeepsActualBlindAndRefundEvenAfterReload() throws SnapshotException {
        // 第二手 A 只剩三枚，B 起注二十后退回十七。两人都无须再操作。
        var round = new Round(0, 1, -1, 20, Map.of(0, new Stake(3, 3, 3, false, false),
                1, new Stake(1997, 20, 20, false, false)));
        var state = new HoldemSnapshot(2, 1, HoldemCard.deck(), round, 0, Phase.SHOWDOWN, 0);
        var deal = new HoldemMotion(true, 0, -1, 0, Map.of(0, 3, 1, 3), 1, 17);
        var s = HoldemSession.restore(TABLE, UUID.randomUUID(), PLAYERS, Map.of(), ComputerRoster.EMPTY, state,
                false, clock::get, () -> fail(), () -> {}, deal, 0);
        seatBoth(s);
        assertEquals(List.of(new HoldemAction(1, 240, 0, Kind.SMALL_BLIND, 3, 3, SYSTEM),
                new HoldemAction(2, 480, 1, Kind.BIG_BLIND, 20, 20, SYSTEM)), s.motion().actions());
        assertEquals(6, s.match().viewFor(null).pot());
        advance(s, s.motion().refundStart(), false);
        s = reload(s);
        assertEquals(List.of(Kind.SMALL_BLIND, Kind.BIG_BLIND, Kind.REFUND), kinds(s));
        assertEquals(17, s.motion().actions().get(2).amount());
        advance(s, s.motion().displayMillis(0) - s.time().elapsed(), true);
        assertEquals(3, s.match().boardSize());
        assertEquals(3, kinds(s).size());
    }

    @Test
    public void commitmentsOnlyBecomeHistoryOnceAndFinalObservationSurvivesReload() throws SnapshotException {
        var s = duel();
        assertTrue(s.submit(A, s.token(), ALL_IN, 1400));
        var shove = new HoldemAction(1, 0, 0, Kind.ALL_IN, 1400, 1390, PLAYER);
        assertEquals(List.of(shove), s.motion().actions());
        assertTrue(s.match().viewFor(B).showdown().isEmpty());
        assertFalse(s.motion().runout());
        long stale = s.token();
        s = reload(s);
        assertFalse(s.submit(B, stale, ALL_IN, 600));
        assertEquals(List.of(shove.earlier(120_000)), s.motion().actions());
        assertTrue(s.submit(B, s.token(), ALL_IN, 600));
        assertEquals(new HoldemAction(2, 0, 1, Kind.ALL_IN_CALL, 580, 580, PLAYER), s.motion().actions().get(1));
        assertEquals(Set.of(0, 1), s.match().viewFor(B).showdown().keySet());
        assertTrue(s.match().viewFor(null).showdown().isEmpty());
        assertEquals(1200, s.match().viewFor(null).pot());
        assertTrue(s.motion().runout());
        int refundAt = s.motion().refundStart();
        assertEquals(refundAt + 2_000, s.motion().refundEnd());
        assertTrue(s.motion().sweepStart() >= s.motion().refundEnd());
        assertTrue(s.motion().revealStart() >= s.motion().refundEnd());
        advance(s, refundAt - 1, false);
        s = reload(s);
        assertEquals(List.of(Kind.ALL_IN, Kind.ALL_IN_CALL), kinds(s));
        advance(s, 1, false);
        assertEquals(new HoldemAction(3, refundAt, 0, Kind.REFUND, 800, 0, SYSTEM), s.motion().actions().get(2));
        s = reload(s);
        advance(s, s.motion().revealStart() + 2_000 - refundAt, true);
        assertEquals(3, s.match().boardSize());
        assertEquals(0, s.motion().refundAmount());
        advance(s, 2_500, true);
        assertEquals(4, s.match().boardSize());
        assertEquals(List.of(Kind.ALL_IN, Kind.ALL_IN_CALL, Kind.REFUND, Kind.FLOP), kinds(s));
        assertEquals(720, s.motion().flipStart(3));
        assertEquals(480, s.motion().flipDuration());
        advance(s, 1_200, true);
        assertEquals(5, s.match().boardSize());
        assertEquals(List.of(Kind.ALL_IN_CALL, Kind.REFUND, Kind.FLOP, Kind.TURN), kinds(s));
        assertEquals(720, s.motion().flipStart(4));
        advance(s, 1_200, false);
        var complete = List.of(Kind.REFUND, Kind.FLOP, Kind.TURN, Kind.RIVER);
        assertEquals(complete, kinds(s));
        assertEquals(6, s.motion().actions().get(3).id());
        s = reload(s);
        advance(s, 1_999, false);
        assertTrue(s.match().viewFor(A).result().isEmpty());
        assertTrue(s.match().finalScore().isEmpty());
        advance(s, 1, true);
        assertEquals(complete, kinds(s));
        var result = s.match().viewFor(A).result().orElseThrow();
        assertEquals(800, result.changes().get(0).refund());
        assertEquals(1200, result.pools().get(0).pot().amount());
        assertTrue(result.revealed());
        assertEquals(0, result.refundMillis());
        advance(s, 890, false);
        s = reload(s);
        assertTrue(s.motion().runout());
        assertEquals(890, s.time().elapsed());
        assertEquals(0, s.motion().refundAmount());
        assertEquals(complete, kinds(s));
    }

    @Test
    public void riverShortCallReturnsExcessBeforeItsFirstRevealAndNeverUsesRunout() throws SnapshotException {
        var s = duel();
        assertTrue(s.submit(A, s.token(), CALL, 0));
        assertTrue(s.submit(B, s.token(), CHECK, 0));
        for (int size : List.of(3, 4, 5)) {
            advance(s, s.motion().displayMillis(size), true);
            assertTrue(s.submit(B, s.token(), CHECK, 0));
            if (size < 5) assertTrue(s.submit(A, s.token(), CHECK, 0));
        }
        assertTrue(s.submit(A, s.token(), ALL_IN, 1_380));
        assertTrue(s.submit(B, s.token(), ALL_IN, 580));
        var result = s.match().viewFor(A).result().orElseThrow();
        assertFalse(result.revealed());
        assertFalse(s.motion().runout());
        assertEquals(800, s.motion().refundAmount());
        assertEquals(2_000, result.refundMillis());
        assertEquals(result.refundMillis(), s.motion().revealStart());
        assertEquals(4_500, result.timing(0).pickStart());
        advance(s, 2_200, false);
        s = reload(s);
        assertFalse(s.motion().runout());
        assertEquals(2_200, s.time().elapsed());
        assertEquals(2_640, s.motion().sweepEnd());
        assertEquals(4_500, s.match().viewFor(B).result().orElseThrow().timing(0).pickStart());
    }

    @Test
    public void allInOnTurnAddsOnlyRiverWithoutReplayingEarlierCards() throws SnapshotException {
        var s = duel();
        assertTrue(s.submit(A, s.token(), CALL, 0));
        assertTrue(s.submit(B, s.token(), CHECK, 0));
        advance(s, 3_000, true);
        assertTrue(s.submit(B, s.token(), CHECK, 0));
        assertTrue(s.submit(A, s.token(), CHECK, 0));
        advance(s, 3_000, true);
        var firstFour = s.match().viewFor(A).board();
        assertEquals(4, firstFour.size());
        assertTrue(s.submit(B, s.token(), ALL_IN, 580));
        assertTrue(s.match().viewFor(A).showdown().isEmpty());
        assertTrue(s.submit(A, s.token(), CALL, 0));
        assertTrue(s.motion().runout());
        assertEquals(4, s.motion().fromBoard());
        advance(s, s.motion().displayMillis(4), true);
        assertEquals(firstFour, s.match().viewFor(B).board().subList(0, 4));
        assertEquals(5, s.match().boardSize());
        advance(s, 1_000, false);
        s = reload(s);
        advance(s, 2_199, false);
        assertEquals(List.of(Kind.TURN, Kind.ALL_IN, Kind.CALL, Kind.RIVER), kinds(s));
        advance(s, 1, true);
        assertTrue(s.match().viewFor(B).result().isPresent());
    }

    @Test
    public void oldRunoutKeepsTurnAndRiverFlipBoundariesAndFinalObservation() throws SnapshotException {
        var s = duel();
        assertTrue(s.submit(A, s.token(), ALL_IN, 1400));
        assertTrue(s.submit(B, s.token(), ALL_IN, 600));
        advance(s, s.motion().displayMillis(0), true);
        advance(s, 2_500, true);
        assertEquals(4, s.match().boardSize());
        s = oldRunout(s, 1_759);
        assertEquals(959, s.time().elapsed());
        assertFalse(kinds(s).contains(Kind.TURN));
        advance(s, 1, false);
        assertEquals(Kind.TURN, kinds(s).get(3));
        s = oldRunout(s, 1_999);
        assertEquals(1_199, s.time().elapsed());
        assertEquals(720, s.motion().flipStart(3));
        advance(s, 1, true);
        assertEquals(5, s.match().boardSize());
        advance(s, 960, false);
        s = oldRunout(s, 3_999);
        assertEquals(3_199, s.time().elapsed());
        assertEquals(720, s.motion().flipStart(4));
        assertEquals(960, s.motion().actions().get(3).at());
        s = reload(s);
        advance(s, 1, true);
        assertEquals(List.of(Kind.REFUND, Kind.FLOP, Kind.TURN, Kind.RIVER), kinds(s));
        assertTrue(s.match().viewFor(A).result().orElseThrow().revealed());
    }

    private HoldemSession oldRunout(HoldemSession s, int elapsed) throws SnapshotException {
        var saved = HoldemNbt.write(s);
        var progress = saved.getCompound("Presentation");
        assertEquals(1_200, progress.getInt("RunoutCardMs"));
        progress.remove("RunoutCardMs");
        progress.putInt("ElapsedMs", elapsed);
        // 旧时钟在 1760 毫秒才翻到正面，此前尚无当街的系统行动。
        if (elapsed >= 1_760) saved.getList("RecentActions", Tag.TAG_COMPOUND).getCompound(3).putInt("At", 1_760);
        var restored = HoldemNbt.read(TABLE, saved, clock::get, () -> fail(), () -> {});
        seatBoth(restored);
        return restored;
    }

    @Test
    public void corruptedOrExcessRowsCannotBecomeAnUnboundedRecord() {
        var s = duel();
        assertTrue(s.submit(A, s.token(), CALL, 0));
        var saved = HoldemNbt.write(s);
        var rows = saved.getList("RecentActions", Tag.TAG_COMPOUND);
        var first = rows.getCompound(0);
        first.putLong("Id", Long.MAX_VALUE);
        assertThrows(SnapshotException.class, () -> HoldemNbt.read(TABLE, saved, clock::get, () -> fail(), () -> {}));
        first.putLong("Id", 1);
        first.putInt("Seat", 9);
        assertThrows(SnapshotException.class, () -> HoldemNbt.read(TABLE, saved, clock::get, () -> fail(), () -> {}));
        first.putInt("Seat", 0);
        rows.add(first.copy());
        assertThrows(SnapshotException.class, () -> HoldemNbt.read(TABLE, saved, clock::get, () -> fail(), () -> {}));
        for (int id = 2; id <= 5; id++) {
            if (id > 2) rows.add(first.copy());
            rows.getCompound(id - 1).putLong("Id", id);
        }
        assertThrows(SnapshotException.class, () -> HoldemNbt.read(TABLE, saved, clock::get, () -> fail(), () -> {}));
    }
}
