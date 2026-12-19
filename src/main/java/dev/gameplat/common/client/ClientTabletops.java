package dev.gameplat.common.client;

import dev.gameplat.common.game.colorcards.ColorCardsTabletop;
import dev.gameplat.common.game.colorcards.network.TabletopUpdate;
import net.minecraft.core.BlockPos;
import net.minecraft.network.Connection;
import net.minecraft.resources.ResourceLocation;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

/** 仅客户端主线程访问。世界渲染按桌心查询，不依赖个人面板的开合或当前观看的桌子。 */
public final class ClientTabletops {
    private record Location(ResourceLocation dimension, BlockPos center) {}

    private static final Map<Location, ColorCardsTabletop> TABLES = new HashMap<>();
    private static Connection connection;
    private static long lastSequence;

    private ClientTabletops() {}

    public static Optional<ColorCardsTabletop> at(ResourceLocation dimension, BlockPos center) {
        return Optional.ofNullable(TABLES.get(new Location(dimension, center)));
    }

    public static void connect(Connection next) {
        disconnect();
        connection = next;
    }

    public static void receive(Connection source, ResourceLocation currentDimension, TabletopUpdate update) {
        // 所有桌子共用同一条有序下行通道。移除后也保留序号，防止旧包复活桌面。
        if (connection == null || source != connection || update.sequence() <= lastSequence) return;
        lastSequence = update.sequence();
        var key = update.key();
        if (!key.dimension().equals(currentDimension)) return;
        var location = new Location(key.dimension(), key.center());
        if (update.tabletop().isPresent()) {
            // TabletopUpdate 构造时已核对快照与包头的桌 ID 和局 ID。
            TABLES.put(location, update.tabletop().get());
        } else {
            var current = TABLES.get(location);
            if (current != null && current.tableId().equals(key.tableId())
                    && current.roundId().equals(key.roundId())) {
                TABLES.remove(location);
            }
        }
    }

    public static void unload(ResourceLocation dimension) {
        // 换维度不换连接，服务端的序号仍在递增。
        TABLES.keySet().removeIf(location -> location.dimension().equals(dimension));
    }

    public static void disconnect() {
        TABLES.clear();
        connection = null;
        lastSequence = 0;
    }
}
