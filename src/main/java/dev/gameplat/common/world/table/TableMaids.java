package dev.gameplat.common.world.table;

import dev.gameplat.common.game.SeatSession;
import dev.gameplat.common.world.maid.MaidWork;
import dev.gameplat.common.world.seat.SeatEntity;
import dev.gameplat.engine.room.GameRoom;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;

import javax.annotation.Nullable;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/** 只承认当前桌、原椅、实际乘坐和工作模式。寻路中的实体没有任何房间或对局权限。 */
public final class TableMaids {
    private TableMaids() {}

    public static List<TableSeats.Seat> chairs(Level level, BlockPos center) {
        var front = level.getBlockState(center).getValue(TableBlock.FACING);
        return TableSeats.at(center, front, pos -> {
            if (!level.hasChunkAt(pos)) return false;
            var state = level.getBlockState(pos);
            return state.getBlock() instanceof TableSeats.Chair block
                    && pos.relative(block.facing(state), TableSpaceBlock.RADIUS + 1).equals(center);
        });
    }

    public static int availableMask(TableBlockEntity table, List<TableSeats.Seat> seats, @Nullable TableMount joining) {
        int mask = 0;
        for (var seat : seats) {
            var mounts = table.getLevel().getEntitiesOfClass(SeatEntity.class, new AABB(seat.chair()), SeatEntity::isVehicle);
            if (mounts.isEmpty() || mounts.size() == 1 && (mounts.get(0) == joining
                    || mounts.get(0).belongsTo(table))) mask |= 1 << seat.index();
        }
        return mask;
    }

    public static boolean boundTo(SeatSession session, UUID id, int chair) {
        int seat = session.seatOf(id).orElse(-1);
        return id.equals(session.computers().maids().get(seat)) && session.chairOfSeat(seat).orElse(-1) == chair;
    }

    static boolean accept(TableBlockEntity table, TableMount mount) {
        var mob = mount.maid();
        if (!MaidWork.active(mob) || table.hasBlockedCorruptSnapshot() || table.isRemoved()) return false;
        var id = mob.getUUID();
        var seats = chairs(mob.level(), table.getBlockPos());
        int chair = seats.stream().filter(s -> s.chair().equals(mount.chairPosition()))
                .mapToInt(TableSeats.Seat::index).findFirst().orElse(-1);
        if (chair < 0) return false;
        int mask = availableMask(table, seats, mount);
        if ((mask & (1 << chair)) == 0) return false;
        var session = table.activeSeats().orElse(null);
        if (session == null) {
            return table.room().joinMaid(id, chair, mask) == GameRoom.JoinResult.JOINED;
        }
        // 晚加载的乘客只能恢复仍然绑定自己的原席，已补电脑的席位不能再认领。
        return boundTo(session, id, chair);
    }

    @Nullable
    static String name(Set<TableMount> occupied, UUID id, BlockPos chair) {
        var mob = find(occupied, id, chair);
        return mob == null ? null : MaidWork.name(mob);
    }

    @Nullable
    static Mob find(Set<TableMount> occupied, UUID id, BlockPos chair) {
        for (TableMount mount : occupied) {
            var maid = mount.maid();
            if (maid != null && id.equals(maid.getUUID()) && mount.chairPosition().equals(chair)
                    && MaidWork.active(maid)) return maid;
        }
        return null;
    }

    static void reserveChair(TableBlockEntity table, GameRoom room, Set<TableMount> occupied) {
        if (room.members().isEmpty() || room.host().isPresent()) return;
        var level = table.getLevel();
        var center = table.getBlockPos();
        // 只有在所有可能放椅的位置都加载后才能认定预留椅被拆。
        for (var side : Direction.Plane.HORIZONTAL) {
            if (!level.hasChunkAt(center.relative(side, TableSpaceBlock.RADIUS + 1))) return;
        }
        int mask = availableMask(table, chairs(level, center), null);
        var excess = room.excessMaids(mask);
        if (excess.isEmpty()) return;
        for (var mount : Set.copyOf(occupied)) {
            var maid = mount.maid();
            if (maid != null && excess.contains(maid.getUUID())) mount.detachFromTable(false);
        }
    }

    static void rejoin(GameRoom room, Set<TableMount> occupied, List<TableSeats.Seat> chairs, int mask) {
        for (TableMount mount : Set.copyOf(occupied)) {
            var maid = mount.maid();
            if (maid == null) continue;
            int index = chairs.stream().filter(s -> s.chair().equals(mount.chairPosition()))
                    .mapToInt(TableSeats.Seat::index).findFirst().orElse(-1);
            if (!MaidWork.active(maid) || room.retainMaid(maid.getUUID(), index, mask) != GameRoom.JoinResult.JOINED) {
                mount.detachFromTable(false);
            }
        }
    }
}
