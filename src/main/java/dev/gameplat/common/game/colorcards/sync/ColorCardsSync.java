package dev.gameplat.common.game.colorcards.sync;

import dev.gameplat.common.compat.TeamAccess;
import dev.gameplat.common.game.colorcards.network.request.ColorCardsActionRequest;
import dev.gameplat.common.game.colorcards.network.request.ColorCardsManageRequest;
import dev.gameplat.common.game.colorcards.session.ColorCardsSession;
import dev.gameplat.common.game.colorcards.session.MatchPermissions;
import dev.gameplat.common.game.colorcards.view.ColorCardsSnapshot;
import dev.gameplat.common.game.colorcards.view.ColorCardsSnapshot.ManageCaps;
import dev.gameplat.common.game.colorcards.view.ColorCardsSnapshot.SeatEntry;
import dev.gameplat.common.game.colorcards.view.ColorCardsSnapshot.SeatStatus;
import dev.gameplat.common.world.room.RoomViews;
import dev.gameplat.common.world.seat.SeatEntity;
import dev.gameplat.common.world.table.TableBlockEntity;
import dev.gameplat.engine.games.colorcards.Presence;
import dev.gameplat.engine.games.colorcards.view.ColorCardsView;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;

import java.util.Optional;
import java.util.UUID;
import java.util.function.BiPredicate;

/** 服务端四色牌视图投影与上行请求校验。按连接、实际乘坐与同队权限授权，按接收者过滤私有数据。 */
public final class ColorCardsSync {
    private ColorCardsSync() {}

