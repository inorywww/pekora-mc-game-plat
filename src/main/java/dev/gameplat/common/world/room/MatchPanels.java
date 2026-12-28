package dev.gameplat.common.world.room;

import dev.gameplat.common.game.colorcards.network.update.ColorCardsUpdate.Panel;
import dev.gameplat.common.game.colorcards.network.update.OutsideManagement;
import dev.gameplat.common.game.colorcards.session.ColorCardsSession;
import dev.gameplat.common.game.colorcards.view.ColorCardsSnapshot;
import dev.gameplat.common.world.table.TableBlockEntity;
import net.minecraft.server.level.ServerPlayer;

import java.lang.ref.WeakReference;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.WeakHashMap;

/** 按连接记录在座者展开请求与局外管理入口，二者不共享对局订阅。 */
public final class MatchPanels {
    private record PanelRequest(UUID tableId, Panel panel) {}
    private record Target(WeakReference<TableBlockEntity> table, UUID round, long revision, UUID accessId,
                          Optional<OutsideManagement> approved) {}
    public record Outside(TableBlockEntity table, UUID accessId, Optional<OutsideManagement> approved) {}

    private static final Map<ServerPlayer, PanelRequest> PENDING = new WeakHashMap<>();
    private static final Map<ServerPlayer, Target> OUTSIDE = new WeakHashMap<>();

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

    static void leaveOtherTables(ServerPlayer player, TableBlockEntity table) {
        var target = OUTSIDE.get(player);
        if (target != null && target.table().get() != table) forgetOutside(player);
    }

    static void requestOutside(ServerPlayer player, TableBlockEntity table) {
        var session = table.activeSession(ColorCardsSession.class).orElseThrow();
        // 长按同桌不轮换授权号，避免使刚打开的二次确认失效。
        if (outside(player).filter(open -> open.table() == table).isPresent()) return;
        OUTSIDE.put(player, new Target(new WeakReference<>(table), session.roundId(), session.manageRevision(),
                UUID.randomUUID(), Optional.empty()));
    }

    public static Optional<Outside> outside(ServerPlayer player) {
        var target = OUTSIDE.get(player);
        if (target == null) return Optional.empty();
        var table = target.table().get();
        if (player.isPassenger() || player.isSpectator() || player.isSleeping() || !WatchTarget.reachable(player, table)
                || table.activeSession(ColorCardsSession.class).filter(s -> s.roundId().equals(target.round())
                        && s.manageRevision() == target.revision()).isEmpty()) {
            forgetOutside(player);
            return Optional.empty();
        }
        return Optional.of(new Outside(table, target.accessId(), target.approved()));
    }

    public static void approve(ServerPlayer player, OutsideManagement view) {
        var target = OUTSIDE.get(player);
        if (target != null && target.accessId().equals(view.accessId()) && target.approved().isEmpty()) {
            OUTSIDE.put(player, new Target(target.table(), target.round(), target.revision(),
                    target.accessId(), Optional.of(view)));
        }
    }

    public static void forgetOutside(ServerPlayer player) {
        OUTSIDE.remove(player);
    }

    public static Panel consumePanel(ServerPlayer player, Optional<ColorCardsSnapshot> snapshot) {
        var requested = PENDING.remove(player);
        if (snapshot.isEmpty()) return Panel.CLOSE;
        return requested != null && requested.tableId().equals(snapshot.get().tableId())
                ? requested.panel() : Panel.KEEP;
    }
}
