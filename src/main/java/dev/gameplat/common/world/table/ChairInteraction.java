package dev.gameplat.common.world.table;

import dev.gameplat.engine.games.colorcards.Presence;
import dev.gameplat.engine.room.GameRoom;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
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

        var center = TableSeats.ownerOf(level, chair);
        if (center.isPresent()
                && level.getBlockEntity(center.get()) instanceof TableBlockEntity table && !table.isRemoved()) {
            if (table.hasBlockedCorruptSnapshot()) {
                player.displayClientMessage(table.corruptSnapshotMessage(), true);
                return;
            }
            if (table.hasActiveMatch()) {
                // 对局进行中点击任一配套椅子（即使该椅已有他人落座）：若是本局原参与者，按本人绑定自动归位。
                if (tryReturnToMatchSeat(player, table, type)) return;
                // 若非本局参与者或归位条件不满足（缺椅时已在上面提示），不再允许强行入座。
                if (table.activeSession().filter(s -> s.seatOf(player.getUUID()).isPresent()).isEmpty()) {
                    unavailable(player);
                }
                return;
            }
        }

        // 独立椅子或准备阶段桌子：先检查现场占用，不能只查房间成员。
        if (!level.getEntitiesOfClass(SeatEntity.class, new AABB(chair), SeatEntity::isVehicle).isEmpty()) {
            unavailable(player);
            return;
        }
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

    /**
     * 对局进行中，按玩家当前逻辑席位绑定自动归位到对应物理椅子并恢复对局界面。
     * 返回 true 表示玩家已成功归位（或本就在座）；返回 false 表示玩家非本局参与者或暂时无法归位（如缺椅）。
     */
    static boolean tryReturnToMatchSeat(ServerPlayer player, TableBlockEntity table, EntityType<SeatEntity> type) {
        if (player.isSpectator() || !player.isAlive() || player.isSleeping()) return false;
        var sessionOpt = table.activeSession();
        if (sessionOpt.isEmpty()) return false;
        var session = sessionOpt.get();
        var seatOpt = session.seatOf(player.getUUID());
        if (seatOpt.isEmpty()) return false;

        SeatEntity current = player.getVehicle() instanceof SeatEntity mount ? mount : null;
        if (player.isPassenger() && current == null) {
            unavailable(player);
            return false;
        }
        if (current != null) {
            if (current.isRemoved() || current.getFirstPassenger() != player) return false;
            if (current.belongsTo(table)) {
                // 已坐在原桌，确保在线状态与界面展开。
                session.updatePresence(player.getUUID(), Presence.SEATED);
                RoomViews.returnedToMatch(player, table);
                return true;
            }
            if (current.table() != null && current.table().hasActiveMatch()) {
                unavailable(player);
                return false;
            }
        }

        int logicalSeat = seatOpt.getAsInt();
        var chairIndexOpt = session.chairOfSeat(logicalSeat);
        if (chairIndexOpt.isEmpty()) {
            missingChair(player);
            return false;
        }
        int boundChair = chairIndexOpt.getAsInt();
        var level = player.serverLevel();
        TableSeats.Seat physical = null;
        for (var s : TableSeats.at(level, table.getBlockPos())) {
            if (s.index() == boundChair) {
                physical = s;
                break;
            }
        }
        if (physical == null) {
            // 缺椅时保留原席位绑定并提示补放，不把原参与者送入旁观。
            missingChair(player);
            return false;
        }
        if (!mountAtChair(player, table, physical.chair(), physical.facing(), current, type)) {
            unavailable(player);
            return false;
        }
        session.updatePresence(player.getUUID(), Presence.SEATED);
        RoomViews.returnedToMatch(player, table);
        return true;
    }

    /** 预检查目标椅位是否存在且未被占用，供替补接手在修改会话前校验。 */
    static boolean canSeatReplacementAtChair(ServerPlayer player, TableBlockEntity table, int chairIndex) {
        if (player.isSpectator() || !player.isAlive() || player.isSleeping()) return false;
        SeatEntity current = player.getVehicle() instanceof SeatEntity mount ? mount : null;
        if (player.isPassenger() && current == null) {
            unavailable(player);
            return false;
        }
        if (current != null && current.table() != null && current.table().hasActiveMatch()) {
            unavailable(player);
            return false;
        }
        var level = player.serverLevel();
        for (var s : TableSeats.at(level, table.getBlockPos())) {
            if (s.index() == chairIndex) {
                boolean free = level.getEntitiesOfClass(SeatEntity.class, new AABB(s.chair()), SeatEntity::isVehicle)
                        .isEmpty();
                if (!free) unavailable(player);
                return free;
            }
        }
        missingChair(player);
        return false;
    }

    /** 供 4C.4 替补接手时将新操作者落座到目标席位的物理椅子上。 */
    static boolean seatReplacementAtChair(ServerPlayer player, TableBlockEntity table, int chairIndex,
                                          EntityType<SeatEntity> type) {
        if (player.isSpectator() || !player.isAlive() || player.isSleeping()) return false;
        SeatEntity current = player.getVehicle() instanceof SeatEntity mount ? mount : null;
        if (player.isPassenger() && current == null) return false;
        if (current != null && current.table() != null && current.table().hasActiveMatch()) return false;
        var level = player.serverLevel();
        for (var s : TableSeats.at(level, table.getBlockPos())) {
            if (s.index() == chairIndex) {
                if (mountAtChair(player, table, s.chair(), s.facing(), current, type)) {
                    RoomViews.returnedToMatch(player, table);
                    return true;
                }
                return false;
            }
        }
        missingChair(player);
        return false;
    }

    private static boolean mountAtChair(ServerPlayer player, TableBlockEntity table, BlockPos chair,
                                        Direction facing, @Nullable SeatEntity current, EntityType<SeatEntity> type) {
        var level = player.serverLevel();
        if (!level.getEntitiesOfClass(SeatEntity.class, new AABB(chair), SeatEntity::isVehicle).isEmpty()) {
            return false;
        }
        if (current != null) {
            current.changeChair(player, table, chair, facing);
            return true;
        }
        SeatEntity mount = type.create(level);
        if (mount != null) {
            mount.alignTo(chair, facing);
            mount.bind(table);
            if (level.addFreshEntity(mount) && player.startRiding(mount, true)) {
                return true;
            }
            mount.discard();
        }
        return false;
    }

    private static void moveOrMount(ServerPlayer player, BlockPos chair, EntityType<SeatEntity> type,
                                    @Nullable Place place) {
        var level = player.serverLevel();
        var facing = level.getBlockState(chair).getValue(GameChairBlock.FACING);
        SeatEntity current = player.getVehicle() instanceof SeatEntity mount ? mount : null;
        if (current != null && (current.isRemoved() || current.getFirstPassenger() != player)) return;
        // 开局后禁止同桌或跨桌直接换座，离座须潜行起身；进行中的桌子不接受非参与者直接入座。
        if (current != null && current.table() != null && current.table().hasActiveMatch()) {
            unavailable(player);
            return;
        }
        TableBlockEntity table = place == null ? null : place.table();
        if (table != null && table.hasBlockedCorruptSnapshot()) {
            player.displayClientMessage(table.corruptSnapshotMessage(), true);
            return;
        }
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

    private static void missingChair(ServerPlayer player) {
        player.displayClientMessage(Component.translatable("message.pekora_game_plat.table.missing_chair"), true);
    }
}
