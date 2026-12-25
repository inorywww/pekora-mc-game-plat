package dev.gameplat.common.world.table;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.Predicate;

/** 当前 3×3 桌型的物理椅位。游戏人数和行动顺序由各自的规则决定。 */
public final class TableSeats {
    /** 物理方向数，独立于玩法允许的最大人数。 */
    public static final int CAPACITY = 4;
    private static final int DISTANCE = TableSpaceBlock.RADIUS + 1;

    private TableSeats() {}

    public record Seat(int index, BlockPos chair, Direction facing) {}

    public interface Chair {
        Direction facing(BlockState state);
    }

    public static Direction placementFacing(BlockGetter level, BlockPos chair, Direction looking) {
        Direction only = null;
        for (Direction direction : Direction.Plane.HORIZONTAL) {
            BlockPos center = chair.relative(direction, DISTANCE);
            if (!(level.getBlockState(center).getBlock() instanceof TableBlock)) continue;
            // 多桌时沿玩家视线摆放，不能按遍历顺序替玩家选桌。
            if (only != null) return looking;
            only = direction;
        }
        return only == null ? looking : only;
    }

    public static Optional<BlockPos> ownerOf(BlockGetter level, BlockPos chair) {
        BlockState state = level.getBlockState(chair);
        if (!(state.getBlock() instanceof Chair block)) return Optional.empty();

        // 仅放置时自动找桌。拆桌后保持椅子原朝向，避免自动转给另一桌。
        BlockPos center = chair.relative(block.facing(state), DISTANCE);
        return level.getBlockState(center).getBlock() instanceof TableBlock
                ? Optional.of(center) : Optional.empty();
    }

    /** 从桌子正面开始顺时针编号 0～3。缺椅时保留空号，补椅不会改变其他位置的编号。 */
    public static List<Seat> at(BlockGetter level, BlockPos center) {
        BlockState table = level.getBlockState(center);
        if (!(table.getBlock() instanceof TableBlock)) return List.of();
        return at(center, table.getValue(TableBlock.FACING),
                chair -> ownerOf(level, chair).filter(center::equals).isPresent());
    }

    static List<Seat> at(BlockPos center, Direction front, Predicate<BlockPos> belongsToTable) {
        List<Seat> seats = new ArrayList<>(CAPACITY);
        Direction side = front;
        for (int index = 0; index < CAPACITY; index++) {
            BlockPos chair = center.relative(side, DISTANCE);
            if (belongsToTable.test(chair)) {
                seats.add(new Seat(index, chair, side.getOpposite()));
            }
            side = side.getClockWise();
        }
        return List.copyOf(seats);
    }
}
