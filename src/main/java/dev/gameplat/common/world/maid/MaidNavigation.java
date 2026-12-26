package dev.gameplat.common.world.maid;

import dev.gameplat.common.world.seat.SeatEntity;
import dev.gameplat.common.world.table.ActiveMatches;
import dev.gameplat.common.world.table.TableBlockEntity;
import dev.gameplat.common.world.table.TableMaids;
import dev.gameplat.common.world.table.TableSeats;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.ai.memory.WalkTarget;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.function.Function;
import java.util.function.Predicate;

/** 寻路只选择目的地。到达椅子旁、挂载成功并再次通过桌心校验后才入房。 */
final class MaidNavigation {
    static final int RANGE = 8;

    private MaidNavigation() {}

    record Candidate(BlockPos center, TableSeats.Seat seat) {}

    static boolean choose(Vec3 origin, List<Candidate> candidates, Predicate<Candidate> approach) {
        return candidates.stream().filter(c -> c.center().distToCenterSqr(origin) <= RANGE * RANGE)
                .sorted(Comparator.comparingDouble((Candidate c) -> c.center().distToCenterSqr(origin))
                        .thenComparing(Candidate::center)
                        .thenComparingDouble(c -> c.seat().chair().distToCenterSqr(origin))
                        .thenComparingInt(c -> c.seat().index()))
                .anyMatch(approach);
    }

    /** 返回本次是否在本桌等座或前往有效目标。路被挡住时也应原地等待，不能传送给主人。 */
    static boolean seek(ServerLevel level, Mob mob, Function<Level, SeatEntity> create) {
        var origin = mob.blockPosition();
        var options = new ArrayList<Candidate>();
        // 缺椅或等待重载时仍有唯一原席。被电脑接替的原实体也必须等本局结束。
        for (var table : ActiveMatches.loadedTables()) {
            if (table.isRemoved()) continue;
            var match = table.activeSeats().orElse(null);
            if (match == null || match.seatOf(mob.getUUID()).isEmpty()) continue;
            if (table.getLevel() == level) add(options, table, mob);
            choose(mob.position(), options, target -> approach(level, mob, target, create));
            return table.getLevel() == level && table.getBlockPos().distToCenterSqr(mob.position()) <= RANGE * RANGE;
        }
        // 最多跨 3×3 个区块，只取已加载的方块实体，不扫描每个方块或加载邻区。
        for (int x = (origin.getX() - RANGE) >> 4; x <= (origin.getX() + RANGE) >> 4; x++) {
            for (int z = (origin.getZ() - RANGE) >> 4; z <= (origin.getZ() + RANGE) >> 4; z++) {
                var chunk = level.getChunkSource().getChunkNow(x, z);
                if (chunk == null) continue;
                for (var block : chunk.getBlockEntities().values()) {
                    if (block instanceof TableBlockEntity table && !table.isRemoved() && !table.hasActiveMatch()
                            && !table.hasBlockedCorruptSnapshot()) add(options, table, mob);
                }
            }
        }
        choose(mob.position(), options, target -> approach(level, mob, target, create));
        return !options.isEmpty();
    }

    private static void add(List<Candidate> options, TableBlockEntity table, Mob mob) {
        var center = table.getBlockPos();
        if (center.distToCenterSqr(mob.position()) > RANGE * RANGE) return;
        var chairs = TableMaids.chairs(mob.level(), center);
        int mask = TableMaids.availableMask(table, chairs, null);
        var match = table.activeSeats().orElse(null);
        for (var chair : chairs) {
            if (!mob.isWithinRestriction(chair.chair()) || (mask & (1 << chair.index())) == 0) continue;
            if (match == null ? table.room().canJoinMaid(chair.index(), mask)
                    : TableMaids.boundTo(match, mob.getUUID(), chair.index())) {
                options.add(new Candidate(center, chair));
            }
        }
    }

    private static boolean approach(ServerLevel level, Mob mob, Candidate candidate, Function<Level, SeatEntity> create) {
        var seat = candidate.seat();
        if (!level.getEntitiesOfClass(SeatEntity.class, new AABB(seat.chair()), SeatEntity::isVehicle).isEmpty()) {
            return false;
        }
        var head = seat.chair().above();
        if (!level.getBlockState(head).getCollisionShape(level, head).isEmpty()) return false;
        Direction front = seat.facing();
        var sides = List.of(front.getOpposite(), front.getClockWise(), front.getCounterClockWise());
        var stands = sides.stream().map(seat.chair()::relative).filter(level::hasChunkAt)
                .filter(mob::isWithinRestriction).sorted(Comparator.comparingDouble(p -> p.distToCenterSqr(mob.position())))
                .toList();
        for (var pos : stands) {
            // 只在已走到椅背或侧面的相邻格时才乘坐，隔墙、上下层和不可达的近似路径都不算。
            if (pos.equals(mob.blockPosition()) && mob.position().distanceToSqr(Vec3.atBottomCenterOf(pos)) < 0.6) {
                if (!(level.getBlockEntity(candidate.center()) instanceof TableBlockEntity table)) return false;
                var mount = create.apply(level);
                if (mount == null || !mount.seatMaid(mob, table, seat)) return false;
                mob.getBrain().eraseMemory(MemoryModuleType.WALK_TARGET);
                mob.getBrain().eraseMemory(MemoryModuleType.PATH);
                return true;
            }
            var path = mob.getNavigation().createPath(pos, 0);
            if (path == null || !path.canReach() || !pos.equals(path.getTarget())) continue;
            mob.getBrain().setMemory(MemoryModuleType.WALK_TARGET, new WalkTarget(pos, 0.7f, 0));
            if (mob.getNavigation().moveTo(path, 0.7)) return true;
        }
        return false;
    }
}
