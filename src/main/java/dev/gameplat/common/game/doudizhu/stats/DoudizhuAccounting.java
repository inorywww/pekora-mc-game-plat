package dev.gameplat.common.game.doudizhu.stats;

import com.mojang.logging.LogUtils;
import dev.gameplat.common.game.doudizhu.session.DoudizhuSession;
import dev.gameplat.engine.games.doudizhu.Doudizhu;
import dev.gameplat.engine.games.doudizhu.stats.DoudizhuLeaderboard;
import dev.gameplat.engine.stats.MatchLedger.Status;
import dev.gameplat.engine.stats.MatchRecord;
import net.minecraft.nbt.NbtIo;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.storage.DimensionDataStorage;
import net.minecraft.world.level.storage.LevelResource;
import org.slf4j.Logger;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/** 每个世界的所有维度共用主世界的斗地主账本。 */
public final class DoudizhuAccounting {
    private static final Logger LOGGER = LogUtils.getLogger();
    private final DimensionDataStorage storage;
    private final Path directory;
    private final Path pending;

    public static DoudizhuAccounting forServer(MinecraftServer server) {
        return new DoudizhuAccounting(server.overworld().getDataStorage(),
                server.getWorldPath(LevelResource.ROOT).resolve("data"));
    }

    DoudizhuAccounting(DimensionDataStorage storage, Path directory) {
        this.storage = storage;
        this.directory = directory;
        pending = directory.resolve(DoudizhuStatsData.FILE + "_pending.dat");
    }

    public List<DoudizhuLeaderboard.Entry> leaderboard() {
        return DoudizhuStatsData.get(storage, directory).leaderboard();
    }

    // 一局只结算一次，重发不换局 ID。离线仍保留操作者，空席不能追溯旧绑定。
    public static Optional<MatchRecord<Integer>> freeze(DoudizhuSession session) {
        // 末手和重载都可能触发冻结，统一按开局阵容过滤。
        if (!session.computers().ranked()) return Optional.empty();
        return session.round().settlement().map(result -> {
            var points = new HashMap<UUID, Integer>();
            result.points().forEach((seat, change) ->
                    session.operator(seat).ifPresent(player -> points.put(player, change)));
            return new MatchRecord<>(Doudizhu.GAME.id(), session.roundId(), points);
        }).filter(record -> !record.results().isEmpty());
    }

    public void settle(DoudizhuSession session) {
        freeze(session).ifPresent(record -> submit(record, session.bindings().names()));
    }

    void submit(MatchRecord<Integer> record, Map<UUID, String> names) {
        try {
            var data = DoudizhuStatsData.get(storage, directory);
            var status = data.submit(record, names);
            check(status, record.settlementId());
            // 主账仍脏时，也不能把被拒的冲突结果带入待补队列。
            if (status == Status.CONFLICT) return;
            // 末手后允许立即拆桌，先单独落盘，不等待下一次世界保存。
            if (persist(data)) return;
        } catch (RuntimeException ex) {
            LOGGER.error("Cannot post doudizhu settlement {}, trying pending file", record.settlementId(), ex);
        }
        try {
            var queue = Files.notExists(pending) ? DoudizhuStatsData.empty() : readPending();
            check(queue.submit(record, names), record.settlementId());
            queue.save(pending.toFile());
            if (queue.isDirty()) LOGGER.error("Unwritten doudizhu settlement {}", record.settlementId());
        } catch (IOException | RuntimeException failure) {
            LOGGER.error("Cannot preserve pending doudizhu settlement {}", record.settlementId(), failure);
        }
    }

    private DoudizhuStatsData readPending() throws IOException {
        return DoudizhuStatsData.load(NbtIo.readCompressed(pending.toFile()).getCompound("data"));
    }

    public void retryPending() {
        try {
            if (Files.notExists(pending)) return;
            var queue = readPending();
            var data = DoudizhuStatsData.get(storage, directory);
            var names = queue.names();
            queue.recorded().forEach((id, results) ->
                    check(data.submit(new MatchRecord<>(Doudizhu.GAME.id(), id, results), names), id));
            // 此处中断也可按局 ID 重试，只有主账已保存才移除待补记录。
            if (persist(data)) Files.delete(pending);
        } catch (IOException | RuntimeException ex) {
            LOGGER.error("Cannot recover pending doudizhu stats {}", pending, ex);
        }
    }

    private boolean persist(DoudizhuStatsData data) {
        data.save(directory.resolve(DoudizhuStatsData.FILE + ".dat").toFile());
        return !data.isDirty();
    }

    private static void check(Status status, UUID id) {
        if (status == Status.CONFLICT) LOGGER.error("Conflicting doudizhu settlement {}, keeping first result", id);
    }
}
