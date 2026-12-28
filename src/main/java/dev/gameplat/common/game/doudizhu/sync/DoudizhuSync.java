package dev.gameplat.common.game.doudizhu.sync;

import dev.gameplat.common.compat.TeamAccess;
import dev.gameplat.common.game.doudizhu.network.DoudizhuRequest;
import dev.gameplat.common.game.doudizhu.network.DoudizhuView;
import dev.gameplat.common.game.doudizhu.network.DoudizhuUpdate;
import dev.gameplat.common.game.doudizhu.network.Management;
import dev.gameplat.common.game.doudizhu.session.DoudizhuSession;
import dev.gameplat.common.world.room.PokerPanels;
import dev.gameplat.common.world.room.RoomViews;
import dev.gameplat.common.world.seat.SeatEntity;
import dev.gameplat.common.world.table.TableBlockEntity;
import dev.gameplat.common.world.table.TableSeats;
import net.minecraft.server.level.ServerPlayer;

import java.util.Optional;
import java.util.UUID;

public final class DoudizhuSync {
    private DoudizhuSync() {}

    private static boolean offlineTeam(ServerPlayer player, UUID holder) {
        var server = player.serverLevel().getServer();
        return server.getPlayerList().getPlayer(holder) == null
                && TeamAccess.areTeammates(server, player.getUUID(), holder);
    }

    public static DoudizhuUpdate current(ServerPlayer player) {
        return PokerPanels.current(player).flatMap(table -> project(player, table).map(view -> {
            boolean open = PokerPanels.consumeOpen(player, view.board().roundId());
            long remaining = table.latestSession(DoudizhuSession.class).orElseThrow().round().publicRemainingMillis();
            return DoudizhuUpdate.sample(view, open, remaining);
        })).orElseGet(() -> new DoudizhuUpdate(Optional.empty(), false));
    }

    private static Optional<DoudizhuView> project(ServerPlayer player, TableBlockEntity table) {
        if (player.isSpectator() || !player.isAlive()) return Optional.empty();
        var session = table.latestSession(DoudizhuSession.class).orElseThrow();
        if (PokerPanels.dismissed(player, session.roundId())) return Optional.empty();
        if (player.isPassenger()) {
            if (!(player.getVehicle() instanceof SeatEntity mount) || mount.rider() != player
                    || !mount.belongsTo(table)) return Optional.empty();
            var seat = session.seatOf(player.getUUID());
            if (seat.isEmpty() || TableSeats.at(player.level(), table.getBlockPos()).stream()
                    .noneMatch(s -> s.chair().equals(mount.chairPosition())
                            && s.index() == session.seatChairs().get(seat.getAsInt()))) return Optional.empty();
        }
        var board = DoudizhuViews.board(player.level().dimension().location(), table.getBlockPos(), session);
        return DoudizhuViews.project(session, board, player.getUUID(), player.isPassenger(), player.hasPermissions(2),
                (a, b) -> TeamAccess.areTeammates(player.getServer(), a, b), (a, b) -> offlineTeam(player, b));
    }

    static boolean matches(DoudizhuView view, DoudizhuRequest request) {
        var board = view.board();
        return board.dimension().equals(request.dimension()) && board.center().equals(request.center())
                && board.tableId().equals(request.tableId()) && board.roundId().equals(request.roundId())
                && (request.action() != null
                    ? view.self() >= 0 && view.window() == request.token() && view.actions().contains(request.action())
                    : view.revision() == request.token());
    }

    static boolean dispatchResume(DoudizhuSession session, UUID actor, DoudizhuView view, DoudizhuRequest request) {
        if (!matches(view, request) || !view.canResume() || request.token() != session.manageRevision()
                || !session.tableId().equals(request.tableId()) || !session.roundId().equals(request.roundId())
                || session.seatOf(actor).orElse(-1) != view.self()) return false;
        if (view.needsMaidReplacement() != session.needsMaidReplacement()) return false;
        if (request.management() == Management.RESUME_WITH_REPLACEMENT) {
            return view.needsMaidReplacement() && session.resumeWithMaidReplacement(actor);
        }
        return request.management() == Management.RESUME && !view.needsMaidReplacement() && session.resume(actor);
    }

    public static void handle(ServerPlayer player, DoudizhuRequest request) {
        // 从真实坐骑或就近管理确认反查桌子，绝不根据客户端坐标加载区块。
        var resolved = PokerPanels.current(player);
        if (resolved.isEmpty()) return;
        var table = resolved.get();
        if (request.management() == Management.RESUME || request.management() == Management.RESUME_WITH_REPLACEMENT) {
            table.refreshMaidSeats();
            if (PokerPanels.current(player).orElse(null) != table) return;
        }
        var current = project(player, table);
        if (current.isEmpty() || !matches(current.get(), request)) return;
        var view = current.get();
        var session = table.latestSession(DoudizhuSession.class).orElseThrow();
        var actor = player.getUUID();
        if (request.action() != null) {
            session.act(actor, request.token(), request.action(), request.cards());
            return;
        }
        if (request.management() == Management.CLOSE) {
            PokerPanels.close(player, session.roundId(), session.isSettled());
            return;
        }
        if (!session.isActive()) return;
        switch (request.management()) {
            case RESUME, RESUME_WITH_REPLACEMENT -> dispatchResume(session, actor, view, request);
            case YIELD -> {
                if (view.canYield() && player.getVehicle() instanceof SeatEntity mount && session.yieldSeat(actor)) {
                    mount.dismountAndDiscard();
                }
            }
            case CLEAR -> {
                if (view.canClear()) table.clearMatch();
            }
            case TAKE_OVER -> {
                if (view.replacements().contains(request.seat())) replace(player, table, session, request.seat());
            }
            default -> throw new IllegalStateException();
        }
    }

    private static void replace(ServerPlayer player, TableBlockEntity table, DoudizhuSession session, int seat) {
        var holder = session.operator(seat);
        long revision = session.manageRevision();
        if (!RoomViews.seatReplacement(player, table, session.chairOfSeat(seat).orElseThrow())) return;
        // Forge 挂载事件可取消或改变世界状态，交接前重新核对目标与实际关系。
        if (RoomViews.subscribedTable(player).orElse(null) == table && table.latestSession(DoudizhuSession.class).orElse(null) == session
                && revision == session.manageRevision() && holder.equals(session.operator(seat))
                && session.takeOverSeat(seat, player.getUUID(), player.getGameProfile().getName(),
                        holder.filter(id -> offlineTeam(player, id)).isPresent())) {
            PokerPanels.forget(player);
            RoomViews.returnedToMatch(player, table);
        } else if (player.getVehicle() instanceof SeatEntity mount && mount.belongsTo(table)) {
            mount.dismountAndDiscard();
        }
    }
}
