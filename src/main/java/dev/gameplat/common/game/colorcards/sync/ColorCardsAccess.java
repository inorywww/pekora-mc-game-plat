package dev.gameplat.common.game.colorcards.sync;

import dev.gameplat.common.compat.TeamAccess;
import dev.gameplat.common.game.colorcards.network.request.ColorCardsManageRequest;
import dev.gameplat.common.game.colorcards.network.update.OutsideManagement;
import dev.gameplat.common.game.colorcards.session.ColorCardsSession;
import dev.gameplat.common.game.colorcards.session.MatchPermissions;
import dev.gameplat.common.world.room.MatchPanels;
import dev.gameplat.common.world.table.TableBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;

import java.util.ArrayList;
import java.util.Optional;
import java.util.UUID;
import java.util.function.BiPredicate;
import java.util.function.Predicate;

/** 一次局外管理只对应一次明确的桌面交互，不授予对局视图或操作权。 */
public final class ColorCardsAccess {
    private ColorCardsAccess() {}

    public static Optional<OutsideManagement> project(ResourceLocation dimension, BlockPos center,
            ColorCardsSession session, UUID actor, UUID accessId, boolean isOperator,
            BiPredicate<UUID, UUID> areTeammates, Predicate<UUID> isOffline) {
        if (actor == null || !session.isActive() || session.hasParticipant(actor)) return Optional.empty();
        boolean clear = MatchPermissions.canClear(session, actor, isOperator, areTeammates);
        var targets = MatchPermissions.takeoverableSeats(session, actor,
                (candidate, holder) -> isOffline.test(holder) && areTeammates.test(candidate, holder));
        if (!clear && targets.isEmpty()) return Optional.empty();
        var all = session.view(null).seats();
        var seats = new ArrayList<OutsideManagement.Seat>();
        for (int i = 0; i < all.size(); i++) {
            var entry = all.get(i);
            if (targets.contains(entry.seat())) {
                seats.add(new OutsideManagement.Seat(entry.seat(), i + 1, session.playerName(entry.player())));
            }
        }
        return Optional.of(new OutsideManagement(dimension, center, session.tableId(), session.roundId(),
                session.manageRevision(), accessId, clear, seats));
    }

    public static Optional<OutsideManagement> current(ServerPlayer player) {
        var target = MatchPanels.outside(player).orElse(null);
        if (target == null) return Optional.empty();
        var next = permissions(player, target);
        if (next.isEmpty() || target.approved().isPresent() && !target.approved().equals(next)) {
            // FTB 队伍、OP 状态和在线名单可能独立于桌局版本变化。需要重新交互才能取得新权限。
            MatchPanels.forgetOutside(player);
            return Optional.empty();
        }
        if (target.approved().isEmpty()) MatchPanels.approve(player, next.get());
        return next;
    }

    private static Optional<OutsideManagement> permissions(ServerPlayer player, MatchPanels.Outside target) {
        var server = player.getServer();
        if (server == null) return Optional.empty();
        var table = target.table();
        return table.activeSession(ColorCardsSession.class).flatMap(session -> project(player.level().dimension().location(),
                table.getBlockPos(), session, player.getUUID(), target.accessId(), player.hasPermissions(2),
                (a, b) -> TeamAccess.areTeammates(server, a, b),
                holder -> server.getPlayerList().getPlayer(holder) == null));
    }

    /** 只有本次授权可被消费。旧面板的关闭或确认包都不能撤销随后打开的新面板。 */
    static Optional<TableBlockEntity> consume(ServerPlayer player, ColorCardsManageRequest request) {
        var target = MatchPanels.outside(player).orElse(null);
        if (target == null || target.approved().isEmpty()) return Optional.empty();
        var approved = target.approved().get();
        if (!matches(approved, request)) return Optional.empty();
        MatchPanels.forgetOutside(player);
        if (!permits(approved, request) || !target.approved().equals(permissions(player, target))) {
            return Optional.empty();
        }
        return Optional.of(target.table());
    }

    private static boolean matches(OutsideManagement view, ColorCardsManageRequest request) {
        return request.accessId().filter(view.accessId()::equals).isPresent()
                && request.tableId().equals(view.tableId()) && request.roundId().equals(view.roundId())
                && request.revision() == view.revision();
    }

    static boolean permits(OutsideManagement view, ColorCardsManageRequest request) {
        return matches(view, request) && switch (request.kind()) {
            case CLEAR -> view.canClear() && request.targetSeat() == -1;
            case TAKE_OVER -> view.seats().stream().anyMatch(seat -> seat.id() == request.targetSeat());
            default -> false;
        };
    }
}
