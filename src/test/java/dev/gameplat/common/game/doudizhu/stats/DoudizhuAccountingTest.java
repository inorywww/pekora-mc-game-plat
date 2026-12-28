package dev.gameplat.common.game.doudizhu.stats;

import com.mojang.datafixers.DSL;
import com.mojang.datafixers.DataFixer;
import com.mojang.datafixers.schemas.Schema;
import com.mojang.serialization.Dynamic;
import dev.gameplat.common.game.doudizhu.persistence.DoudizhuNbt;
import dev.gameplat.common.game.doudizhu.session.DoudizhuSession;
import dev.gameplat.common.world.table.TableMatchStorage;
import dev.gameplat.engine.control.ComputerAppearance;
import dev.gameplat.engine.control.ComputerRoster;
import dev.gameplat.engine.Presence;
import dev.gameplat.engine.games.doudizhu.Doudizhu;
import dev.gameplat.engine.games.doudizhu.round.Phase;
import dev.gameplat.engine.games.doudizhu.stats.DoudizhuLeaderboard.Entry;
import dev.gameplat.engine.room.GameRoom.Member;
import dev.gameplat.engine.stats.MatchRecord;
import net.minecraft.SharedConstants;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.storage.DimensionDataStorage;
import org.junit.BeforeClass;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicLong;

import static org.junit.Assert.*;

public class DoudizhuAccountingTest {
    @Rule public TemporaryFolder temp = new TemporaryFolder();
    private static final UUID A = new UUID(0, 1), B = new UUID(0, 2), C = new UUID(0, 3), D = new UUID(0, 4);
    private static final MatchRecord<Integer> FIRST = new MatchRecord<>(Doudizhu.GAME.id(),
            new UUID(1, 1), Map.of(A, -48, B, 32, C, 16));
    private static final Map<UUID, String> NAMES = Map.of(A, "Alice", B, "Bob", C, "Carol");
    private static final List<Member> MEMBERS = List.of(new Member(A, 3, 130), new Member(B, 1, 9), new Member(C, 0, 2));

    // 只验证同版本世界数据读写，避免在单测中初始化完整迁移器。
    private static final DataFixer SAME_VERSION = new DataFixer() {
        @Override
        public <T> Dynamic<T> update(DSL.TypeReference type, Dynamic<T> data, int from, int to) {
            assertEquals(from, to);
            return data;
        }

        @Override
        public Schema getSchema(int version) {
            throw new UnsupportedOperationException();
        }
    };

    @BeforeClass
    public static void version() {
        SharedConstants.tryDetectVersion();
    }

    private static DoudizhuAccounting open(Path dir) {
        return new DoudizhuAccounting(new DimensionDataStorage(dir.toFile(), SAME_VERSION), dir);
    }

    @Test
    public void twoMaidsOrTheirSubstitutesFinishWithoutRecordingAnyoneIncludingTheirOwner() throws Exception {
        var roster = new ComputerRoster(Map.of(), Map.of(9, B, 2, C));
        for (boolean replace : List.of(false, true)) {
            var now = new AtomicLong();
            var dir = temp.newFolder().toPath();
            var table = UUID.randomUUID();
            var session = DoudizhuSession.start(table, MEMBERS, NAMES, roster, 20, now::get, () -> {}, () -> {});
            session.whenResultReady(open(dir)::settle);
            if (replace) {
                assertTrue(session.replaceMaid(9, ComputerAppearance.WOLF));
                assertTrue(session.replaceMaid(2, ComputerAppearance.CAT));
            }
            var round = session.round();
            for (int i = 0; i < 2_000 && round.phase() != Phase.FINISH; i++) {
                now.addAndGet(Math.min(round.remainingMillis(), 3_000));
                session.serverTick();
            }
            assertEquals(3, round.settlement().orElseThrow().points().size());
            var restored = DoudizhuNbt.read(table, DoudizhuNbt.write(session), now::get, () -> {}, () -> {});
            restored.whenResultReady(open(dir)::settle);
            assertFalse(restored.needsMaidReplacement());
            assertTrue(restored.updatePresence(A, Presence.SEATED));
            if (restored.paused()) assertTrue(restored.resume(A));
            assertTrue(DoudizhuAccounting.freeze(restored).isEmpty());
            assertTrue(open(dir).leaderboard().isEmpty());
            assertFalse(Files.exists(dir.resolve(DoudizhuStatsData.FILE + ".dat")));
            assertFalse(Files.exists(dir.resolve(DoudizhuStatsData.FILE + "_pending.dat")));
        }
    }

