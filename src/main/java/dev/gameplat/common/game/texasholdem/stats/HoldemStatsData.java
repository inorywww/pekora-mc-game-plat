package dev.gameplat.common.game.texasholdem.stats;

import dev.gameplat.common.game.AtomicStatsData;
import dev.gameplat.engine.games.texasholdem.TexasHoldem;
import dev.gameplat.engine.games.texasholdem.stats.HoldemLeaderboard;
import dev.gameplat.engine.games.texasholdem.stats.HoldemStats;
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

final class HoldemStatsData extends AtomicStatsData {
    static final String FILE = GamePlat.MOD_ID + "_" + TexasHoldem.GAME.id().value() + "_stats";
    private final MatchLedger<Integer, HoldemStats> ledger;

    private HoldemStatsData(MatchLedger<Integer, HoldemStats> ledger) {
        this.ledger = ledger;
    }

    static HoldemStatsData get(DimensionDataStorage storage, Path directory) {
        return storage.computeIfAbsent(HoldemStatsData::load, () -> {
            // 原版将读取异常也视为缺失。只允许确实没有主账的世界创建空账。
            var file = directory.resolve(FILE + ".dat");
            if (!Files.notExists(file)) throw new IllegalStateException("Cannot read Holdem stats " + file);
            return empty();
        }, FILE);
    }

    static HoldemStatsData empty() {
        return new HoldemStatsData(HoldemStats.newLedger());
    }

    static HoldemStatsData load(CompoundTag root) {
        return new HoldemStatsData(HoldemStatsNbt.read(root));
    }

    MatchLedger.Status submit(MatchRecord<Integer> record, Map<UUID, String> names) {
        HoldemStats.validate(record);
        var status = ledger.submit(record, names);
        if (status == MatchLedger.Status.APPLIED) setDirty();
        return status;
    }

    List<HoldemLeaderboard.Entry> leaderboard() {
        return HoldemLeaderboard.query(ledger.totals(), ledger.names());
    }

    Map<UUID, Map<UUID, Integer>> recorded() { return ledger.recorded(); }
    Map<UUID, String> names() { return ledger.names(); }

    @Override
    public CompoundTag save(CompoundTag tag) {
        return tag.merge(HoldemStatsNbt.write(ledger));
    }
}
