package dev.gameplat.common.game.texasholdem.stats;

import com.mojang.logging.LogUtils;
import dev.gameplat.common.game.texasholdem.session.HoldemSession;
import dev.gameplat.engine.games.texasholdem.TexasHoldem;
import dev.gameplat.engine.games.texasholdem.stats.HoldemLeaderboard;
import dev.gameplat.engine.games.texasholdem.stats.HoldemStats;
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

/** 主世界的德州账本覆盖该世界全部维度和桌子，拆桌不会移除已经确认的成绩。 */
public final class HoldemAccounting {
    private static final Logger LOGGER = LogUtils.getLogger();
    private final DimensionDataStorage storage;
    private final Path directory;
    private final Path pending;

    public static HoldemAccounting forServer(MinecraftServer server) {
        return new HoldemAccounting(server.overworld().getDataStorage(),
                server.getWorldPath(LevelResource.ROOT).resolve("data"));
    }

    HoldemAccounting(DimensionDataStorage storage, Path directory) {
        this.storage = storage;
        this.directory = directory;
        pending = directory.resolve(HoldemStatsData.FILE + "_pending.dat");
    }

    public List<HoldemLeaderboard.Entry> leaderboard() {
        return HoldemStatsData.get(storage, directory).leaderboard();
    }

    /** 桌心可能在启动补记事件之前加载。账本不可读时不能把未知状态当作未结算。 */
    public boolean recorded(UUID roundId) {
        if (!Files.notExists(pending) && readPending().recorded().containsKey(roundId)) return true;
        return HoldemStatsData.get(storage, directory).recorded().containsKey(roundId);
    }

    public static Optional<MatchRecord<Integer>> freeze(HoldemSession session) {
        if (!session.computers().ranked()) return Optional.empty();
        return session.match().finalScore().map(score -> {
            var results = new HashMap<UUID, Integer>();
            // 断线托管只改变动作来源，终局归属按开场的原玩家绑定。
            for (var member : session.members()) {
                results.put(member.playerId(), score.net().get(member.seatId()));
            }
            return new MatchRecord<>(TexasHoldem.GAME.id(), session.roundId(), results);
        });
    }

    public void settle(HoldemSession session) {
        freeze(session).ifPresent(record -> submit(record, session.names()));
    }

    void submit(MatchRecord<Integer> record, Map<UUID, String> names) {
        HoldemStats.validate(record);
        UUID id = record.settlementId();
        // 重载的桌子可能早于补记事件送来同一场。不能让冲突的第二份结果抢先入主账。
        HoldemStatsData queue = null;
        try {
            queue = Files.notExists(pending) ? HoldemStatsData.empty() : readPending();
            if (queue.recorded().containsKey(id)) {
                check(queue.submit(record, names), id);
                return;
            }
        } catch (IllegalStateException failure) {
            // 待补文件损坏不能中断正在进行的末手，仍尝试主账并保留损坏原件。
            LOGGER.error("Cannot check pending Holdem settlement {}, trying primary ledger", id, failure);
        }
        try {
            var data = HoldemStatsData.get(storage, directory);
            var status = data.submit(record, names);
            check(status, id);
            if (status == Status.CONFLICT || persist(data)) return;
        } catch (RuntimeException ex) {
            LOGGER.error("Cannot post Holdem settlement {}, trying pending file", id, ex);
        }
        if (queue == null) {
            LOGGER.error("Unwritten Holdem settlement {}, preserving unreadable pending file", id);
            return;
        }
        queue.submit(record, names);
        queue.save(pending.toFile());
        if (queue.isDirty()) LOGGER.error("Unwritten Holdem settlement {}", id);
    }

    private HoldemStatsData readPending() {
        try {
            return HoldemStatsData.load(NbtIo.readCompressed(pending.toFile()).getCompound("data"));
        } catch (IOException | RuntimeException ex) {
            throw new IllegalStateException("Cannot read pending Holdem settlements " + pending, ex);
        }
    }

    public void retryPending() {
        if (Files.notExists(pending)) return;
        try {
            var queue = readPending();
            var data = HoldemStatsData.get(storage, directory);
            var names = queue.names();
            queue.recorded().forEach((id, results) ->
                    check(data.submit(new MatchRecord<>(TexasHoldem.GAME.id(), id, results), names), id));
            // 主账已落盘但仍留有待补文件时，下一次启动依靠原结算 ID 去重。
            if (persist(data)) Files.delete(pending);
        } catch (IOException | RuntimeException ex) {
            LOGGER.error("Cannot recover pending Holdem stats {}", pending, ex);
        }
    }

    private boolean persist(HoldemStatsData data) {
        data.save(directory.resolve(HoldemStatsData.FILE + ".dat").toFile());
        return !data.isDirty();
    }

    private static void check(Status status, UUID id) {
        if (status == Status.CONFLICT) LOGGER.error("Conflicting Holdem settlement {}, keeping first result", id);
    }
}
