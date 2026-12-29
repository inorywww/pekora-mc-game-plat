package dev.gameplat.common.game.texasholdem.persistence;

import dev.gameplat.common.game.texasholdem.session.HoldemSession;
import dev.gameplat.common.game.texasholdem.network.HoldemReady;
import dev.gameplat.common.world.table.TableMatchStorage;
import dev.gameplat.engine.Presence;
import dev.gameplat.engine.SnapshotException;
import dev.gameplat.engine.control.ComputerRoster;
import dev.gameplat.engine.games.texasholdem.TexasHoldem;
import dev.gameplat.engine.room.GameRoom.Member;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import org.junit.Test;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.Consumer;

import static dev.gameplat.engine.games.texasholdem.betting.BetDecision.Action.*;
import static org.junit.Assert.*;

public class HoldemNbtTest {
    private static final UUID TABLE = UUID.randomUUID(), A = UUID.randomUUID(), B = UUID.randomUUID();
    private final AtomicLong clock = new AtomicLong();
    private final AtomicInteger settled = new AtomicInteger();
    private final AtomicInteger notices = new AtomicInteger();
    private final HoldemSession session = HoldemSession.start(TABLE, List.of(new Member(A, 2, 5), new Member(B, 6, 9)),
            Map.of(A, "甲", B, "乙"), ComputerRoster.EMPTY, 4096, clock::get, settled::incrementAndGet, () -> {});

    @Test
    public void pendingRaiseBeforeSubmissionResumesWithNoPaymentAndNoOldToken() throws Exception {
        clock.set(4_200);
        assertTrue(session.tick());
        clock.addAndGet(4_567);
        assertFalse(session.tick());
        var tag = HoldemNbt.write(session);
        var restored = load(tag);
        assertEquals(session.match().snapshot(), restored.match().snapshot());
        clock.addAndGet(90_000);
        seatBoth(restored);
        assertEquals(40_433, restored.match().remainingMillis());
        assertFalse(restored.submit(A, session.token(), RAISE, 160));
        assertEquals(30, restored.match().viewFor(null).pot());
        assertTrue(restored.submit(A, restored.token(), RAISE, 160));
        assertEquals(180, restored.match().viewFor(null).pot());
    }

    @Test
    public void oldDecisionKeepsItsRemainingTimeAndOnlyNextOfferGets45Seconds() throws Exception {
        clock.set(4_200);
        assertTrue(session.tick());
        var tag = HoldemNbt.write(session);
        tag.putLong("RemainingMs", 15_433);
        var restored = load(tag);
        seatBoth(restored);
        assertEquals(15_433, restored.match().remainingMillis());
        assertTrue(restored.submit(A, restored.token(), RAISE, 160));
        assertEquals(45_000, restored.match().remainingMillis());
    }

    @Test
    public void departureAtExactDecisionExpirySavesOnlyOneTimeout() throws Exception {
        clock.set(4_200);
        assertTrue(session.tick());
        assertTrue(session.updatePresence(B, Presence.AWAY));
        clock.addAndGet(45_000);
        assertTrue(session.updatePresence(A, Presence.OFFLINE));
        assertTrue(session.paused());
        var restored = load(HoldemNbt.write(session));
        assertEquals(16_420, restored.match().resultRemainingMillis());
        clock.addAndGet(60_000);
        seatBoth(restored);
        assertFalse(restored.tick());
        assertEquals(session.match().viewFor(A).result(), restored.match().viewFor(A).result());
        clock.addAndGet(16_420);
        assertTrue(restored.tick());
        assertEquals(2, restored.match().snapshot().hand());
        assertEquals(30, restored.match().viewFor(null).pot());
    }

