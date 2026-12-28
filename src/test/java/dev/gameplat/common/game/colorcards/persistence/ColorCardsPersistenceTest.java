package dev.gameplat.common.game.colorcards.persistence;

import dev.gameplat.common.world.table.TableMatchStorage;
import dev.gameplat.common.game.colorcards.session.ColorCardsSession;
import dev.gameplat.common.game.colorcards.session.SessionFixture;
import dev.gameplat.common.world.table.TableBlockEntity;
import dev.gameplat.common.world.table.TableBlockEntity.SeatedOccupant;
import dev.gameplat.engine.Presence;
import dev.gameplat.engine.games.colorcards.RoundRandom;
import dev.gameplat.engine.games.colorcards.card.Card;
import dev.gameplat.engine.games.colorcards.card.CardColor;
import dev.gameplat.engine.games.colorcards.card.StandardDeck;
import dev.gameplat.engine.games.colorcards.rules.ColorCards;
import dev.gameplat.engine.games.colorcards.save.ColorCardsSave;
import dev.gameplat.engine.SnapshotException.Reason;
import dev.gameplat.engine.games.colorcards.view.ColorCardsView.Action;
import dev.gameplat.engine.room.GameRoom;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import org.junit.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.Assert.*;

public class ColorCardsPersistenceTest {
    private static final UUID TABLE_ID = new UUID(42, 1);
    private static final UUID P1 = new UUID(0, 1);
    private static final UUID P2 = new UUID(0, 2);
    private static final UUID P3 = new UUID(0, 3);

    @Test
    public void pauseJustAfterGraceExpiresReloadsWithZeroRemainingAndTimesOutOnce() {
        long[] now = {0};
        var room = new GameRoom(ColorCards.GAME, 4);
        room.join(P1, 0);
        room.join(P2, 2);
        var seats = room.members().stream().map(GameRoom.Member::seatId).toList();
        var session = SessionFixture.start(TABLE_ID, room.members(), Map.of(P1, "A", P2, "B"),
                RoundRandom.seeded(17L, seats), () -> now[0], () -> {});
        now[0] += 2_000L;
        assertTrue(session.tick());
        if (!session.view(null).table().orElseThrow().timer().hasDecision()) {
            now[0] += 3000;
            assertTrue(session.tick());
        }
        assertTrue(session.view(null).table().orElseThrow().timer().hasDecision());
        int actor = session.view(null).table().orElseThrow().actingSeat();
        boolean first = actor == seats.get(0);
        now[0] = 12_000;
        assertTrue(session.updatePresence(first ? P1 : P2, Presence.OFFLINE));
        now[0] += 5_010;
        assertTrue(session.updatePresence(first ? P2 : P1, Presence.AWAY));
        var tag = new CompoundTag();
        tag.put(TableMatchStorage.KEY_MATCH_SNAPSHOT, ColorCardsNbt.write(session));
        var storage = new TableMatchStorage(ColorCards.GAME.id());
        storage.load(TABLE_ID, tag, () -> now[0], () -> {}, () -> {});
        var restored = storage.activeSession(ColorCardsSession.class).orElseThrow();
        assertEquals(0L, restored.view(null).table().orElseThrow().remainingMillis());
        assertFalse(restored.tick());
        restored.updatePresence(P1, Presence.SEATED);
        restored.updatePresence(P2, Presence.SEATED);
        assertTrue(restored.tick());
        assertFalse(restored.tick());
    }

    @Test
    public void wrongSnapshotTagIsPreservedAndBlocksStartUntilCleared() {
        var tag = new CompoundTag();
        tag.putString(TableMatchStorage.KEY_MATCH_SNAPSHOT, "opaque");
        var storage = new TableMatchStorage(ColorCards.GAME.id());
        storage.load(TABLE_ID, tag, () -> {}, () -> {});
        assertEquals(Optional.of(Reason.CORRUPTED), storage.corruptReason());
        assertThrows(IllegalStateException.class, () ->
                storage.start(TABLE_ID, List.of(), Map.of(), 1L, () -> {}, () -> {}));
        var saved = new CompoundTag();
        storage.save(saved);
        assertEquals(tag, saved);
        storage.clear();
        assertFalse(storage.hasBlockedCorruptSnapshot());
        storage.load(TABLE_ID, new CompoundTag(), () -> {}, () -> {});
        assertTrue(storage.corruptReason().isEmpty());
    }

