package dev.gameplat.common.game.colorcards.stats;

import dev.gameplat.common.game.AtomicStatsData;
import dev.gameplat.engine.games.colorcards.rules.ColorCards;
import dev.gameplat.engine.games.colorcards.stats.ColorCardsLeaderboard;
import dev.gameplat.engine.games.colorcards.stats.ColorCardsStats;
import dev.gameplat.engine.games.colorcards.view.Settlement.Outcome;
import dev.gameplat.engine.stats.MatchLedger;
import dev.gameplat.engine.stats.MatchRecord;
import dev.gameplat.forge.GamePlat;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.storage.DimensionDataStorage;
import net.minecraft.world.level.storage.LevelResource;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.UUID;

/** 每个世界一份，所有维度的四色牌桌共享。 */
public final class ColorCardsStatsData extends AtomicStatsData {
    static final String FILE = GamePlat.MOD_ID + "_" + ColorCards.GAME.id().value() + "_stats";
    private final MatchLedger<Outcome, ColorCardsStats> ledger;

    private ColorCardsStatsData(MatchLedger<Outcome, ColorCardsStats> ledger) {
        this.ledger = ledger;
    }

    public static ColorCardsStatsData get(ServerLevel level) {
        var server = level.getServer();
        return get(server.overworld().getDataStorage(), server.getWorldPath(LevelResource.ROOT).resolve("data"));
    }

    static ColorCardsStatsData get(DimensionDataStorage storage, Path directory) {
        return storage.computeIfAbsent(ColorCardsStatsData::load, () -> {
            // 原版读取失败时也可能走新建分支，只有确认文件不存在才能开空账本。
            var file = directory.resolve(FILE + ".dat");
            if (!Files.notExists(file)) throw new IllegalStateException("Cannot read existing stats " + file);
            return empty();
        }, FILE);
    }

    static ColorCardsStatsData empty() {
        return new ColorCardsStatsData(ColorCardsStats.newLedger());
    }

    static ColorCardsStatsData load(CompoundTag tag) {
        return new ColorCardsStatsData(ColorCardsStatsNbt.read(tag));
    }

    public MatchLedger.Status submit(MatchRecord<Outcome> record, Map<UUID, String> names) {
        var status = ledger.submit(record, names);
        if (status == MatchLedger.Status.APPLIED) setDirty();
        return status;
    }

    public ColorCardsLeaderboard leaderboard(UUID viewer, int limit) {
        return ColorCardsLeaderboard.query(totals(), names(), viewer, limit);
    }
    public Map<UUID, ColorCardsStats> totals() {
        return ledger.totals();
    }

    public Map<UUID, String> names() {
        return ledger.names();
    }

    Map<UUID, Map<UUID, Outcome>> recorded() {
        return ledger.recorded();
    }

    @Override
    public CompoundTag save(CompoundTag tag) {
        return tag.merge(ColorCardsStatsNbt.write(ledger));
    }
}
