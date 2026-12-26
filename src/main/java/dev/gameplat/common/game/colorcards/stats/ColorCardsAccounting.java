package dev.gameplat.common.game.colorcards.stats;

import com.mojang.logging.LogUtils;
import dev.gameplat.common.game.colorcards.session.ColorCardsSession;
import dev.gameplat.engine.games.colorcards.rules.ColorCards;
import dev.gameplat.engine.games.colorcards.view.Settlement.Outcome;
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
import java.util.Map;
import java.util.UUID;

/** 主账本拒载时单独存放已冻结的结果，修复原文件并重启后补记。 */
public final class ColorCardsAccounting {
    private static final Logger LOGGER = LogUtils.getLogger();
    private final DimensionDataStorage storage;
    private final Path directory;
    private final Path pending;

    public static ColorCardsAccounting forServer(MinecraftServer server) {
        return new ColorCardsAccounting(server.overworld().getDataStorage(),
                server.getWorldPath(LevelResource.ROOT).resolve("data"));
    }

    ColorCardsAccounting(DimensionDataStorage storage, Path directory) {
        this.storage = storage;
        this.directory = directory;
        pending = directory.resolve(ColorCardsStatsData.FILE + "_pending.dat");
    }

    public void settle(ColorCardsSession session) {
        // 混合局只显示本局结果，既不触碰主账本，也不进入待补队列。
        if (!session.computers().ranked()) return;
        session.view(null).settlement().ifPresent(result -> submit(result.toMatchRecord(), session.playerNames()));
    }

    void submit(MatchRecord<Outcome> record, Map<UUID, String> names) {
        try {
            var data = ColorCardsStatsData.get(storage, directory);
            check(data.submit(record, names), record.settlementId());
        } catch (RuntimeException ex) {
            LOGGER.error("Cannot post settlement {}, trying pending file", record.settlementId(), ex);
            try {
                var queue = Files.notExists(pending) ? ColorCardsStatsData.empty() : readPending();
                check(queue.submit(record, names), record.settlementId());
                queue.save(pending.toFile());
                if (queue.isDirty()) LOGGER.error("Unwritten settlement {}", record.settlementId());
            } catch (IOException | RuntimeException failure) {
                LOGGER.error("Cannot preserve pending settlement {}", record.settlementId(), failure);
            }
        }
    }

    private ColorCardsStatsData readPending() throws IOException {
        return ColorCardsStatsData.load(NbtIo.readCompressed(pending.toFile()).getCompound("data"));
    }

    public void retryPending() {
        try {
            if (Files.notExists(pending)) return;
            var queue = readPending();
            var data = ColorCardsStatsData.get(storage, directory);
            var names = queue.names();
            queue.recorded().forEach((id, results) ->
                    check(data.submit(new MatchRecord<>(ColorCards.GAME.id(), id, results), names), id));
            // 主账本落盘后才能删除待补记录。两步之间中断时由结算 ID 去重。
            data.save(directory.resolve(ColorCardsStatsData.FILE + ".dat").toFile());
            if (!data.isDirty()) Files.delete(pending);
        } catch (IOException | RuntimeException ex) {
            LOGGER.error("Cannot recover pending stats {}", pending, ex);
        }
    }

    private static void check(Status status, UUID id) {
        if (status == Status.CONFLICT) LOGGER.error("Conflicting settlement {}, keeping first result", id);
    }
}
