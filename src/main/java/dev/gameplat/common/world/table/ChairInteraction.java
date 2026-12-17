package dev.gameplat.common.world.table;

import dev.gameplat.engine.room.GameRoom;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.phys.AABB;

import javax.annotation.Nullable;

final class ChairInteraction {
    private record Place(TableBlockEntity table, int index) {}

    private ChairInteraction() {}

    static void sit(ServerPlayer player, BlockPos chair, EntityType<SeatEntity> type) {
        if (player.isSpectator() || !player.isAlive() || player.isSleeping()) return;
        if (player.isPassenger() && !(player.getVehicle() instanceof SeatEntity)) return;
        if (player.isPassenger() && player.getVehicle().blockPosition().equals(chair)) return;
        var level = player.serverLevel();
        // 独立椅子没有房间。两类椅子都要检查现场占用，不能只查房间成员。
        if (!level.getEntitiesOfClass(SeatEntity.class, new AABB(chair), SeatEntity::isVehicle).isEmpty()) {
            unavailable(player);
            return;
        }

        var center = TableSeats.ownerOf(level, chair);
        if (center.isEmpty()) {
            moveOrMount(player, chair, type, null);
            return;
        }
        if (level.getBlockEntity(center.get()) instanceof TableBlockEntity table && !table.isRemoved()) {
            for (var seat : TableSeats.at(level, center.get())) {
                if (seat.chair().equals(chair)) {
                    moveOrMount(player, chair, type, new Place(table, seat.index()));
                    return;
                }
            }
        }
        unavailable(player);
    }

    private static void moveOrMount(ServerPlayer player, BlockPos chair, EntityType<SeatEntity> type,
                                    @Nullable Place place) {
        var level = player.serverLevel();
        var facing = level.getBlockState(chair).getValue(GameChairBlock.FACING);
        SeatEntity current = player.getVehicle() instanceof SeatEntity mount ? mount : null;
        if (current != null && (current.isRemoved() || current.getFirstPassenger() != player)) return;
        // 开局后禁止同桌或跨桌直接换座，离座须潜行起身；进行中的桌子也不接受开局后直接入座。
        if (current != null && current.table() != null && current.table().hasActiveMatch()) {
            unavailable(player);
            return;
        }
        TableBlockEntity table = place == null ? null : place.table();
        if (table != null && table.hasActiveMatch()) {
            unavailable(player);
            return;
        }

        // 同桌只移动椅位。跨桌先取得新房间席位，失败时原房间完全不变。
        if (place != null) {
            var room = table.room();
            boolean accepted = current != null && current.belongsTo(table)
                    ? room.changeChair(player.getUUID(), place.index())
                    : room.join(player.getUUID(), place.index()) == GameRoom.JoinResult.JOINED;
            if (!accepted) {
                unavailable(player);
                return;
            }
        }
        if (current != null) {
            current.changeChair(player, table, chair, facing);
            if (table != null) RoomViews.seated(player, table);
            return;
        }

        SeatEntity mount = type.create(level);
        if (mount != null) {
            mount.alignTo(chair, facing);
            mount.bind(table);
            // 玩家未乘坐且实体为新建，允许刚起身的玩家跳过原版骑乘冷却。
            if (level.addFreshEntity(mount) && player.startRiding(mount, true)) {
                if (table != null) RoomViews.seated(player, table);
                return;
            }
            mount.discard();
        }
        if (table != null && !table.isRemoved()) table.room().leave(player.getUUID());
        unavailable(player);
    }

    private static void unavailable(ServerPlayer player) {
        player.displayClientMessage(Component.translatable("message.pekora_game_plat.chair.unavailable"), true);
    }
}
