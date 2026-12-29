package dev.gameplat.common.world.seat;

import dev.gameplat.common.world.table.TableBlockEntity;
import dev.gameplat.common.world.table.TableSeats;
import dev.gameplat.engine.Presence;
import dev.gameplat.engine.games.texasholdem.TexasHoldem;
import dev.gameplat.engine.room.GameRoom;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.AABB;

import java.util.UUID;
import java.util.function.BiConsumer;
import java.util.function.BooleanSupplier;
import javax.annotation.Nullable;

public final class ChairInteraction {
    private record Place(TableBlockEntity table, int index) {}

    private final BiConsumer<ServerPlayer, TableBlockEntity> seated;
    private final BiConsumer<ServerPlayer, TableBlockEntity> returned;

    public ChairInteraction(BiConsumer<ServerPlayer, TableBlockEntity> seated,
                            BiConsumer<ServerPlayer, TableBlockEntity> returned) {
        this.seated = seated;
        this.returned = returned;
    }

    public void sit(ServerPlayer player, BlockPos chair) {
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
                if (tryReturnToMatchSeat(player, table)) return;
                // 若非本局参与者或归位条件不满足（缺椅时已在上面提示），不再允许强行入座。
                if (table.activeSeats().filter(s -> s.seatOf(player.getUUID()).isPresent()).isEmpty()) {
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
            moveOrMount(player, chair, null);
            return;
        }
        if (level.getBlockEntity(center.get()) instanceof TableBlockEntity table && !table.isRemoved()) {
            for (var seat : TableSeats.at(level, center.get())) {
                if (seat.chair().equals(chair)) {
                    moveOrMount(player, chair, new Place(table, seat.index()));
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
    public boolean tryReturnToMatchSeat(ServerPlayer player, TableBlockEntity table) {
        if (player.isSpectator() || !player.isAlive() || player.isSleeping()) return false;
        var sessionOpt = table.activeSeats();
        if (sessionOpt.isEmpty()) return false;
        var session = sessionOpt.get();
        var seatOpt = session.seatOf(player.getUUID());
        if (seatOpt.isEmpty() || session.computers().isComputer(seatOpt.getAsInt())) return false;
        table.beforePlayerReturns(player);
        if (!session.isActive()) return false;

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
                returned.accept(player, table);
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
            // 缺椅时保留原席位绑定并提示补放。
            missingChair(player);
            return false;
        }
        if (!mountAtChair(player, table, physical.chair(), physical.yaw(), current)) {
            unavailable(player);
            return false;
        }
        session.updatePresence(player.getUUID(), Presence.SEATED);
        returned.accept(player, table);
        return true;
    }

    /** 供 4C.4 替补接手时将新操作者落座到目标席位的物理椅子上。 */
    public static boolean seatReplacementAtChair(ServerPlayer player, TableBlockEntity table, int chairIndex) {
        if (table.game().equals(TexasHoldem.GAME)) return false;
        if (player.isSpectator() || !player.isAlive() || player.isSleeping()) return false;
        SeatEntity current = player.getVehicle() instanceof SeatEntity mount ? mount : null;
        if (player.isPassenger() && current == null) return false;
        if (current != null && current.table() != null && current.table().hasActiveMatch()) return false;
        table.beforePlayerReturns(player);
        if (!table.hasActiveMatch()) return false;
        var level = player.serverLevel();
        for (var s : TableSeats.at(level, table.getBlockPos())) {
            if (s.index() == chairIndex) {
                if (mountAtChair(player, table, s.chair(), s.yaw(), current)) {
                    return true;
                }
                unavailable(player);
                return false;
            }
        }
        missingChair(player);
        return false;
    }

    private static boolean mountAtChair(ServerPlayer player, TableBlockEntity table, BlockPos chair,
                                        float yaw, @Nullable SeatEntity current) {
        var level = player.serverLevel();
        if (!level.getEntitiesOfClass(SeatEntity.class, new AABB(chair), SeatEntity::isVehicle).isEmpty()) {
            return false;
        }
        if (current != null) {
            current.changeChair(player, table, chair, yaw);
            return true;
        }
        return createMount(player, table, chair, yaw);
    }

    private static boolean createMount(ServerPlayer player, @Nullable TableBlockEntity table,
                                       BlockPos chair, float yaw) {
        var level = player.serverLevel();
        if (!(level.getBlockState(chair).getBlock() instanceof GameChairBlock block)) return false;
        var mount = block.createSeat(level);
        if (mount == null) return false;
        mount.alignTo(chair, yaw);
        mount.bind(table);
        // 新实体允许刚起身的玩家跳过原版骑乘冷却，失败时不能留下空实体。
        if (level.addFreshEntity(mount) && player.startRiding(mount, true)) return true;
        mount.discard();
        return false;
    }

    private void moveOrMount(ServerPlayer player, BlockPos chair, @Nullable Place place) {
        var level = player.serverLevel();
        var state = level.getBlockState(chair);
        if (!(state.getBlock() instanceof GameChairBlock block)) return;
        float yaw = block.bearing(state).yaw();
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

        if (current != null && table != null && current.belongsTo(table)) {
            // 同桌换座只移动椅位，不覆盖玩家的面板开合选择。
            if (table.room().changeChair(player.getUUID(), place.index())) {
                current.changeChair(player, table, chair, yaw);
            } else unavailable(player);
            return;
        }
        BooleanSupplier mount = () -> {
            if (current == null) return createMount(player, table, chair, yaw);
            current.changeChair(player, table, chair, yaw);
            return true;
        };
        if (place == null) {
            if (!mount.getAsBoolean()) unavailable(player);
        } else if (!enterRoom(table.room(), player.getUUID(), place.index(), mount, () -> seated.accept(player, table))) {
            unavailable(player);
        }
    }

    // 跨桌先取得目标席位，挂载成功再请求打开面板，失败时保留原桌。
    static boolean enterRoom(GameRoom room, UUID player, int chair, BooleanSupplier mount, Runnable open) {
        if (room.join(player, chair) != GameRoom.JoinResult.JOINED) return false;
        if (!mount.getAsBoolean()) {
            room.leave(player);
            return false;
        }
        open.run();
        return true;
    }

    private static void unavailable(ServerPlayer player) {
        player.displayClientMessage(Component.translatable("message.pekora_game_plat.chair.unavailable"), true);
    }

    private static void missingChair(ServerPlayer player) {
        player.displayClientMessage(Component.translatable("message.pekora_game_plat.table.missing_chair"), true);
    }
}