    @Test
    public void nbtRoundTripPreservesStateChairsNamesSeatHistoryAndPausedRemainingTime() {
        long[] clock = { 50_000L };
        var room = new GameRoom(ColorCards.GAME, 4);
        room.join(P1, 1);
        room.join(P2, 3);
        var ids = new ArrayList<>(List.of(
                "none/wild_draw_four/1", "none/shield/1",
                "red/0/1", "red/8/1",
                "red/1/1", "red/9/1",
                "red/2/1", "blue/0/1",
                "red/3/1", "blue/1/1",
                "red/4/1", "blue/2/1",
                "red/5/1", "blue/3/1",
                "red/7/1"));
        for (Card c : StandardDeck.CURRENT.contents()) {
            if (!ids.contains(c.id())) ids.add(c.id());
        }
        var seats = room.members().stream().map(GameRoom.Member::seatId).toList();
        var random = RoundRandom.scripted(99L, seats, ids, seats.get(0), List.of(), StandardDeck.CURRENT);
        var dirtyCount = new AtomicInteger();
        var session = SessionFixture.start(TABLE_ID, room.members(), Map.of(P1, "Alice", P2, "Bob"),
                random, () -> clock[0], room::resetReadiness);
        clock[0] += 2_000L;
        assertTrue(session.tick());

        // P1 出万能摸四进入选色，消耗 4 秒后，P2 离线由 P3 替补（记录新名字和跨席历史）。
        var tok = session.view(P1).personal().orElseThrow().decision().orElseThrow().token();
        assertTrue(session.play(P1, tok, List.of("none/wild_draw_four/1")).accepted());
        clock[0] += 4_000L;
        assertTrue(session.updatePresence(P2, Presence.OFFLINE));
        assertTrue(session.takeOverSeat(seats.get(1), P3, "Charlie", true));

        // 写入 NBT 并在新 TableMatchStorage 中恢复（模拟停服重启后读档）。
        CompoundTag savedTableTag = new CompoundTag();
        savedTableTag.put(TableMatchStorage.KEY_MATCH_SNAPSHOT, ColorCardsNbt.write(session));

        long[] restoredClock = { 900_000L };
        TableMatchStorage storage = new TableMatchStorage(ColorCards.GAME.id());
        storage.load(TABLE_ID, savedTableTag, () -> restoredClock[0], room::resetReadiness, dirtyCount::incrementAndGet);

        assertTrue(storage.hasActiveMatch());
        assertFalse(storage.hasBlockedCorruptSnapshot());
        ColorCardsSession restored = storage.activeSession(ColorCardsSession.class).orElseThrow();
        assertEquals(session.roundId(), restored.roundId());
        assertEquals(Map.of(seats.get(0), 1, seats.get(1), 3), restored.seatChairs());
        assertEquals("Alice", restored.playerName(P1));
        assertEquals("Charlie", restored.playerName(P3));
        assertEquals(OptionalInt.of(seats.get(1)), restored.seatOf(P3));
        assertTrue("Replaced player P2 must not regain seat after reload", restored.seatOf(P2).isEmpty());
        assertFalse("P2 must stay blocked from peeking seat 0 after reload",
                restored.canTakeOver(seats.get(0), P2, true));

        // 恢复后必须处于全员离线暂停状态，保留精确的 6 秒剩余选色时间。
        assertTrue(restored.view(null).table().orElseThrow().paused());
        assertEquals(6_000L, restored.view(null).table().orElseThrow().remainingMillis());
        assertEquals(Optional.of(Presence.OFFLINE), restored.presence(seats.get(0)));
        assertEquals(Optional.of(Presence.OFFLINE), restored.presence(seats.get(1)));

        // P1 与 P3 归位后自动恢复并可继续完成选色。
        assertTrue(restored.updatePresence(P1, Presence.SEATED));
        assertTrue(restored.updatePresence(P3, Presence.SEATED));
        assertFalse(restored.view(null).table().orElseThrow().paused());
        var colorDec = restored.view(P1).personal().orElseThrow().decision().orElseThrow();
        assertTrue(colorDec.actions().contains(Action.CHOOSE_COLOR));
        assertTrue(restored.chooseColor(P1, colorDec.token(), CardColor.RED).accepted());
        assertTrue("State changes should invoke onDirty", dirtyCount.get() > 0);
    }

