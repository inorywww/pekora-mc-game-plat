package dev.gameplat.common.world.room;

import dev.gameplat.common.world.table.TableBlockEntity;
import net.minecraft.server.level.ServerPlayer;

import java.lang.ref.WeakReference;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.WeakHashMap;

/** 在座者恢复当前操作。局外人须主动请求且经服务端授权，不建立旁观订阅。 */
public final class PokerPanels {
    private record Target(WeakReference<TableBlockEntity> table, UUID round) {}
    private static final Map<ServerPlayer, Target> REQUESTED = new WeakHashMap<>();
    private static final Map<ServerPlayer, UUID> OPEN = new WeakHashMap<>();
    private static final Map<ServerPlayer, UUID> DISMISSED = new WeakHashMap<>();

    private PokerPanels() {}

    enum Click { RETURN, RESTORE, REQUEST_ACCESS, IGNORE }

    static Click click(boolean bound, boolean mounted, boolean sneaking) {
        if (bound) return mounted ? Click.RESTORE : Click.RETURN;
        // 普通右键不应让路过的队友、管理员或有资格接替空席的人突然失去世界输入。
        return !mounted && sneaking ? Click.REQUEST_ACCESS : Click.IGNORE;
    }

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
