package dev.gameplat.common.world.table;

import dev.gameplat.common.network.RoomView;
import dev.gameplat.engine.room.GameRoom;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;

import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.Map;
import java.util.Optional;
import java.util.WeakHashMap;

/** 服务端只订阅当前乘坐或主动查看的桌子，不遍历世界里的所有桌子。 */
public final class RoomViews {
    private static final int VIEW_DISTANCE = 8;
    private static final Map<ServerPlayer, WeakReference<TableBlockEntity>> WATCHING = new WeakHashMap<>();

    private RoomViews() {}

    static void inspect(ServerPlayer player, TableBlockEntity table) {
        if (!player.isPassenger()) WATCHING.put(player, new WeakReference<>(table));
    }

    public static Optional<RoomView> current(ServerPlayer player) {
        TableBlockEntity table;
        if (player.isPassenger()) {
            WATCHING.remove(player);
            if (!(player.getVehicle() instanceof SeatEntity seat) || seat.isRemoved()
                    || seat.getFirstPassenger() != player) return Optional.empty();
            table = seat.table();
        } else {
            var reference = WATCHING.get(player);
            if (reference == null) return Optional.empty();
            table = reference.get();
        }
        if (table == null || table.isRemoved() || table.getLevel() != player.level() || !player.isAlive()
                || !table.getBlockPos().closerToCenterThan(player.position(), VIEW_DISTANCE)
                || !player.level().hasChunkAt(table.getBlockPos())
                || player.level().getBlockEntity(table.getBlockPos()) != table) {
            WATCHING.remove(player);
            return Optional.empty();
        }

        int mask = 0;
        var chairs = new BlockPos[TableSeats.CAPACITY];
        for (var seat : TableSeats.at(player.level(), table.getBlockPos())) {
            mask |= 1 << seat.index();
            chairs[seat.index()] = seat.chair();
        }
        var room = table.room();
        var members = new ArrayList<RoomView.Member>();
        var action = RoomView.Action.NONE;
        for (var member : room.members()) {
            var id = member.playerId();
            boolean host = room.host().filter(id::equals).isPresent();
            boolean ready = room.isReady(id);
            // 房间与实际乘坐不一致时先撤销视图，避免沿用上一次的可用操作。
            var chair = chairs[member.chairIndex()];
            if (chair == null) return Optional.empty();
            var rider = table.occupant(chair);
            if (rider == null || !rider.getUUID().equals(id)) return Optional.empty();
            String name = rider.getGameProfile().getName();
            members.add(new RoomView.Member(id, name, member.chairIndex(), host, ready));
            if (rider == player) {
                if (!host) action = ready ? RoomView.Action.CANCEL_READY : RoomView.Action.READY;
                else if (room.checkStart(id) == GameRoom.StartCheck.ALLOWED) action = RoomView.Action.START;
            }
        }
        return Optional.of(new RoomView(player.level().dimension().location(), table.getBlockPos(),
                table.tableId(), table.game().id(), table.game().maxPlayers(), mask, members, action));
    }
}
