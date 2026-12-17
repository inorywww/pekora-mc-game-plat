package dev.gameplat.common.game.colorcards;

import dev.gameplat.common.compat.TeamAccess;
import dev.gameplat.common.game.colorcards.network.ColorCardsActionRequest;
import dev.gameplat.common.game.colorcards.network.ColorCardsManageRequest;
import dev.gameplat.common.game.colorcards.network.ColorCardsSnapshot;
import dev.gameplat.common.game.colorcards.network.ColorCardsSnapshot.ManageCaps;
import dev.gameplat.common.game.colorcards.network.ColorCardsSnapshot.SeatEntry;
import dev.gameplat.common.game.colorcards.network.ColorCardsSnapshot.SeatStatus;
import dev.gameplat.common.game.colorcards.network.ColorCardsUpdate.Panel;
import dev.gameplat.common.world.table.RoomViews;
import dev.gameplat.common.world.table.SeatEntity;
import dev.gameplat.common.world.table.TableBlockEntity;
import dev.gameplat.engine.games.colorcards.ColorCardsView;
import dev.gameplat.engine.games.colorcards.Presence;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.WeakHashMap;
import java.util.function.BiPredicate;

/** 服务端四色牌视图投影与上行请求校验。按连接、实际乘坐与同队权限授权，按接收者过滤私有数据。 */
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
        var server = player.getServer();
        return Optional.of(project(player.level().dimension().location(), table.getBlockPos(),
                sessionOpt.get(), player.getUUID(), player.hasPermissions(2),
                (a, b) -> TeamAccess.areTeammates(server, a, b)));
    }

    /** 纯投影方法（默认无团队/非 OP，便于单测调用）。 */
    public static ColorCardsSnapshot project(ResourceLocation dimension, BlockPos center,
                                             ColorCardsSession session, UUID viewer) {
        return project(dimension, center, session, viewer, false, (a, b) -> false);
    }

    /** 纯投影方法：按接收者过滤私牌与本人可用的管理按钮，旁观者与终局视图均不包含私牌。 */
    public static ColorCardsSnapshot project(ResourceLocation dimension, BlockPos center,
                                             ColorCardsSession session, UUID viewer,
                                             boolean isOperator, BiPredicate<UUID, UUID> areTeammates) {
        ColorCardsView view = session.view(viewer);
        var seats = view.seats().stream()
                .map(s -> new SeatEntry(s.seat(), Optional.ofNullable(s.player()),
                        session.playerName(s.player()), s.remaining(), seatStatus(session, s.seat(), s.player())))
                .toList();
        var manage = new ManageCaps(
                MatchPermissions.canResume(session, viewer),
                MatchPermissions.canYield(session, viewer),
                MatchPermissions.canClear(session, viewer, isOperator, areTeammates),
                MatchPermissions.takeoverableSeats(session, viewer, areTeammates));
        return new ColorCardsSnapshot(dimension, center, session.tableId(), view.roundId(),
                seats, view.table(), view.personal(), view.settlement(),
                session.announceSeq(), session.announcedPlayer(), manage);
    }

    private static SeatStatus seatStatus(ColorCardsSession session, int seat, UUID player) {
        if (player == null) return SeatStatus.VACANT;
        return switch (session.presence(seat).orElse(Presence.OFFLINE)) {
            case SEATED -> SeatStatus.SEATED;
            case AWAY -> SeatStatus.AWAY;
            case OFFLINE -> SeatStatus.OFFLINE;
        };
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

    /** 处理桌局管理请求（手动恢复、主动让座、清空对局、席位接替），全部由服务端重新校验权限。 */
    public static void handleManage(ServerPlayer player, ColorCardsManageRequest request) {
        if (player.isSpectator() || !player.isAlive()) return;
        var server = player.getServer();
        BiPredicate<UUID, UUID> teamCheck = (a, b) -> TeamAccess.areTeammates(server, a, b);

        switch (request.kind()) {
            case RESUME -> {
                var table = seatedTable(player, request.tableId());
                if (table == null) return;
                table.activeSession()
                        .filter(s -> s.roundId().equals(request.roundId()))
                        .ifPresent(s -> s.resume(player.getUUID()));
            }
            case YIELD -> {
                if (!(player.getVehicle() instanceof SeatEntity seat) || seat.isRemoved()
                        || seat.getFirstPassenger() != player) return;
                var table = seat.table();
                if (table == null || table.isRemoved() || table.getLevel() != player.level()
                        || !table.tableId().equals(request.tableId())) return;
                var sessionOpt = table.activeSession().filter(s -> s.roundId().equals(request.roundId()));
                if (sessionOpt.isEmpty()) return;
                if (sessionOpt.get().yieldSeat(player.getUUID())) {
                    // 让座成功后立即下座，释放物理椅子并清除旧操作者视图。
                    seat.dismountAndDiscard();
                }
            }
            case CLEAR -> {
                var tableOpt = RoomViews.subscribedTable(player)
                        .filter(t -> t.tableId().equals(request.tableId()));
                if (tableOpt.isEmpty()) return;
                var table = tableOpt.get();
                var sessionOpt = table.activeSession().filter(s -> s.roundId().equals(request.roundId()));
                if (sessionOpt.isEmpty()) return;
                if (MatchPermissions.canClear(sessionOpt.get(), player.getUUID(), player.hasPermissions(2), teamCheck)) {
                    table.clearMatch();
                }
            }
            case TAKE_OVER -> {
                var tableOpt = RoomViews.subscribedTable(player)
                        .filter(t -> t.tableId().equals(request.tableId()));
                if (tableOpt.isEmpty()) return;
                var table = tableOpt.get();
                var sessionOpt = table.activeSession().filter(s -> s.roundId().equals(request.roundId()));
                if (sessionOpt.isEmpty()) return;
                var session = sessionOpt.get();
                int targetSeat = request.targetSeat();
                if (!MatchPermissions.canTakeOverSeat(session, targetSeat, player.getUUID(), teamCheck)) return;
                var chairOpt = session.chairOfSeat(targetSeat);
                if (chairOpt.isEmpty()) return;
                int chairIndex = chairOpt.getAsInt();
                // 先确认物理椅子存在且空闲，再执行接替，避免无椅时误绑定席位。
                if (!RoomViews.canSeatReplacement(player, table, chairIndex)) return;
                // 不可对可空 player 字段直接 Stream.findFirst()（空席为 null 会触发 NPE）。
                UUID oldHolder = null;
                for (var s : session.view(null).seats()) {
                    if (s.seat() == targetSeat) {
                        oldHolder = s.player();
                        break;
                    }
                }
                boolean allowOffline = oldHolder != null && teamCheck.test(player.getUUID(), oldHolder);
                if (session.takeOverSeat(targetSeat, player.getUUID(),
                        player.getGameProfile().getName(), allowOffline)) {
                    if (!RoomViews.seatReplacement(player, table, chairIndex)) {
                        session.updatePresence(player.getUUID(), Presence.AWAY);
                    }
                }
            }
        }
    }

    private static TableBlockEntity seatedTable(ServerPlayer player, UUID tableId) {
        if (!(player.getVehicle() instanceof SeatEntity seat) || seat.isRemoved()
                || seat.getFirstPassenger() != player) return null;
        var table = seat.table();
        if (table == null || table.isRemoved() || table.getLevel() != player.level()
                || !table.tableId().equals(tableId)) return null;
        return table;
    }
}
