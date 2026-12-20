package dev.gameplat.common.game.colorcards.stats;

import com.mojang.datafixers.DSL;
import com.mojang.datafixers.DataFixer;
import com.mojang.datafixers.schemas.Schema;
import com.mojang.serialization.Dynamic;
import dev.gameplat.engine.games.colorcards.rules.ColorCards;
import dev.gameplat.engine.games.colorcards.stats.ColorCardsStats;
import dev.gameplat.engine.games.colorcards.view.Settlement.Outcome;
import dev.gameplat.engine.stats.MatchRecord;
import net.minecraft.SharedConstants;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.storage.DimensionDataStorage;
import org.junit.BeforeClass;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import java.io.File;
import java.nio.file.Files;
import java.util.Map;
import java.util.UUID;

import static dev.gameplat.engine.games.colorcards.view.Settlement.Outcome.*;
import static dev.gameplat.engine.stats.MatchLedger.Status.*;
import static org.junit.Assert.*;

public class ColorCardsStatsDataTest {
    // 测试只读取本次写出的同版本文件，不启动完整的 MC 数据迁移器。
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

    @Rule public TemporaryFolder temp = new TemporaryFolder();
    private static final UUID A = new UUID(0, 1);
    private static final UUID B = new UUID(0, 2);
    private static final MatchRecord<Outcome> ROUND = new MatchRecord<>(ColorCards.GAME.id(),
            new UUID(1, 1), Map.of(A, WIN, B, LOSS));

    @BeforeClass
    public static void version() {
        SharedConstants.tryDetectVersion();
    }

    private static ColorCardsStatsData read(File dir) {
        return ColorCardsStatsData.get(new DimensionDataStorage(dir, SAME_VERSION), dir.toPath());
    }

    @Test
    public void worldFileSurvivesReloadAndDoesNotLeakToAnotherWorld() throws Exception {
        File dir = temp.newFolder();
        var storage = new DimensionDataStorage(dir, SAME_VERSION);
        var data = ColorCardsStatsData.get(storage, dir.toPath());
        assertSame(data, ColorCardsStatsData.get(storage, dir.toPath()));
        assertEquals(APPLIED, data.submit(ROUND, Map.of(A, "甲")));
        assertTrue(data.isDirty());
        storage.save();
        assertFalse(data.isDirty());
        var restored = read(dir);
        assertEquals(data.totals(), restored.totals());
        assertEquals(Map.of(A, "甲"), restored.names());
        var board = restored.leaderboard(B, 1);
        assertEquals("甲", board.entries().get(0).name());
        assertEquals(2, board.personalRank().orElseThrow());
        assertEquals(1, board.personal().losses());
        assertEquals(DUPLICATE, restored.submit(ROUND, Map.of()));
        assertEquals(CONFLICT, restored.submit(new MatchRecord<>(ROUND.gameId(), ROUND.settlementId(),
                Map.of(A, LOSS, B, WIN)), Map.of()));
        assertFalse(restored.isDirty());
        assertEquals(data.totals(), read(dir).totals());
        assertTrue(read(temp.newFolder()).totals().isEmpty());
    }

    @Test
    public void repeatedNbtRoundTripsAllowFurtherMatches() {
        var data = ColorCardsStatsData.empty();
        data.submit(ROUND, Map.of(A, "甲"));
        var restored = ColorCardsStatsData.load(data.save(new CompoundTag()));
        restored.submit(new MatchRecord<>(ROUND.gameId(), new UUID(1, 2), Map.of(A, DRAW, B, DRAW)), Map.of());
        var again = ColorCardsStatsData.load(restored.save(new CompoundTag()));
        assertEquals(new ColorCardsStats(1, 0, 1), again.totals().get(A));
        assertEquals(DUPLICATE, again.submit(ROUND, Map.of()));
    }

