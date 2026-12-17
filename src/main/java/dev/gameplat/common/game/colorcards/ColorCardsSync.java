package dev.gameplat.common.game.colorcards;

import dev.gameplat.common.game.colorcards.network.ColorCardsActionRequest;
import dev.gameplat.common.game.colorcards.network.ColorCardsSnapshot;
import dev.gameplat.common.game.colorcards.network.ColorCardsSnapshot.SeatEntry;
import dev.gameplat.common.game.colorcards.network.ColorCardsUpdate.Panel;
import dev.gameplat.common.world.table.RoomViews;
import dev.gameplat.common.world.table.SeatEntity;
import dev.gameplat.common.world.table.TableBlockEntity;
import dev.gameplat.engine.games.colorcards.ColorCardsView;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.WeakHashMap;

/** 服务端四色牌视图投影与上行请求校验。按连接与实际乘坐授权，按接收者过滤私有数据。 */
public final class ColorCardsSync {
    private record PanelRequest(UUID tableId, Panel panel) {}

    private static final Map<ServerPlayer, PanelRequest> PENDING = new WeakHashMap<>();

    private ColorCardsSync() {}

    public static void onMatchStarted(TableBlockEntity table, List<ServerPlayer> participants) {
        UUID tableId = table.tableId();
        for (ServerPlayer player : participants) {
            PENDING.put(player, new PanelRequest(tableId, Panel.OPEN));
        }
    }

    public static void inspect(ServerPlayer player, TableBlockEntity table) {
        if (table.hasActiveMatch()) {
            PENDING.put(player, new PanelRequest(table.tableId(), Panel.OPEN));
        }
    }

    public static void clearPending(ServerPlayer player) {
        PENDING.remove(player);
    }

    public static Panel consumePanel(ServerPlayer player, Optional<ColorCardsSnapshot> snapshot) {
        var requested = PENDING.remove(player);
        if (snapshot.isEmpty()) return Panel.CLOSE;
        return requested != null && requested.tableId().equals(snapshot.get().tableId())
                ? requested.panel() : Panel.KEEP;
    }

    /** 复用桌子订阅边界，只为当前乘坐或有效旁观本桌的玩家投影四色牌视图。 */
    public static Optional<ColorCardsSnapshot> current(ServerPlayer player) {
        var resolved = RoomViews.subscribedTable(player);
        if (resolved.isEmpty()) return Optional.empty();
        var table = resolved.get();
        var sessionOpt = table.latestSession();
        if (sessionOpt.isEmpty()) return Optional.empty();
        return Optional.of(project(player.level().dimension().location(), table.getBlockPos(),
                sessionOpt.get(), player.getUUID()));
    }

    /** 纯投影方法：按接收者 UUID 过滤手牌与合法动作，旁观者与终局视图均不包含私牌。 */
    public static ColorCardsSnapshot project(ResourceLocation dimension, BlockPos center,
                                             ColorCardsSession session, UUID viewer) {
        ColorCardsView view = session.view(viewer);
        var seats = view.seats().stream()
                .map(s -> new SeatEntry(s.seat(), s.player(), session.playerName(s.player()), s.remaining()))
                .toList();
        return new ColorCardsSnapshot(dimension, center, session.tableId(), view.roundId(),
                seats, view.table(), view.personal(), view.settlement(),
                session.announceSeq(), session.announcedPlayer());
    }

    /** 服务端按连接身份、实际乘坐、桌实例、对局 ID 与决策窗口逐级校验客户端意图。 */
    public static void handleAction(ServerPlayer player, ColorCardsActionRequest request) {
        if (player.isSpectator() || !player.isAlive()) return;
        if (!(player.getVehicle() instanceof SeatEntity seat) || seat.isRemoved()
                || seat.getFirstPassenger() != player) return;
        var table = seat.table();
        if (table == null || table.isRemoved() || table.getLevel() != player.level()
                || !table.tableId().equals(request.tableId())) return;
        var sessionOpt = table.activeSession();
        if (sessionOpt.isEmpty()) return;
        var session = sessionOpt.get();
        if (!session.roundId().equals(request.roundId())) return;

        UUID actor = player.getUUID();
        var token = request.token();
        switch (request.action()) {
            case PLAY -> session.play(actor, token, request.cardIds());
            case CHOOSE_COLOR -> request.color().ifPresent(color -> session.chooseColor(actor, token, color));
            case DRAW, KEEP, PASS_BONUS, ACCEPT_LIGHTNING, ACCEPT_PENALTY ->
                    session.act(actor, token, request.action());
        }
    }
}