    @Test
    public void partialReadySurvivesRestartButOldCredentialsDoNot() throws Exception {
        clock.addAndGet(4_200);
        assertTrue(session.tick());
        assertTrue(session.submit(A, session.token(), FOLD, 0));
        clock.addAndGet(7_420);
        assertTrue(session.ready(A, session.token()));
        var tag = HoldemNbt.write(session);
        assertArrayEquals(new int[]{5}, tag.getIntArray("ReadySeats"));
        var loaded = load(tag);
        assertEquals(tag, HoldemNbt.write(loaded));
        clock.addAndGet(80_000);
        seatBoth(loaded);
        assertEquals(9_000, loaded.match().resultRemainingMillis());
        assertEquals(new HoldemReady(1, 2, true), loaded.ready(5));
        assertEquals(new HoldemReady(1, 2, false), loaded.ready(9));
        assertFalse(loaded.ready(A, loaded.token()));
        assertFalse(loaded.ready(B, session.token()));
        assertTrue(loaded.ready(B, loaded.token()));
        assertEquals(2, loaded.match().snapshot().hand());
        assertFalse(HoldemNbt.write(loaded).contains("ReadySeats"));
    }

    @Test
    public void previousPanelSnapshotKeepsRemainingMillisAndOpensReadingOnce() throws Exception {
        clock.addAndGet(4_200);
        assertTrue(session.tick());
        assertTrue(session.submit(A, session.token(), FOLD, 0));
        var saved = HoldemNbt.write(session);
        // 上一版已经保存 ReadySeats，展开中还剩 150 毫秒，升级不能重置阅读时间。
        saved.putLong("RemainingMs", 12_150);
        var previous = saved.copy();
        previous.remove("FoldRefundMs");
        var restored = load(previous);
        assertEquals(saved, HoldemNbt.write(restored));
        clock.addAndGet(60_000);
        seatBoth(restored);
        clock.addAndGet(149);
        assertFalse(restored.ready(A, restored.token()));
        clock.incrementAndGet();
        assertTrue(restored.ready(A, restored.token()));
        assertEquals(12_000, restored.match().resultRemainingMillis());
        assertFalse(restored.ready(A, restored.token()));
    }

    @Test
    public void legacyResultKeepsRemainingTimeWithoutReplayingPayout() throws Exception {
        clock.addAndGet(4_200);
        assertTrue(session.tick());
        assertTrue(session.submit(A, session.token(), FOLD, 0));
        var tag = HoldemNbt.write(session);
        tag.remove("ReadySeats");
        tag.remove("FoldRefundMs");
        tag.putLong("RemainingMs", 2_345);
        var loaded = load(tag);
        assertTrue(loaded.match().readingResult());
        assertTrue(loaded.readySeats().isEmpty());
        assertEquals(2_345, loaded.match().resultRemainingMillis());
        assertEquals(session.match().viewFor(A), loaded.match().viewFor(A));
        var updated = HoldemNbt.write(loaded);
        assertTrue(updated.contains("ReadySeats", Tag.TAG_INT_ARRAY));
        assertEquals(updated, HoldemNbt.write(load(updated)));
        tag.putLong("RemainingMs", 6_001);
        assertThrows(SnapshotException.class, () -> load(tag));
    }

    @Test
    public void legacyLastHandMigratesOnceAndCannotBeReadied() throws Exception {
        playToFinalResult();
        var tag = HoldemNbt.write(session);
        tag.remove("ReadySeats");
        tag.remove("FoldRefundMs");
        tag.putLong("RemainingMs", 5_000);
        var loaded = load(tag);
        assertEquals(2_480, loaded.match().resultRemainingMillis());
        var again = load(HoldemNbt.write(loaded));
        assertEquals(2_480, again.match().resultRemainingMillis());
        seatBoth(again);
        assertFalse(again.ready(A, again.token()));
        clock.addAndGet(2_480);
        assertTrue(again.tick());
        assertTrue(again.match().finished());
        assertEquals(session.match().finalScore(), again.match().finalScore());
        assertEquals(1, settled.get());
    }

    @Test
    public void readyListRequiresUniqueBoundSeatsDuringReadingOnly() {
        invalid(tag -> tag.putIntArray("ReadySeats", new int[0]));
        clock.addAndGet(4_200);
        assertTrue(session.tick());
        assertTrue(session.submit(A, session.token(), FOLD, 0));
        invalid(tag -> tag.putIntArray("ReadySeats", new int[]{5}));
        clock.addAndGet(4_420);
        assertFalse(session.tick());
        invalid(tag -> tag.putString("ReadySeats", "5"));
        invalid(tag -> tag.putIntArray("ReadySeats", new int[]{5, 5}));
        invalid(tag -> tag.putIntArray("ReadySeats", new int[]{42}));
    }