    @Test
    public void mixedLastMoveAndReloadDoNotPostAndNextHumanGameCanScore() throws Exception {
        var directory = temp.newFolder().toPath();
        var accounting = open(directory);
        var storage = new TableMatchStorage(Doudizhu.GAME.id());
        var table = UUID.randomUUID();
        var mixed = new ComputerRoster(Map.of(130, ComputerAppearance.PIGLIN, 9, ComputerAppearance.WOLF));
        for (var roster : List.of(mixed, ComputerRoster.EMPTY)) {
            storage.start(table, MEMBERS, NAMES, roster, 20, () -> {}, () -> {});
            var session = storage.latestSession(DoudizhuSession.class).orElseThrow();
            var round = session.round();
            for (int i = 0; i < 500 && round.phase() != Phase.FINISH; i++) round.advance(round.remainingMillis());
            assertEquals(3, round.settlement().orElseThrow().points().size());
            assertEquals(roster.ranked(), DoudizhuAccounting.freeze(session).isPresent());
            session.whenResultReady(accounting::settle);

            var saved = new CompoundTag();
            storage.save(saved);
            storage.load(table, saved, () -> {}, () -> {});
            var restored = storage.latestSession(DoudizhuSession.class).orElseThrow();
            assertEquals(roster, restored.computers());
            var expected = round.settlement().orElseThrow();
            var actual = restored.round().settlement().orElseThrow();
            assertEquals(expected.points(), actual.points());
            assertEquals(expected.commonMultiplier(), actual.commonMultiplier());
            assertEquals(expected.finisher(), actual.finisher());
            restored.whenResultReady(accounting::settle);
            storage.clear();
            assertEquals(roster.ranked() ? 3 : 0, accounting.leaderboard().size());
            assertEquals(roster.ranked(), Files.exists(directory.resolve(DoudizhuStatsData.FILE + ".dat")));
            assertFalse(Files.exists(directory.resolve(DoudizhuStatsData.FILE + "_pending.dat")));
        }
    }

    @Test
    public void clearBeforeLastMoveNeverCreatesAnEntry() throws Exception {
        var directory = temp.newFolder().toPath();
        var accounting = open(directory);
        var storage = new TableMatchStorage(Doudizhu.GAME.id());
        storage.start(UUID.randomUUID(), MEMBERS, NAMES, 20, () -> {}, () -> {});
        var session = storage.latestSession(DoudizhuSession.class).orElseThrow();
        session.whenResultReady(accounting::settle);
        assertTrue(DoudizhuAccounting.freeze(session).isEmpty());
        accounting.settle(session);
        storage.clear();
        assertTrue(storage.latestSession(DoudizhuSession.class).isEmpty());
        assertTrue(accounting.leaderboard().isEmpty());
        assertFalse(Files.exists(directory.resolve(DoudizhuStatsData.FILE + ".dat")));
    }