    @Test
    public void unsupportedVersionAndCorruptedSnapshotsArePreservedWithoutSilentOverwrite() {
        var room = new GameRoom(ColorCards.GAME, 4);
        room.join(P1, 0);
        room.join(P2, 2);
        var session = ColorCardsSession.start(TABLE_ID, room.members(), Map.of(P1, "Alice", P2, "Bob"),
                1234L, () -> {}, () -> {});
        CompoundTag validMatch = ColorCardsNbt.write(session);

        // 1. 未知高版本快照：读档不崩溃、标记 UNSUPPORTED_VERSION、禁止新开覆盖、再次存盘原样保留。
        CompoundTag futureMatch = validMatch.copy();
        futureMatch.putInt(ColorCardsNbt.KEY_FORMAT_VERSION, ColorCardsSave.FORMAT_VERSION + 7);
        futureMatch.putString("FutureExtraField", "must-stay-intact");
        CompoundTag tableTag1 = new CompoundTag();
        tableTag1.put(TableMatchStorage.KEY_MATCH_SNAPSHOT, futureMatch);

        TableMatchStorage storage1 = new TableMatchStorage(ColorCards.GAME.id());
        storage1.load(TABLE_ID, tableTag1, () -> {}, () -> {});
        assertFalse(storage1.hasActiveMatch());
        assertTrue(storage1.hasBlockedCorruptSnapshot());
        assertEquals(Optional.of(Reason.UNSUPPORTED_VERSION), storage1.corruptReason());
        assertThrows(IllegalStateException.class, () ->
                storage1.start(TABLE_ID, room.members(), Map.of(P1, "Alice", P2, "Bob"), 1L, () -> {}, () -> {}));

        CompoundTag resaved1 = new CompoundTag();
        storage1.save(resaved1);
        assertEquals("Unsupported snapshot tag must be preserved byte-for-byte",
                futureMatch, resaved1.getCompound(TableMatchStorage.KEY_MATCH_SNAPSHOT));

        // 2. 损坏快照（牌堆缺牌）：标记 CORRUPTED、再次存盘原样保留；明确 clear() 后可正常新开。
        CompoundTag brokenMatch = validMatch.copy();
        ListTag stock = brokenMatch.getList("Stock", Tag.TAG_STRING);
        stock.remove(0);
        CompoundTag tableTag2 = new CompoundTag();
        tableTag2.put(TableMatchStorage.KEY_MATCH_SNAPSHOT, brokenMatch);

        TableMatchStorage storage2 = new TableMatchStorage(ColorCards.GAME.id());
        storage2.load(TABLE_ID, tableTag2, () -> {}, () -> {});
        assertFalse(storage2.hasActiveMatch());
        assertTrue(storage2.hasBlockedCorruptSnapshot());
        assertEquals(Optional.of(Reason.CORRUPTED), storage2.corruptReason());

        CompoundTag resaved2 = new CompoundTag();
        storage2.save(resaved2);
        assertEquals("Corrupted snapshot tag must be preserved verbatim",
                brokenMatch, resaved2.getCompound(TableMatchStorage.KEY_MATCH_SNAPSHOT));

        storage2.clear();
        assertFalse(storage2.hasBlockedCorruptSnapshot());
        CompoundTag afterClear = new CompoundTag();
        storage2.save(afterClear);
        assertFalse(afterClear.contains(TableMatchStorage.KEY_MATCH_SNAPSHOT));
        assertTrue(storage2.start(TABLE_ID, room.members(), Map.of(P1, "Alice", P2, "Bob"),
                55L, () -> {}, () -> {}).isActive());
    }

