package dev.gameplat.common.game.doudizhu.stats;

import dev.gameplat.common.game.AtomicStatsData;
import dev.gameplat.engine.games.doudizhu.Doudizhu;
import dev.gameplat.engine.games.doudizhu.stats.DoudizhuLeaderboard;
import dev.gameplat.engine.games.doudizhu.stats.DoudizhuStats;
import dev.gameplat.engine.stats.MatchLedger;
import dev.gameplat.engine.stats.MatchRecord;
import dev.gameplat.forge.GamePlat;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.storage.DimensionDataStorage;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.UUID;

final class DoudizhuStatsData extends AtomicStatsData {
    static final String FILE = GamePlat.MOD_ID + "_" + Doudizhu.GAME.id().value() + "_stats";
    private final MatchLedger<Integer, DoudizhuStats> ledger;

    private DoudizhuStatsData(MatchLedger<Integer, DoudizhuStats> ledger) {
        this.ledger = ledger;
    }

    static DoudizhuStatsData get(DimensionDataStorage storage, Path directory) {
        return storage.computeIfAbsent(DoudizhuStatsData::load, () -> {
            // 原版把载入异常也转为缺失，不能用空账覆盖已有文件。
            var file = directory.resolve(FILE + ".dat");
            if (!Files.notExists(file)) throw new IllegalStateException("Cannot read existing stats " + file);
            return empty();
        }, FILE);
    }

    static DoudizhuStatsData empty() {
        return new DoudizhuStatsData(DoudizhuStats.newLedger());
    }

    static DoudizhuStatsData load(CompoundTag root) {
        return new DoudizhuStatsData(DoudizhuStatsNbt.read(root));
    }

    MatchLedger.Status submit(MatchRecord<Integer> record, Map<UUID, String> names) {
        var status = ledger.submit(record, names);
        if (status == MatchLedger.Status.APPLIED) setDirty();
        return status;
    }

    List<DoudizhuLeaderboard.Entry> leaderboard() {
        return DoudizhuLeaderboard.query(ledger.totals(), ledger.names());
    }

    Map<UUID, Map<UUID, Integer>> recorded() { return ledger.recorded(); }
    Map<UUID, String> names() { return ledger.names(); }

    @Override
    public CompoundTag save(CompoundTag tag) {
        return tag.merge(DoudizhuStatsNbt.write(ledger));
    }
}