    @Test
    public void realDisconnectThroughLastMoveCreditsOnlyFinalBindingsOnceInRankedGames() throws Exception {
        var mixed = new ComputerRoster(Map.of(9, ComputerAppearance.WOLF));
        for (var roster : List.of(ComputerRoster.EMPTY, mixed)) {
            var dir = temp.newFolder().toPath();
            var now = new AtomicLong();
            var table = UUID.randomUUID();
            var storage = new TableMatchStorage(Doudizhu.GAME.id());
            storage.start(table, MEMBERS, NAMES, roster, 20, () -> {}, () -> {});
            var start = new CompoundTag();
            storage.save(start);
            storage.load(table, start, now::get, () -> {}, () -> {});
            var session = storage.latestSession(DoudizhuSession.class).orElseThrow();
            for (var member : MEMBERS) {
                if (!roster.isComputer(member.seatId())) assertTrue(session.updatePresence(member.playerId(), Presence.SEATED));
            }
            session.whenResultReady(open(dir)::settle);
            assertTrue(session.updatePresence(A, Presence.OFFLINE));
            now.addAndGet(5_000);
            session.serverTick();
            assertTrue(session.isManaged(130));
            assertTrue(session.takeOverSeat(130, D, "Dana", true));
            if (roster.ranked()) assertTrue(session.yieldSeat(B));
            assertTrue(session.updatePresence(C, Presence.OFFLINE));
            now.addAndGet(5_000);
            session.serverTick();
            assertTrue(session.isManaged(2));
            assertEquals(roster, session.computers());
            var round = session.round();
            for (int i = 0; i < 2_000 && round.phase() != Phase.FINISH; i++) {
                now.addAndGet(Math.min(round.remainingMillis(), 3_000));
                session.serverTick();
            }
            assertEquals(Phase.FINISH, round.phase());
            var board = open(dir).leaderboard();
            if (roster.ranked()) {
                var points = round.settlement().orElseThrow().points();
                var credited = Map.of(D, points.get(130), C, points.get(2));
                assertEquals(credited, DoudizhuAccounting.freeze(session).orElseThrow().results());
                assertEquals(2, board.size());
                for (var entry : board) {
                    assertEquals(1, entry.games());
                    assertEquals(credited.get(entry.player()).longValue(), entry.points());
                }
            } else {
                assertTrue(DoudizhuAccounting.freeze(session).isEmpty());
                assertTrue(board.isEmpty());
            }
            var end = new CompoundTag();
            storage.save(end);
            storage.load(table, end, now::get, () -> {}, () -> {});
            var restored = storage.latestSession(DoudizhuSession.class).orElseThrow();
            assertEquals(roster, restored.computers());
            assertEquals(session.roundId(), restored.roundId());
            restored.whenResultReady(open(dir)::settle);
            open(dir).settle(session);
            assertEquals(board, open(dir).leaderboard());
            assertEquals(roster.ranked(), Files.exists(dir.resolve(DoudizhuStatsData.FILE + ".dat")));
        }
    }

    @Test
    public void restoredLastMovePostsOnlyToReplacementAndOfflineOwnerEvenIfTableIsRemoved() throws Exception {
        var dir = temp.newFolder().toPath();
        var session = DoudizhuSession.start(UUID.randomUUID(), MEMBERS, NAMES, 20, () -> {}, () -> {});
        assertTrue(session.yieldSeat(A));
        assertTrue(session.takeOverSeat(130, D, "Dana", false));
        assertTrue(session.yieldSeat(B));
        assertTrue(session.updatePresence(C, Presence.OFFLINE));
        var round = session.round();
        for (int i = 0; i < 500 && round.phase() != Phase.FINISH; i++) round.advance(round.remainingMillis());
        assertEquals(Phase.FINISH, round.phase());
        var points = round.settlement().orElseThrow().points();
        var record = DoudizhuAccounting.freeze(session).orElseThrow();
        assertEquals(session.roundId(), record.settlementId());
        assertEquals(Map.of(D, points.get(130), C, points.get(2)), record.results());

        var saved = DoudizhuNbt.write(session);
        var table = new TableMatchStorage(Doudizhu.GAME.id());
        var tag = new CompoundTag();
        tag.put(TableMatchStorage.KEY_MATCH_SNAPSHOT, saved);
        table.load(session.tableId(), tag, () -> {}, () -> {});
        var restored = table.latestSession(DoudizhuSession.class).orElseThrow();
        assertTrue(restored.paused());
        restored.whenResultReady(open(dir)::settle);
        table.clear();
        var board = open(dir).leaderboard();
        assertEquals(2, board.size());
        for (var entry : board) {
            assertEquals(Map.of(D, "Dana", C, "Carol").get(entry.player()), entry.name());
            assertEquals(record.results().get(entry.player()).longValue(), entry.points());
            assertEquals(1, entry.games());
        }
        round.advance(round.remainingMillis());
        assertTrue(session.isSettled());
        assertEquals(record, DoudizhuAccounting.freeze(session).orElseThrow());
        open(dir).settle(session);
        assertEquals(board, open(dir).leaderboard());
    }