    @Test
    public void roundTripDuringRaiseAndFollowSameCardsToRiver() throws Exception {
        var opening = load(HoldemNbt.write(session));
        seatBoth(opening);
        assertTrue(opening.match().showingDeal());
        clock.addAndGet(4_200);
        opening.tick();
        assertTrue(opening.submit(A, opening.token(), RAISE, 160));
        long old = opening.token();
        clock.addAndGet(12_345);
        opening.tick();
        var saved = HoldemNbt.write(opening);
        var loaded = load(saved);
        assertEquals(opening.roundId(), loaded.roundId());
        assertEquals(opening.names(), loaded.names());
        assertEquals(saved, HoldemNbt.write(loaded));
        assertNotEquals(opening.revision(), loaded.revision());
        assertTrue(loaded.paused());
        assertTrue(loaded.match().actor().isEmpty());
        assertEquals(Presence.OFFLINE, loaded.presence(5).orElseThrow());
        seatBoth(loaded);
        assertEquals(32_655, loaded.match().remainingMillis());
        assertFalse(loaded.submit(B, old, CALL, 0));
        for (var current : List.of(opening, loaded)) {
            assertEquals(180, current.match().viewFor(null).pot());
            assertTrue(current.submit(B, current.token(), CALL, 0));
            for (int size : List.of(3, 4, 5)) {
                clock.addAndGet(3_000);
                assertTrue(current.tick());
                assertEquals(size, current.match().viewFor(null).board().size());
                assertTrue(current.submit(B, current.token(), CHECK, 0));
                assertTrue(current.submit(A, current.token(), CHECK, 0));
            }
        }
        assertEquals(opening.match().viewFor(A), loaded.match().viewFor(A));
        assertEquals(opening.match().viewFor(B), loaded.match().viewFor(B));
        assertEquals(HoldemNbt.write(opening), HoldemNbt.write(loaded));
    }

    @Test
    public void notifiedResultIsResubmittedOnceWithTheSameIdOnPausedReload() throws Exception {
        session.whenResultReady(s -> notices.incrementAndGet());
        playToFinalResult();
        assertEquals(1, notices.get());
        assertEquals(0, settled.get());
        assertTrue(session.controls().closed());
        clock.addAndGet(1000);
        assertTrue(session.updatePresence(A, Presence.OFFLINE));
        assertTrue(session.updatePresence(B, Presence.AWAY));
        assertTrue(session.paused());
        var loaded = load(HoldemNbt.write(session));
        assertTrue(loaded.controls().closed());
        assertTrue(loaded.isActive());
        assertFalse(loaded.resultNotified());
        loaded.whenResultReady(s -> {
            assertEquals(session.roundId(), s.roundId());
            notices.incrementAndGet();
        });
        loaded.whenResultReady(s -> fail());
        assertEquals(2, notices.get());
        assertEquals(session.match().finalScore(), loaded.match().finalScore());
        clock.addAndGet(90_000);
        assertTrue(loaded.updatePresence(B, Presence.SEATED));
        assertTrue(loaded.resume(B));
        assertEquals(2_480, loaded.match().resultRemainingMillis());
        clock.addAndGet(2_480);
        assertTrue(loaded.tick());
        assertFalse(loaded.tick());
        assertFalse(loaded.isActive());
        assertEquals(2, notices.get());
        assertEquals(1, settled.get());
    }

    @Test
    public void expiredUncontestedResultDoesNotReplayADealAfterRestore() throws Exception {
        playToFinalResult();
        var tag = HoldemNbt.write(session);
        tag.putLong("RemainingMs", 0);
        var restored = load(tag);
        seatBoth(restored);
        assertTrue(restored.tick());
        assertTrue(restored.match().finished());
        assertFalse(restored.tick());
    }

    @Test
    public void lateRegistrationAfterReloadPublishesPendingFinalScoreOnce() throws Exception {
        playToFinalResult();
        assertFalse(session.resultNotified());
        var restored = load(HoldemNbt.write(session));
        restored.whenResultReady(s -> notices.incrementAndGet());
        restored.whenResultReady(s -> notices.incrementAndGet());
        assertEquals(1, notices.get());
        assertTrue(restored.resultNotified());
        assertTrue(restored.updatePresence(A, Presence.SEATED));
        assertTrue(restored.updatePresence(B, Presence.SEATED));
        assertFalse(restored.paused());
        assertFalse(restored.submit(A, restored.token(), CALL, 0));
    }

