package dev.gameplat.common.game;

import dev.gameplat.common.game.colorcards.session.ColorCardsSession;
import dev.gameplat.common.game.doudizhu.session.DoudizhuSession;
import dev.gameplat.common.world.table.TableMatchStorage;
import dev.gameplat.engine.control.ComputerRoster;
import dev.gameplat.engine.control.SeatControl;
import dev.gameplat.engine.SnapshotException.Reason;
import dev.gameplat.engine.games.colorcards.rules.ColorCards;
import dev.gameplat.engine.games.doudizhu.Doudizhu;
import dev.gameplat.engine.games.doudizhu.round.Action;
import dev.gameplat.engine.room.GameRoom.Member;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import org.junit.Test;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.Consumer;

import static dev.gameplat.common.world.table.TableMatchStorage.KEY_MATCH_SNAPSHOT;
import static dev.gameplat.engine.control.ComputerAppearance.*;
import static dev.gameplat.engine.Presence.*;
import static org.junit.Assert.*;

public class ComputerNbtTest {
    private static final UUID TABLE = UUID.randomUUID(), HUMAN = UUID.randomUUID();
    private static final UUID FIRST = UUID.randomUUID(), SECOND = UUID.randomUUID();
    private static final List<Member> MEMBERS = List.of(
            new Member(HUMAN, 0, 21), new Member(FIRST, 3, 9), new Member(SECOND, 2, 13));
    private static final Map<UUID, String> NAMES = Map.of(HUMAN, "A", FIRST, "甲", SECOND, "乙");
    private static final Runnable NONE = () -> {};

    private TableMatchStorage start(boolean poker, ComputerRoster roster) {
        var storage = new TableMatchStorage((poker ? Doudizhu.GAME : ColorCards.GAME).id());
        storage.start(TABLE, MEMBERS, NAMES, roster, 20L, NONE, NONE);
        return storage;
    }

    private CompoundTag save(TableMatchStorage storage) {
        var tag = new CompoundTag();
        storage.save(tag);
        return tag;
    }

    private SeatSession reload(TableMatchStorage storage, CompoundTag saved) {
        storage.load(TABLE, saved, () -> 0L, NONE, NONE);
        assertFalse(storage.hasBlockedCorruptSnapshot());
        return storage.activeSeats().orElseThrow();
    }

    @Test
    public void twoMaidSeatsSurviveRestartAndOnlyTheDepartedSeatChangesToAnOrdinaryComputer() {
        var roster = new ComputerRoster(Map.of(), Map.of(9, FIRST, 13, SECOND));
        for (boolean poker : List.of(false, true)) {
            var storage = start(poker, roster);
            var original = storage.activeSeats().orElseThrow();
            assertFalse(original.computers().ranked());
            assertEquals(SEATED, original.presence(9).orElseThrow());
            assertEquals(FIRST, original.controls().current(9).orElseThrow().entityId().orElseThrow());
            var saved = save(storage);
            var raw = saved.getCompound(KEY_MATCH_SNAPSHOT);
            assertEquals(poker ? 3 : 5, raw.getInt("FormatVersion"));
            assertEquals(2, raw.getInt("MaidCount"));
            assertEquals(2, raw.getInt("ComputerCount"));
            var game = reload(storage, saved);
            assertEquals(roster, game.computers());
            assertEquals(original.roundId(), game.roundId());
            assertEquals(AWAY, game.presence(9).orElseThrow());
            assertEquals(AWAY, game.presence(13).orElseThrow());
            assertTrue(game.updatePresence(HUMAN, SEATED));
            assertTrue(game.paused());
            assertFalse(game.updatePresence(FIRST, SEATED));
            assertFalse(game.replaceMaid(21, CAT));
            assertTrue(game.replaceMaid(9, CAT));
            assertFalse(game.replaceMaid(9, WOLF));
            assertFalse(game.replaceMaid(13, CAT));
            assertTrue(game.paused());
            var one = reload(storage, save(storage));
            assertEquals(Map.of(9, CAT), one.computers().bySeat());
            assertEquals(Map.of(13, SECOND), one.computers().maids());
            assertEquals(SeatControl.computer(FIRST), one.controls().current(9).orElseThrow());
            assertEquals(SECOND, one.controls().current(13).orElseThrow().entityId().orElseThrow());
            assertEquals(SEATED, one.presence(9).orElseThrow());
            assertEquals(AWAY, one.presence(13).orElseThrow());
            assertTrue(one.updatePresence(HUMAN, SEATED));
            assertTrue(one.paused());
            assertTrue(one.replaceMaid(13, WOLF));
            assertFalse(one.paused());
            var finished = save(storage);
            assertEquals(poker ? 2 : 4, finished.getCompound(KEY_MATCH_SNAPSHOT).getInt("FormatVersion"));
            assertFalse(finished.getCompound(KEY_MATCH_SNAPSHOT).contains("MaidCount"));
            var both = reload(storage, finished);
            assertFalse(both.computers().ranked());
            assertEquals(Map.of(9, CAT, 13, WOLF), both.computers().bySeat());
            assertTrue(both.computers().maids().isEmpty());
            assertFalse(both.controls().allowsPlayer(13, SECOND));
            assertFalse(both.updatePresence(SECOND, SEATED));
        }
    }