    @Test
    public void duplicateChairIndexOrMissingRequiredFieldsAreRejectedAsCorrupted() {
        var room = new GameRoom(ColorCards.GAME, 4);
        room.join(P1, 0);
        room.join(P2, 2);
        var session = ColorCardsSession.start(TABLE_ID, room.members(), Map.of(P1, "Alice", P2, "Bob"),
                5678L, () -> {}, () -> {});

        CompoundTag dupChair = ColorCardsNbt.write(session);
        dupChair.getList("Seats", Tag.TAG_COMPOUND).getCompound(1).putInt("Chair", 0);
        CompoundTag tag = new CompoundTag();
        tag.put(TableMatchStorage.KEY_MATCH_SNAPSHOT, dupChair);

        TableMatchStorage storage = new TableMatchStorage(ColorCards.GAME.id());
        storage.load(TABLE_ID, tag, () -> {}, () -> {});
        assertEquals(Optional.of(Reason.CORRUPTED), storage.corruptReason());
        assertTrue(storage.hasBlockedCorruptSnapshot());
    }

    @Test
    public void settlementRoomRebuildKeepsSeatedHostOrHandsOverByChairOrder() {
        // 1. 原房主仍在座（即使椅位靠后）：保留原房主，并清空准备状态。
        var kept = TableBlockEntity.rebuildRoom(ColorCards.GAME,
                List.of(new SeatedOccupant(P2, 0), new SeatedOccupant(P1, 3)), P1);
        assertEquals(Optional.of(P1), kept.host());
        assertEquals(2, kept.members().size());
        assertFalse(kept.isReady(P2));

        // 2. 原房主（P1）缺席或已被替补：按在座物理椅位顺延（椅位 1 的 P3 先于椅位 2 的 P2）。
        var handedOver = TableBlockEntity.rebuildRoom(ColorCards.GAME,
                List.of(new SeatedOccupant(P2, 2), new SeatedOccupant(P3, 1)), P1);
        assertEquals(Optional.of(P3), handedOver.host());
        assertEquals(List.of(P3, P2), handedOver.members().stream().map(GameRoom.Member::playerId).toList());

        // 3. 无人在座：空房间。
        var empty = TableBlockEntity.rebuildRoom(ColorCards.GAME, List.of(), P1);
        assertTrue(empty.host().isEmpty());
        assertTrue(empty.members().isEmpty());
    }