    private void playToFinalResult() {
        for (int hand = 1; hand <= 4; hand++) {
            clock.addAndGet(4_200);
            assertTrue(session.tick());
            assertTrue(session.submit(hand % 2 == 1 ? A : B, session.token(), FOLD, 0));
            if (hand == 4) break;
            assertEquals(0, notices.get());
            clock.addAndGet(session.match().resultRemainingMillis());
            assertTrue(session.tick());
        }
    }

    @Test
    public void malformedSnapshotsCannotChangePlayersAmountsOrderOrPhase() {
        invalid(tag -> tag.putString("GameId", "doudizhu"));
        invalid(tag -> tag.putUUID("TableId", UUID.randomUUID()));
        invalid(tag -> tag.putLong("RemainingMs", 1));
        invalid(tag -> tag.putBoolean("ResultNotified", true));
        invalid(tag -> tag.putInt("Actor", 9));
        invalid(tag -> tag.putString("Presentation", "invalid"));
        invalid(tag -> tag.getCompound("Presentation").putInt("ElapsedMs", -1));
        invalid(tag -> tag.getCompound("Presentation").putInt("ElapsedMs", 4_200));
        invalid(tag -> tag.getCompound("Presentation").putInt("FromBoard", 3));
        invalid(tag -> tag.getCompound("Presentation").getCompound("Collecting").putInt("not-a-seat", 20));
        invalid(tag -> tag.putInt("BoardSize", 4));
        invalid(tag -> tag.putInt("After", 5));
        invalid(tag -> tag.putString("Phase", "RESULT"));
        invalid(tag -> tag.putInt("ComputerCount", 1));
        invalid(tag -> tag.getList("Seats", Tag.TAG_COMPOUND).getCompound(0).putUUID("Player", B));
        invalid(tag -> tag.getList("Seats", Tag.TAG_COMPOUND).getCompound(0).putInt("Opening", 999));
        invalid(tag -> tag.getList("Seats", Tag.TAG_COMPOUND).getCompound(0).putInt("Paid", 11));
        invalid(tag -> tag.getList("Seats", Tag.TAG_COMPOUND).getCompound(0).putByte("Acted", (byte) 2));
        invalid(tag -> {
            var deck = tag.getList("Deck", Tag.TAG_STRING);
            deck.set(0, deck.get(1));
        });
        protectedSnapshot(tag -> tag.putInt("FormatVersion", 77), SnapshotException.Reason.UNSUPPORTED_VERSION);
    }

    private HoldemSession load(CompoundTag tag) throws SnapshotException {
        return HoldemNbt.read(TABLE, tag, clock::get, settled::incrementAndGet, () -> {});
    }

    private void invalid(Consumer<CompoundTag> mutate) {
        protectedSnapshot(mutate, SnapshotException.Reason.CORRUPTED);
    }

    private void protectedSnapshot(Consumer<CompoundTag> mutate, SnapshotException.Reason reason) {
        var tag = HoldemNbt.write(session);
        mutate.accept(tag);
        var table = new CompoundTag();
        table.put(TableMatchStorage.KEY_MATCH_SNAPSHOT, tag);
        var original = table.copy();
        var storage = new TableMatchStorage(TexasHoldem.GAME.id());
        storage.load(TABLE, table, clock::get, () -> fail(), () -> fail());
        assertEquals(reason, storage.corruptReason().orElseThrow());
        assertFalse(storage.hasActiveMatch());
        assertTrue(storage.hasBlockedCorruptSnapshot());
        assertThrows(IllegalStateException.class,
                () -> storage.start(TABLE, session.members(), session.names(), 1, () -> {}, () -> {}));
        tag.remove("RoundId");
        var preserved = new CompoundTag();
        storage.save(preserved);
        assertEquals(original, preserved);
    }

    private void seatBoth(HoldemSession loaded) {
        assertTrue(loaded.updatePresence(A, Presence.SEATED));
        assertTrue(loaded.paused());
        assertTrue(loaded.updatePresence(B, Presence.SEATED));
        assertFalse(loaded.paused());
    }
}