    /** 复用桌子订阅边界，只为当前乘坐或有效旁观本桌的玩家投影四色牌视图。 */
    public static Optional<ColorCardsSnapshot> current(ServerPlayer player) {
        var resolved = RoomViews.subscribedTable(player);
        if (resolved.isEmpty()) return Optional.empty();
        var table = resolved.get();
        var sessionOpt = table.latestSession();
        if (sessionOpt.isEmpty() || (!player.isPassenger() && !RoomViews.watchingMatch(player))) return Optional.empty();
        var server = player.getServer();
        return Optional.of(project(player.level().dimension().location(), table.getBlockPos(),
                sessionOpt.get(), player.getUUID(), player.isPassenger(), player.hasPermissions(2),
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
        return project(dimension, center, session, viewer, true, isOperator, areTeammates);
    }

    static ColorCardsSnapshot project(ResourceLocation dimension, BlockPos center, ColorCardsSession session,
                                      UUID viewer, boolean mounted, boolean isOperator,
                                      BiPredicate<UUID, UUID> areTeammates) {
        // subscribedTable 已验证乘坐实体和桌子。步行旁观时即使席位状态尚未刷新，也只能投影公共牌局。
        ColorCardsView view = session.view(mounted ? viewer : null);
        var seats = view.seats().stream()
                .map(s -> new SeatEntry(s.seat(), Optional.ofNullable(s.player()),
                        session.playerName(s.player()), s.remaining(), seatStatus(session, s.seat(), s.player()),
                        session.computers().maids().containsKey(s.seat())))
                .toList();
        boolean resume = mounted && MatchPermissions.canResume(session, viewer);
        var manage = new ManageCaps(
                resume,
                mounted && MatchPermissions.canYield(session, viewer),
                MatchPermissions.canClear(session, viewer, isOperator, areTeammates),
                MatchPermissions.takeoverableSeats(session, viewer, areTeammates), session.manageRevision(),
                resume && session.needsMaidReplacement());
        return new ColorCardsSnapshot(dimension, center, session.tableId(), view.roundId(),
                seats, view.table(), view.personal(), view.settlement(),
                session.announceSeq(), session.announcedPlayer(), manage);
    }

    private static SeatStatus seatStatus(ColorCardsSession session, int seat, UUID player) {
        if (player == null) return SeatStatus.VACANT;
        return switch (session.presence(seat).orElse(Presence.OFFLINE)) {
            case SEATED -> SeatStatus.SEATED;
            case AWAY -> session.isManaged(seat) ? SeatStatus.MANAGED : SeatStatus.AWAY;
            case OFFLINE -> session.isManaged(seat) ? SeatStatus.MANAGED : SeatStatus.OFFLINE;
        };
    }

    /** 服务端按连接身份、实际乘坐、桌实例、对局 ID 与决策窗口逐级校验客户端意图。 */
    public static boolean handleAction(ServerPlayer player, ColorCardsActionRequest request) {
        if (player.isSpectator() || !player.isAlive()) return false;
        var table = seatedTable(player, request.tableId());
        if (table == null) return false;
        return table.activeSession().map(session -> dispatchAction(session, player.getUUID(), request)).orElse(false);
    }

    /** 在已核对桌子与乘坐身份后分发动作；拒绝跨局、过期令牌及已废弃的 KEEP 请求。 */
    static boolean dispatchAction(ColorCardsSession session, UUID actor, ColorCardsActionRequest request) {
        if (!session.tableId().equals(request.tableId()) || !session.roundId().equals(request.roundId())) return false;
        var token = request.token();
        return switch (request.action()) {
            case PLAY -> session.play(actor, token, request.cardIds()).accepted();
            case CHOOSE_COLOR -> request.color()
                    .map(color -> session.chooseColor(actor, token, color).accepted())
                    .orElse(false);
            case DRAW, PASS_EMPTY, PASS_BONUS, ACCEPT_LIGHTNING, ACCEPT_PENALTY ->
                    request.cardIds().isEmpty() && request.color().isEmpty()
                            && session.act(actor, token, request.action()).accepted();
            case KEEP -> false;
        };
    }

    static boolean currentManagement(ColorCardsSession session, ColorCardsManageRequest request) {
        return session.isActive() && session.tableId().equals(request.tableId())
                && session.roundId().equals(request.roundId()) && session.manageRevision() == request.revision();
    }

    static boolean dispatchResume(ColorCardsSession session, UUID actor, ColorCardsManageRequest request) {
        if (!currentManagement(session, request) || !MatchPermissions.canResume(session, actor)) return false;
        // 缺席女仆已归座、再次离席或原椅被拆时，拒绝沿用旧的确认。
        return switch (request.kind()) {
            case RESUME -> !session.needsMaidReplacement() && session.resume(actor);
            case RESUME_WITH_REPLACEMENT -> session.needsMaidReplacement() && session.resumeWithMaidReplacement(actor);
            default -> false;
        };
    }

    /** 处理桌局管理请求（手动恢复、主动让座、清空对局、席位接替），全部由服务端重新校验权限。 */
    public static void handleManage(ServerPlayer player, ColorCardsManageRequest request) {
        if (player.isSpectator() || !player.isAlive()) return;
        var server = player.getServer();
        BiPredicate<UUID, UUID> teamCheck = (a, b) -> TeamAccess.areTeammates(server, a, b);

        switch (request.kind()) {
            case RESUME, RESUME_WITH_REPLACEMENT -> {
                var table = seatedTable(player, request.tableId());
                if (table == null) return;
                table.refreshMaidSeats();
                if (seatedTable(player, request.tableId()) != table) return;
                table.activeSession().ifPresent(s -> dispatchResume(s, player.getUUID(), request));
            }
            case YIELD -> {
                if (!(player.getVehicle() instanceof SeatEntity seat) || seat.isRemoved()
                        || seat.getFirstPassenger() != player) return;
                var table = seat.table();
                if (table == null || table.isRemoved() || table.getLevel() != player.level()
                        || !table.tableId().equals(request.tableId())) return;
                var sessionOpt = table.activeSession().filter(s -> currentManagement(s, request));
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
                var sessionOpt = table.activeSession().filter(s -> currentManagement(s, request));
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
                var sessionOpt = table.activeSession().filter(s -> currentManagement(s, request));
                if (sessionOpt.isEmpty()) return;
                var session = sessionOpt.get();
                int targetSeat = request.targetSeat();
                var chair = session.chairOfSeat(targetSeat);
                if (chair.isEmpty() || server == null) return;
                boolean changed = MatchPermissions.tryTakeOver(session, targetSeat, player.getUUID(), player.getGameProfile().getName(),
                        (candidate, holder) -> server.getPlayerList().getPlayer(holder) == null
                                && teamCheck.test(candidate, holder),
                        () -> RoomViews.seatReplacement(player, table, chair.getAsInt()),
                        () -> {
                            if (player.getVehicle() instanceof SeatEntity seat && seat.table() == table) {
                                seat.dismountAndDiscard();
                            }
                        });
                if (changed) RoomViews.returnedToMatch(player, table);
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