    @Test
    public void rejectsUnknownVersionWrongTypesAndInconsistentTotals() {
        var data = ColorCardsStatsData.empty();
        data.submit(ROUND, Map.of());
        var tag = data.save(new CompoundTag());
        tag.putInt("Version", 99);
        assertThrows(IllegalArgumentException.class, () -> ColorCardsStatsData.load(tag));
        tag.putInt("Version", 1);
        tag.getCompound("Players").getCompound(A.toString()).putLong("Wins", 2);
        assertThrows(IllegalArgumentException.class, () -> ColorCardsStatsData.load(tag));
        tag.putString("Rounds", "bad");
        assertThrows(IllegalArgumentException.class, () -> ColorCardsStatsData.load(tag));
    }

    @Test
    public void repeatedStalematePostsOneDrawEach() throws Exception {
        var dir = temp.newFolder();
        var storage = new DimensionDataStorage(dir, SAME_VERSION);
        var accounting = new ColorCardsAccounting(storage, dir.toPath());
        var draw = new MatchRecord<>(ROUND.gameId(), ROUND.settlementId(), Map.of(A, DRAW, B, DRAW));
        accounting.submit(draw, Map.of());
        accounting.submit(draw, Map.of());
        storage.save();
        var stats = read(dir).totals();
        assertEquals(new ColorCardsStats(0, 0, 1), stats.get(A));
        assertEquals(stats.get(A), stats.get(B));
    }

    @Test
    public void failedWriteStaysDirtyAndCanRetry() throws Exception {
        var data = ColorCardsStatsData.empty();
        data.submit(ROUND, Map.of());
        File dir = temp.newFolder();
        File target = new File(dir, ColorCardsStatsData.FILE + ".dat");
        assertTrue(target.mkdir());
        data.save(target);
        assertTrue(data.isDirty());
        Files.delete(target.toPath());
        data.save(target);
        assertFalse(data.isDirty());
        assertEquals(data.totals(), read(dir).totals());
    }

    @Test
    public void protectedLedgerQueuesResultsAndReplaysOnceAfterRepair() throws Exception {
        File dir = temp.newFolder();
        var file = dir.toPath().resolve(ColorCardsStatsData.FILE + ".dat");
        var pending = dir.toPath().resolve(ColorCardsStatsData.FILE + "_pending.dat");
        byte[] bad = {1, 2, 3};
        Files.write(file, bad);
        var accounting = new ColorCardsAccounting(new DimensionDataStorage(dir, SAME_VERSION), dir.toPath());
        accounting.submit(ROUND, Map.of(A, "Alice"));
        accounting.submit(ROUND, Map.of(A, "Old"));
        assertArrayEquals(bad, Files.readAllBytes(file));
        var backup = Files.readAllBytes(pending);
        Files.delete(file);
        new ColorCardsAccounting(new DimensionDataStorage(dir, SAME_VERSION), dir.toPath()).retryPending();
        assertFalse(Files.exists(pending));
        // 模拟已写入主账本但尚未删除待补记录时重启。
        Files.write(pending, backup);
        new ColorCardsAccounting(new DimensionDataStorage(dir, SAME_VERSION), dir.toPath()).retryPending();
        var restored = read(dir);
        assertEquals(1, restored.totals().get(A).wins());
        assertEquals("Alice", restored.names().get(A));
        assertFalse(Files.exists(pending));
    }

    @Test
    public void unreadableFileIsNotReplacedByEmptyStats() throws Exception {
        File dir = temp.newFolder();
        var storage = new DimensionDataStorage(dir, SAME_VERSION);
        ColorCardsStatsData.get(storage, dir.toPath()).submit(ROUND, Map.of());
        storage.save();
        var path = dir.listFiles()[0].toPath();
        byte[] broken = {1, 2, 3};
        Files.write(path, broken);
        var reopened = new DimensionDataStorage(dir, SAME_VERSION);
        assertThrows(IllegalStateException.class, () -> ColorCardsStatsData.get(reopened, dir.toPath()));
        reopened.save();
        assertArrayEquals(broken, Files.readAllBytes(path));
    }
}
