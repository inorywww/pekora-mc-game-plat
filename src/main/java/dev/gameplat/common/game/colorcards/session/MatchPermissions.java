package dev.gameplat.common.game.colorcards.session;

import dev.gameplat.engine.games.colorcards.Presence;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.function.BiPredicate;
import java.util.function.BooleanSupplier;
import javax.annotation.Nullable;

/**
 * 四色牌对局管理权限的纯逻辑判定（对应已确认的 4C 全部 5 项规则）：
 * 1. 清空未完成对局：本局当前参与者本人、其 FTB Teams 同队成员或 OP 管理员；未装/未组队时仅参与者本人与 OP。
 * 2. 主动让座：仅本局当前在座（SEATED）参与者本人。
 * 3. 席位接替：空席（主动让座）允许任意未跨席玩家接手；离线席位仅允许其 FTB Teams 同队且未跨席玩家接替；
 *    在座或在线暂离（AWAY）席位绝不允许强行接替。
 */
public final class MatchPermissions {
    private MatchPermissions() {}

    public static boolean canResume(ColorCardsSession session, @Nullable UUID actor) {
        return seatedPlayer(session, actor)
                && session.view(null).table().filter(table -> table.paused()).isPresent();
    }

    public static boolean canYield(ColorCardsSession session, @Nullable UUID actor) {
        return seatedPlayer(session, actor);
    }

    /** 对局侧的在座与控制权，网络入口仍须核对实际乘坐。 */
    public static boolean seatedPlayer(ColorCardsSession session, @Nullable UUID actor) {
        if (actor == null || !session.isActive()) return false;
        var seat = session.seatOf(actor);
        return seat.isPresent() && session.controls().allowsPlayer(seat.getAsInt(), actor)
                && session.presence(seat.getAsInt()).orElse(null) == Presence.SEATED;
    }

    public static boolean canClear(ColorCardsSession session, @Nullable UUID actor,
                                   boolean isOperator, BiPredicate<UUID, UUID> areTeammates) {
        if (actor == null || !session.isActive()) return false;
        if (isOperator) return true;
        // 队伍权限只跟随真人绑定。托管仍认原玩家，女仆和普通电脑没有玩家队伍。
        var own = session.seatOf(actor);
        if (own.isPresent()) return !session.computers().isComputer(own.getAsInt());
        for (var seat : session.view(null).seats()) {
            if (session.computers().isComputer(seat.seat())) continue;
            UUID holder = seat.player();
            if (holder != null && areTeammates.test(actor, holder)) {
                return true;
            }
        }
        return false;
    }

    public static List<Integer> takeoverableSeats(ColorCardsSession session, @Nullable UUID actor,
                                                  BiPredicate<UUID, UUID> areTeammates) {
        if (actor == null || !session.isActive()) return List.of();
        List<Integer> allowed = new ArrayList<>();
        for (var seat : session.view(null).seats()) {
            if (session.computers().isComputer(seat.seat())) continue;
            UUID holder = seat.player();
            boolean allowOffline = holder != null && areTeammates.test(actor, holder);
            if (session.canTakeOver(seat.seat(), actor, allowOffline)) {
                allowed.add(seat.seat());
            }
        }
        return List.copyOf(allowed);
    }

    public static boolean canTakeOverSeat(ColorCardsSession session, int targetSeat, @Nullable UUID actor,
                                          BiPredicate<UUID, UUID> areTeammates) {
        return takeoverableSeats(session, actor, areTeammates).contains(targetSeat);
    }

    /** 挂载可被 Forge 事件取消。成功后再次核对原席位和权限，最后才交接私牌与计时。 */
    public static boolean tryTakeOver(ColorCardsSession session, int targetSeat, UUID actor, String name,
                               BiPredicate<UUID, UUID> offlineTeammate, BooleanSupplier mount, Runnable dismount) {
        if (!session.isActive() || session.computers().isComputer(targetSeat)) return false;
        for (var seat : session.view(null).seats()) {
            if (seat.seat() != targetSeat) continue;
            UUID holder = seat.player();
            boolean allowed = holder != null && offlineTeammate.test(actor, holder);
            if (!session.canTakeOver(targetSeat, actor, allowed) || !mount.getAsBoolean()) return false;

            boolean unchanged = session.view(null).seats().stream().anyMatch(current ->
                    current.seat() == targetSeat && java.util.Objects.equals(holder, current.player()));
            if (unchanged && session.takeOverSeat(targetSeat, actor, name,
                    holder != null && offlineTeammate.test(actor, holder))) return true;
            dismount.run();
            return false;
        }
        return false;
    }
}
