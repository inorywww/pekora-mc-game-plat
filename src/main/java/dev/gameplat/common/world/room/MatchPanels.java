package dev.gameplat.common.world.room;

import dev.gameplat.common.game.colorcards.network.update.ColorCardsUpdate.Panel;
import dev.gameplat.common.game.colorcards.view.ColorCardsSnapshot;
import dev.gameplat.common.world.table.TableBlockEntity;
import net.minecraft.server.level.ServerPlayer;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.WeakHashMap;

/** 按连接记录下一次对局同步应打开的界面，只对同一张桌子生效。 */
public final class MatchPanels {
    private record PanelRequest(UUID tableId, Panel panel) {}

    private static final Map<ServerPlayer, PanelRequest> PENDING = new WeakHashMap<>();

    private MatchPanels() {}

    static void onMatchStarted(TableBlockEntity table, List<ServerPlayer> participants) {
        UUID tableId = table.tableId();
        for (ServerPlayer player : participants) {
            PENDING.put(player, new PanelRequest(tableId, Panel.OPEN));
        }
    }

    static void inspect(ServerPlayer player, TableBlockEntity table) {
        if (table.hasActiveMatch()) {
            PENDING.put(player, new PanelRequest(table.tableId(), Panel.OPEN));
        }
    }

    static void clearPending(ServerPlayer player) {
        PENDING.remove(player);
    }

    public static Panel consumePanel(ServerPlayer player, Optional<ColorCardsSnapshot> snapshot) {
        var requested = PENDING.remove(player);
        if (snapshot.isEmpty()) return Panel.CLOSE;
        return requested != null && requested.tableId().equals(snapshot.get().tableId())
                ? requested.panel() : Panel.KEEP;
    }
}
