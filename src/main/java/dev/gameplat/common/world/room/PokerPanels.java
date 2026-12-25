package dev.gameplat.common.world.room;

import dev.gameplat.common.world.table.TableBlockEntity;
import net.minecraft.server.level.ServerPlayer;

import java.lang.ref.WeakReference;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.WeakHashMap;

/** 未入座者仅在明确右键且有管理或替补权限时打开确认。没有斗地主旁观订阅。 */
public final class PokerPanels {
    private record Target(WeakReference<TableBlockEntity> table, UUID round) {}
    private static final Map<ServerPlayer, Target> REQUESTED = new WeakHashMap<>();
    private static final Map<ServerPlayer, UUID> OPEN = new WeakHashMap<>();
    private static final Map<ServerPlayer, UUID> DISMISSED = new WeakHashMap<>();

    private PokerPanels() {}

    static void inspect(ServerPlayer player, TableBlockEntity table) {
        if (player.isSpectator() || !player.isAlive()) return;
        var session = table.latestDoudizhu().orElseThrow();
        if (player.isPassenger()) {
            if (RoomViews.subscribedTable(player).orElse(null) != table) return;
        } else {
            REQUESTED.put(player, new Target(new WeakReference<>(table), session.roundId()));
        }
        OPEN.put(player, session.roundId());
    }

    public static Optional<TableBlockEntity> current(ServerPlayer player) {
        if (player.isPassenger()) {
            REQUESTED.remove(player);
            return RoomViews.subscribedTable(player).filter(t -> t.latestDoudizhu().isPresent());
        }
        var target = REQUESTED.get(player);
        if (target == null) return Optional.empty();
        var table = target.table().get();
        if (table == null || !player.isAlive() || player.isSpectator()
                || !WatchTarget.inRange(table.getLevel() == player.level(), !table.isRemoved(),
                        table.getBlockPos(), player.position())
                || !player.level().hasChunkAt(table.getBlockPos())
                || player.level().getBlockEntity(table.getBlockPos()) != table
                || table.latestDoudizhu().filter(s -> s.isActive() && s.roundId().equals(target.round())).isEmpty()) {
            forget(player);
            return Optional.empty();
        }
        return Optional.of(table);
    }

    public static boolean consumeOpen(ServerPlayer player, UUID round) {
        return round.equals(OPEN.remove(player));
    }

    public static void close(ServerPlayer player, UUID round, boolean settled) {
        forget(player);
        if (settled) DISMISSED.put(player, round);
    }

    public static boolean dismissed(ServerPlayer player, UUID round) {
        return round.equals(DISMISSED.get(player));
    }

    public static void forget(ServerPlayer player) {
        REQUESTED.remove(player);
        OPEN.remove(player);
    }
}
