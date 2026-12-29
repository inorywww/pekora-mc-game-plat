package dev.gameplat.common.world.room;

import dev.gameplat.common.compat.TeamAccess;
import dev.gameplat.common.game.texasholdem.session.HoldemSession;
import dev.gameplat.common.world.seat.SeatEntity;
import dev.gameplat.common.world.table.TableBlockEntity;
import dev.gameplat.common.world.table.TableSeats;
import dev.gameplat.engine.Presence;
import net.minecraft.server.level.ServerPlayer;

import java.lang.ref.WeakReference;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.WeakHashMap;

/** 局外只保存本次主动请求的管理目标。权限变化或离开后不自动重新订阅。 */
public final class HoldemPanels {
    private record Target(WeakReference<TableBlockEntity> table, UUID round) {}
    public record Prompt(long nonce, boolean replace) {}
    private record Confirmation(UUID round, long revision, Prompt prompt, long deadline) {}
    private static final Map<ServerPlayer, Target> OUTSIDE = new WeakHashMap<>();
    private static final Map<ServerPlayer, UUID> OPEN = new WeakHashMap<>();
    private static final Map<ServerPlayer, Confirmation> CONFIRM = new WeakHashMap<>();
    private static final Map<ServerPlayer, UUID> DISMISSED = new WeakHashMap<>();

    private HoldemPanels() {}

    static void inspect(ServerPlayer player, TableBlockEntity table) {
        if (RoomViews.subscribedTable(player).orElse(null) != table) return;
        table.activeSession(HoldemSession.class).filter(s -> mounted(player, table, s)).ifPresent(s -> {
            // 桌心原地重读时乘坐实体仍在，必须由本人重新点桌并确认原椅才能恢复。
            s.updatePresence(player.getUUID(), Presence.SEATED);
            OPEN.put(player, s.roundId());
        });
    }

    public static boolean mounted(ServerPlayer player, TableBlockEntity table, HoldemSession session) {
        int seat = session.seatOf(player.getUUID()).orElse(-1);
        if (seat < 0 || session.computers().isComputer(seat) || !(player.getVehicle() instanceof SeatEntity mount)
                || mount.rider() != player || !mount.belongsTo(table)) return false;
        int chair = session.chairOfSeat(seat).orElseThrow();
        return TableSeats.at(player.level(), table.getBlockPos()).stream().anyMatch(s ->
                s.index() == chair && s.chair().equals(mount.chairPosition()));
    }

    static void outside(ServerPlayer player, TableBlockEntity table) {
        var session = table.activeSession(HoldemSession.class).orElseThrow();
        if (!authorized(player, session)) return;
        OUTSIDE.put(player, new Target(new WeakReference<>(table), session.roundId()));
        OPEN.put(player, session.roundId());
    }

    private static boolean authorized(ServerPlayer player, HoldemSession session) {
        return session.match().finalScore().isEmpty() && (player.hasPermissions(2) || session.members().stream().anyMatch(m ->
                !session.computers().isComputer(m.seatId())
                        && TeamAccess.areTeammates(player.serverLevel().getServer(), player.getUUID(), m.playerId())));
    }

    public static Optional<TableBlockEntity> current(ServerPlayer player) {
        if (player.isSpectator() || !player.isAlive() || player.isSleeping()) return Optional.empty();
        if (player.isPassenger()) {
            OUTSIDE.remove(player);
            return RoomViews.subscribedTable(player).filter(table -> table.latestSession(HoldemSession.class)
                    .filter(s -> !s.roundId().equals(DISMISSED.get(player))).isPresent());
        }
        var target = OUTSIDE.get(player);
        if (target == null) return Optional.empty();
        var table = target.table().get();
        if (!WatchTarget.reachable(player, table) || table.activeSession(HoldemSession.class)
                .filter(s -> s.roundId().equals(target.round()) && authorized(player, s)).isEmpty()) {
            forget(player);
            return Optional.empty();
        }
        return Optional.of(table);
    }

    public static boolean consumeOpen(ServerPlayer player, UUID round) {
        return round.equals(OPEN.remove(player));
    }

    public static void confirm(ServerPlayer player, HoldemSession session, boolean replace) {
        // 一次性授权与当前连接、场次和管理版本绑定。第二步还要重新核实身份与距离。
        long nonce;
        do nonce = UUID.randomUUID().getLeastSignificantBits(); while (nonce == session.revision());
        CONFIRM.put(player, new Confirmation(session.roundId(), session.revision(), new Prompt(nonce, replace),
                player.level().getGameTime() + 200));
    }

    public static Optional<Prompt> prompt(ServerPlayer player, HoldemSession session) {
        var confirmation = CONFIRM.get(player);
        if (confirmation == null) return Optional.empty();
        if (confirmation.round().equals(session.roundId()) && confirmation.revision() == session.revision()
                && (!confirmation.prompt().replace() || session.needsMaidReplacement() && player.isPassenger())
                && player.level().getGameTime() < confirmation.deadline()) return Optional.of(confirmation.prompt());
        CONFIRM.remove(player);
        return Optional.empty();
    }

    public static void close(ServerPlayer player, HoldemSession session) {
        forget(player);
        if (!session.isActive()) DISMISSED.put(player, session.roundId());
    }

    public static void forget(ServerPlayer player) {
        OUTSIDE.remove(player);
        OPEN.remove(player);
        CONFIRM.remove(player);
    }
}