    private static ListTag rows(CompoundTag raw) {
        return raw.getList("Computers", Tag.TAG_COMPOUND);
    }

    @Test
    public void onlyReplaceMissingMaidsWithChairsAndUseNormalTimeoutForTheOtherSeat() {
        var roster = new ComputerRoster(Map.of(), Map.of(9, FIRST, 13, SECOND));
        for (boolean poker : List.of(false, true)) {
            var storage = start(poker, roster);
            var now = new AtomicLong();
            storage.load(TABLE, save(storage), now::get, NONE, NONE);
            var game = storage.activeSeats().orElseThrow();
            // 9 号逻辑席在 3 号椅，缺椅。13 号逻辑席在 2 号椅，可确认替补。
            game.disconnects().updateChairs(0b0101);
            assertTrue(game.updatePresence(HUMAN, SEATED));
            assertTrue(game.needsMaidReplacement());
            assertFalse(game.resume(HUMAN));
            assertTrue(game.resumeWithMaidReplacement(HUMAN));
            assertEquals(Map.of(9, FIRST), game.computers().maids());
            assertEquals(1, game.computers().bySeat().size());
            assertTrue(game.computers().bySeat().containsKey(13));
            assertEquals(AWAY, game.presence(9).orElseThrow());
            assertTrue(game.updatePresence(HUMAN, AWAY));
            assertTrue(game.updatePresence(HUMAN, SEATED));
            assertTrue(game.paused());
            assertFalse(game.needsMaidReplacement());
            assertTrue(game.resume(HUMAN));
            // 种子 20 使两款游戏均由 9 号席先行动，先走完发牌再验证整段时限。
            long dealMillis = poker ? storage.latestSession(DoudizhuSession.class).orElseThrow().round().remainingMillis() : 2_000;
            now.addAndGet(dealMillis);
            assertTrue(game.serverTick());
            long remaining;
            if (poker) {
                var round = storage.latestSession(DoudizhuSession.class).orElseThrow().round();
                assertEquals(9, round.snapshot().openingSeat());
                remaining = round.remainingMillis();
            } else {
                var current = storage.activeSession(ColorCardsSession.class).orElseThrow().exportSave().openDecision().orElseThrow();
                assertEquals(9, current.seat());
                remaining = current.durationMillis();
            }
            assertTrue(remaining > 5_000);
            now.addAndGet(remaining - 1);
            assertFalse(game.serverTick());
            now.incrementAndGet();
            assertTrue(game.serverTick());
            if (poker) {
                var bid = storage.latestSession(DoudizhuSession.class).orElseThrow().round().bids().get(0);
                assertEquals(9, bid.seat());
                assertEquals(Action.DECLINE_CALL, bid.action());
            } else {
                assertNotEquals(9, storage.activeSession(ColorCardsSession.class).orElseThrow().exportSave().actingSeat());
            }
            game.disconnects().updateChairs(0b1101);
            assertTrue(game.updateComputerPresence(9, true));
            assertEquals(FIRST, game.controls().current(9).orElseThrow().entityId().orElseThrow());
            assertEquals(3, game.chairOfSeat(9).orElseThrow());
        }
    }

    private void invalid(TableMatchStorage table, CompoundTag valid, Consumer<CompoundTag> corrupt) {
        var tag = valid.copy();
        corrupt.accept(tag.getCompound(KEY_MATCH_SNAPSHOT));
        var expected = tag.copy();
        table.load(TABLE, tag, NONE, NONE);
        assertEquals(Reason.CORRUPTED, table.corruptReason().orElseThrow());
        assertTrue(table.activeSeats().isEmpty());
        assertEquals(expected, save(table));
    }

    @Test
    public void rejectMismatchedIdentityAndNeverDowngradeDamagedMaidMatchesToRanked() {
        var roster = new ComputerRoster(Map.of(13, CAT), Map.of(9, FIRST));
        for (boolean poker : List.of(false, true)) {
            var storage = start(poker, roster);
            var saved = save(storage);
            invalid(storage, saved, raw -> raw.putInt("FormatVersion", poker ? 1 : 3));
            invalid(storage, saved, raw -> raw.putInt("FormatVersion", poker ? 2 : 4));
            invalid(storage, saved, raw -> raw.remove("MaidCount"));
            invalid(storage, saved, raw -> raw.putInt("MaidCount", 2));
            invalid(storage, saved, raw -> raw.putByte("MaidCount", (byte) 1));
            invalid(storage, saved, raw -> rows(raw).getCompound(0).putUUID("Maid", HUMAN));
            invalid(storage, saved, raw -> rows(raw).getCompound(0).putUUID("Participant", SECOND));
            invalid(storage, saved, raw -> rows(raw).getCompound(0).putString("Appearance", WOLF.name()));
            invalid(storage, saved, raw -> rows(raw).getCompound(0).remove("Maid"));
            invalid(storage, saved, raw -> rows(raw).set(1, rows(raw).getCompound(0).copy()));
            invalid(storage, saved, raw -> rows(raw).remove(0));
            assertEquals(roster, reload(storage, saved).computers());
            assertThrows(IllegalArgumentException.class, () ->
                    start(poker, new ComputerRoster(Map.of(), Map.of(9, SECOND))));
        }
    }
}
