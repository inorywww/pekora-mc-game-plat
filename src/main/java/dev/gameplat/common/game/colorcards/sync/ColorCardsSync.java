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
import dev.gameplat.common.world.table.TableSeats;
import dev.gameplat.engine.Presence;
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

    /** 只给仍在本人原椅上的参与者发个人视图，结算后重建的准备房间也可能已有新玩家入座。 */
    public static Optional<ColorCardsSnapshot> current(ServerPlayer player) {
        var table = seatedTable(player);
        if (table == null) return Optional.empty();
        var server = player.getServer();
        return table.latestSession(ColorCardsSession.class).map(session -> project(player.level().dimension().location(), table.getBlockPos(),
                session, player.getUUID(), true, player.hasPermissions(2),
                (a, b) -> TeamAccess.areTeammates(server, a, b)));
    }

    /** 纯投影方法（默认无团队/非 OP，便于单测调用）。 */
    public static ColorCardsSnapshot project(ResourceLocation dimension, BlockPos center,
                                             ColorCardsSession session, UUID viewer) {
        return project(dimension, center, session, viewer, false, (a, b) -> false);
    }

    /** 纯投影方法：按接收者过滤私牌与本人可用的管理按钮，终局视图不包含私牌。 */
    public static ColorCardsSnapshot project(ResourceLocation dimension, BlockPos center,
                                             ColorCardsSession session, UUID viewer,
                                             boolean isOperator, BiPredicate<UUID, UUID> areTeammates) {
        return project(dimension, center, session, viewer, true, isOperator, areTeammates);
    }

    static ColorCardsSnapshot project(ResourceLocation dimension, BlockPos center, ColorCardsSession session,
                                      UUID viewer, boolean mounted, boolean isOperator,
                                      BiPredicate<UUID, UUID> areTeammates) {
        boolean active = mounted && MatchPermissions.seatedPlayer(session, viewer);
        ColorCardsView view = session.view(active ? viewer : null);
        var seats = view.seats().stream()
                .map(s -> new SeatEntry(s.seat(), Optional.ofNullable(s.player()),
                        session.playerName(s.player()), s.remaining(), seatStatus(session, s.seat(), s.player()),
                        session.computers().maids().containsKey(s.seat())))
                .toList();
        boolean resume = active && MatchPermissions.canResume(session, viewer);
        var manage = active ? new ManageCaps(resume, MatchPermissions.canYield(session, viewer),
                MatchPermissions.canClear(session, viewer, isOperator, areTeammates), session.manageRevision(),
                resume && session.needsMaidReplacement()) : ManageCaps.NONE;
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
        var table = seatedTable(player);
        if (table == null) return false;
        return table.activeSession(ColorCardsSession.class).map(session -> dispatchAction(session, player.getUUID(), request)).orElse(false);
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
            case DRAW, PASS_EMPTY, CONFIRM_SKIP, PASS_BONUS, ACCEPT_LIGHTNING, ACCEPT_PENALTY ->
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

    /** 在座与局外管理入口互斥。局外请求必须消费本次面板授权，不能借用查房或个人视图。 */
    public static void handleManage(ServerPlayer player, ColorCardsManageRequest request) {
        if (player.isSpectator() || !player.isAlive()) return;
        if (request.accessId().isPresent()) {
            ColorCardsAccess.consume(player, request).ifPresent(table -> {
                if (request.kind() == ColorCardsManageRequest.Kind.CLEAR) table.clearMatch();
                else if (request.kind() == ColorCardsManageRequest.Kind.TAKE_OVER) takeOver(player, table, request);
            });
            return;
        }

        var table = seatedTable(player);
        if (table == null) return;
        var session = table.activeSession(ColorCardsSession.class).filter(s -> currentManagement(s, request)).orElse(null);
        if (session == null) return;
        switch (request.kind()) {
            case RESUME, RESUME_WITH_REPLACEMENT -> {
                table.refreshMaidSeats();
                if (seatedTable(player) == table) dispatchResume(session, player.getUUID(), request);
            }
            case YIELD -> {
                if (player.getVehicle() instanceof SeatEntity seat && session.yieldSeat(player.getUUID())) {
                    seat.dismountAndDiscard();
                }
            }
            case CLEAR -> {
                if (MatchPermissions.canClear(session, player.getUUID(), player.hasPermissions(2),
                        (a, b) -> TeamAccess.areTeammates(player.getServer(), a, b))) table.clearMatch();
            }
            case TAKE_OVER, CLOSE_ACCESS -> { }
        }
    }

    private static void takeOver(ServerPlayer player, TableBlockEntity table, ColorCardsManageRequest request) {
        var server = player.getServer();
        var session = table.activeSession(ColorCardsSession.class).filter(s -> currentManagement(s, request)).orElse(null);
        if (session == null || server == null) return;
        var chair = session.chairOfSeat(request.targetSeat());
        if (chair.isEmpty()) return;
        Runnable rollback = () -> {
            if (player.getVehicle() instanceof SeatEntity seat && seat.table() == table) seat.dismountAndDiscard();
        };
        boolean changed = MatchPermissions.tryTakeOver(session, request.targetSeat(), player.getUUID(),
                player.getGameProfile().getName(),
                (candidate, holder) -> server.getPlayerList().getPlayer(holder) == null
                        && TeamAccess.areTeammates(server, candidate, holder),
                () -> {
                    if (!RoomViews.seatReplacement(player, table, chair.getAsInt())) return false;
                    // Forge 挂载回调期间可能撤席、拆桌或变更局面。交接私牌前核实最终乘坐和版本。
                    if (RoomViews.subscribedTable(player).orElse(null) == table
                            && table.activeSession(ColorCardsSession.class).orElse(null) == session && currentManagement(session, request)
                            && onChair(player, table, chair.getAsInt())) return true;
                    rollback.run();
                    return false;
                }, rollback);
        if (changed) RoomViews.returnedToMatch(player, table);
    }

    private static TableBlockEntity seatedTable(ServerPlayer player) {
        if (!player.isPassenger() || player.isSpectator() || !player.isAlive()) return null;
        var table = RoomViews.subscribedTable(player).orElse(null);
        if (table == null) return null;
        var session = table.latestSession(ColorCardsSession.class).orElse(null);
        if (session == null || !session.tableId().equals(table.tableId())) return null;
        int chair = recipientChair(session, player.getUUID());
        return chair >= 0 && onChair(player, table, chair) ? table : null;
    }

    static int recipientChair(ColorCardsSession session, UUID actor) {
        var seat = session.seatOf(actor);
        if (seat.isEmpty() || session.computers().isComputer(seat.getAsInt())) return -1;
        if (session.isActive() && !MatchPermissions.seatedPlayer(session, actor)) return -1;
        return session.chairOfSeat(seat.getAsInt()).orElse(-1);
    }

    private static boolean onChair(ServerPlayer player, TableBlockEntity table, int chair) {
        return player.getVehicle() instanceof SeatEntity seat && seat.rider() == player && seat.table() == table
                && TableSeats.at(player.level(), table.getBlockPos()).stream()
                .anyMatch(s -> s.index() == chair && s.chair().equals(seat.chairPosition()));
    }
}