    @Test
    public void legacyKeepAndMismatchedNbtMigrateOrPreserveCleanly() {
        long[] clock = { 10_000L };
        var room = new GameRoom(ColorCards.GAME, 4);
        room.join(P1, 0);
        room.join(P2, 2);
        var ids = new ArrayList<>(List.of(
                "red/1/1", "red/2/1",
                "blue/1/1", "blue/2/1",
                "blue/3/1", "blue/4/1",
                "blue/5/1", "blue/6/1",
                "yellow/1/1", "yellow/2/1",
                "yellow/3/1", "yellow/4/1",
                "green/1/1", "green/2/1",
                "red/0/1",
                "red/9/1"));
        for (Card c : StandardDeck.CURRENT.contents()) {
            if (!ids.contains(c.id())) ids.add(c.id());
        }
        var seats = room.members().stream().map(GameRoom.Member::seatId).toList();
        var session = SessionFixture.start(TABLE_ID, room.members(), Map.of(P1, "Alice", P2, "Bob"),
                RoundRandom.scripted(77L, seats, ids, seats.get(0), List.of(), StandardDeck.CURRENT), () -> clock[0], () -> {});
        clock[0] += 2_000L;
        assertTrue(session.tick());

        // 1. 构造旧版 NBT：将牌库顶 red/9/1 移入席位 0 手牌，并写入 DrawnChoice + Timeout="keep"。
        CompoundTag legacyNbt = ColorCardsNbt.write(session);
        ListTag stock = legacyNbt.getList("Stock", Tag.TAG_STRING);
        String drawnCard = stock.getString(0);
        assertEquals("red/9/1", drawnCard);
        stock.remove(0);
        legacyNbt.getList("Seats", Tag.TAG_COMPOUND).getCompound(0)
                .getList("Hand", Tag.TAG_STRING).add(StringTag.valueOf(drawnCard));
        legacyNbt.putString("DrawnChoice", drawnCard);
        long oldSeq = legacyNbt.getLong("DecisionSequence") + 1;
        legacyNbt.putLong("DecisionSequence", oldSeq);
        CompoundTag open = legacyNbt.getCompound("OpenDecision");
        open.putLong("Number", oldSeq);
        open.putString("Timeout", "keep");
        open.putLong("ElapsedMs", 4_000L);
        open.putLong("LimitMs", 10_000L);
        open.putLong("DurationMs", 10_000L);

        CompoundTag tableTag = new CompoundTag();
        tableTag.put(TableMatchStorage.KEY_MATCH_SNAPSHOT, legacyNbt);
        TableMatchStorage storage = new TableMatchStorage(ColorCards.GAME.id());
        storage.load(TABLE_ID, tableTag, () -> 500_000L, () -> {}, () -> {});

        assertFalse(storage.hasBlockedCorruptSnapshot());
        assertTrue(storage.hasActiveMatch());
        ColorCardsSession migrated = storage.activeSession(ColorCardsSession.class).orElseThrow();
        var migratedTable = migrated.view(null).table().orElseThrow();
        assertTrue(migratedTable.paused());
        assertEquals(seats.get(1).intValue(), migratedTable.actingSeat());
        assertEquals(30_000L, migratedTable.remainingMillis());
        assertEquals(8, migrated.view(null).seats().get(0).remaining());
        assertEquals(stock.size(), migratedTable.stockSize());

        // 写回 NBT 后不再包含 DrawnChoice，二次重载完全幂等（无重复摸牌或跳回合）。
        CompoundTag savedOnce = new CompoundTag();
        storage.save(savedOnce);
        CompoundTag savedSnap = savedOnce.getCompound(TableMatchStorage.KEY_MATCH_SNAPSHOT);
        assertFalse(savedSnap.contains("DrawnChoice"));
        assertEquals("normal", savedSnap.getCompound("OpenDecision").getString("Timeout"));

        TableMatchStorage reloadedStorage = new TableMatchStorage(ColorCards.GAME.id());
        reloadedStorage.load(TABLE_ID, savedOnce, () -> 600_000L, () -> {}, () -> {});
        ColorCardsSession reloaded = reloadedStorage.activeSession(ColorCardsSession.class).orElseThrow();
        assertEquals(migrated.exportSave(), reloaded.exportSave());

        // 2. 损坏的旧档（DrawnChoice 与 Timeout="normal" 冲突）：必须判 CORRUPTED 且原样保留不覆盖。
        CompoundTag corruptLegacy = legacyNbt.copy();
        corruptLegacy.getCompound("OpenDecision").putString("Timeout", "normal");
        CompoundTag corruptTableTag = new CompoundTag();
        corruptTableTag.put(TableMatchStorage.KEY_MATCH_SNAPSHOT, corruptLegacy);
        TableMatchStorage corruptStorage = new TableMatchStorage(ColorCards.GAME.id());
        corruptStorage.load(TABLE_ID, corruptTableTag, () -> 500_000L, () -> {}, () -> {});
        assertFalse(corruptStorage.hasActiveMatch());
        assertTrue(corruptStorage.hasBlockedCorruptSnapshot());
        assertEquals(Optional.of(Reason.CORRUPTED), corruptStorage.corruptReason());
        CompoundTag preserved = new CompoundTag();
        corruptStorage.save(preserved);
        assertEquals(corruptLegacy, preserved.getCompound(TableMatchStorage.KEY_MATCH_SNAPSHOT));
    }
}