    @Test
    public void restartsKeepSignedPointsAndRejectConflictingReplaysAcrossWorlds() throws Exception {
        var dir = temp.newFolder().toPath();
        open(dir).submit(FIRST, NAMES);
        var again = open(dir);
        again.submit(FIRST, Map.of(A, "Old"));
        again.submit(new MatchRecord<>(FIRST.gameId(), FIRST.settlementId(), Map.of(A, 48, B, -32, C, -16)), NAMES);
        again.submit(new MatchRecord<>(FIRST.gameId(), new UUID(1, 2), Map.of(A, 2, B, -1, C, -1)), NAMES);
        assertEquals(List.of(new Entry(1, B, "Bob", 2, 1, 31),
                new Entry(2, C, "Carol", 2, 1, 15), new Entry(3, A, "Alice", 2, 1, -46)), open(dir).leaderboard());
        assertTrue(open(temp.newFolder().toPath()).leaderboard().isEmpty());
    }

    @Test
    public void malformedDataIsRejectedBeforeUse() {
        var data = DoudizhuStatsData.empty();
        data.submit(FIRST, NAMES);
        var tag = data.save(new CompoundTag());
        tag.putInt("Version", 2);
        assertThrows(IllegalArgumentException.class, () -> DoudizhuStatsData.load(tag));
        tag.putInt("Version", 1);
        tag.putString("Game", "color_cards");
        assertThrows(IllegalArgumentException.class, () -> DoudizhuStatsData.load(tag));
        tag.putString("Game", FIRST.gameId().value());
        var players = tag.getCompound("Players").getCompound(A.toString());
        players.putLong("Points", -47);
        assertThrows(IllegalArgumentException.class, () -> DoudizhuStatsData.load(tag));
        var round = tag.getCompound("Rounds").getCompound(FIRST.settlementId().toString());
        round.putInt(A.toString(), -47);
        assertThrows(IllegalArgumentException.class, () -> DoudizhuStatsData.load(tag));
        round.putLong(A.toString(), -48);
        players.putLong("Points", -48);
        assertThrows(IllegalArgumentException.class, () -> DoudizhuStatsData.load(tag));
    }

    @Test
    public void unreadableLedgerIsPreservedAndReplayAfterRepairIsIdempotent() throws Exception {
        var dir = temp.newFolder().toPath();
        var file = dir.resolve(DoudizhuStatsData.FILE + ".dat");
        var pending = dir.resolve(DoudizhuStatsData.FILE + "_pending.dat");
        var bad = new byte[] {1, 2, 3};
        Files.write(file, bad);
        var accounting = open(dir);
        accounting.submit(FIRST, NAMES);
        accounting.submit(FIRST, Map.of(A, "Old"));
        accounting.retryPending();
        assertThrows(IllegalStateException.class, accounting::leaderboard);
        assertArrayEquals(bad, Files.readAllBytes(file));
        var backup = Files.readAllBytes(pending);
        Files.delete(file);
        open(dir).retryPending();
        assertFalse(Files.exists(pending));
        // 模拟写入主账之后、删除待补记录之前中断。
        Files.write(pending, backup);
        open(dir).retryPending();
        assertFalse(Files.exists(pending));
        assertEquals(new Entry(3, A, "Alice", 1, 0, -48), open(dir).leaderboard().get(2));
    }

    @Test
    public void failedAtomicMoveKeepsDataDirtyAndQueuesARecoverableCopy() throws Exception {
        var dir = temp.newFolder().toPath();
        var file = dir.resolve(DoudizhuStatsData.FILE + ".dat");
        var storage = new DimensionDataStorage(dir.toFile(), SAME_VERSION);
        var data = DoudizhuStatsData.get(storage, dir);
        Files.createDirectory(file);
        new DoudizhuAccounting(storage, dir).submit(FIRST, NAMES);
        assertTrue(data.isDirty());
        assertTrue(Files.isDirectory(file));
        Files.delete(file);
        open(dir).retryPending();
        assertEquals(data.leaderboard(), open(dir).leaderboard());
    }
}
