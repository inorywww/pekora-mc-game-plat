package dev.gameplat.common.world.table;

import dev.gameplat.engine.GameDefinition;
import dev.gameplat.engine.games.colorcards.rules.ColorCards;
import dev.gameplat.engine.room.ChairOrder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.Function;
import java.util.function.Predicate;

/** 当前 3×3 桌型的物理椅位。游戏人数和行动顺序由各自的规则决定。 */
public final class TableSeats {
    public static final int CAPACITY = ChairOrder.CAPACITY;
    private static final int DISTANCE = TableSpaceBlock.RADIUS + 1;

    private TableSeats() {}

    public static int capacity(GameDefinition game) {
        return ColorCards.GAME.equals(game) ? CAPACITY : ChairOrder.SIDES;
    }

    /** 角椅相对原 facing 顺时针偏转 45°。保留原有四向方块状态、椅号与旧存档的含义。 */
    public record Bearing(Direction facing, boolean diagonal) {
        public float yaw() {
            return facing.toYRot() + (diagonal ? 45f : 0f);
        }

        public static Bearing fromYaw(float yaw) {
            int octant = Math.floorMod(Math.round(yaw / 45f), CAPACITY);
            return new Bearing(Direction.from2DDataValue(octant / 2), octant % 2 != 0);
        }

        BlockPos centerFrom(BlockPos chair) {
            var center = chair.relative(facing, DISTANCE);
            return diagonal ? center.relative(facing.getClockWise(), DISTANCE) : center;
        }

        /** 四角的相邻格都在桌面之外。先选椅背两侧，再选通往正位的两个空隙。 */
        public List<Direction> approaches() {
            return diagonal
                    ? List.of(facing.getOpposite(), facing.getCounterClockWise(), facing, facing.getClockWise())
                    : List.of(facing.getOpposite(), facing.getClockWise(), facing.getCounterClockWise());
        }
    }

    public record Seat(int index, BlockPos chair, Direction facing) {
        public boolean diagonal() {
            return index >= ChairOrder.SIDES;
        }

        public Bearing bearing() {
            return new Bearing(facing, diagonal());
        }

        public float yaw() {
            return bearing().yaw();
        }
    }

    public interface Chair {
        Bearing bearing(BlockState state);
    }

    public static Bearing placementFacing(BlockGetter level, BlockPos chair, Direction looking, float yaw) {
        return placementFacing(chair, looking, yaw, center -> gameAt(level, center));
    }

    static Bearing placementFacing(BlockPos chair, Direction looking, float yaw, Function<BlockPos, GameDefinition> gameAt) {
        var aim = Bearing.fromYaw(yaw);
        Bearing only = null;
        boolean multiple = false;
        for (int i = 0; i < CAPACITY; i++) {
            var bearing = Bearing.fromYaw(i * 45f);
            if (!supports(gameAt.apply(bearing.centerFrom(chair)), bearing)) continue;
            // 多桌时只选视线对准的桌子。没有对准时仍按原来的四向规则放独立椅。
            if (bearing.equals(aim)) return bearing;
            if (only != null) multiple = true;
            only = bearing;
        }
        return only != null && !multiple ? only : new Bearing(looking, false);
    }

    private static GameDefinition gameAt(BlockGetter level, BlockPos center) {
        if (level instanceof Level world && !world.hasChunkAt(center)) return null;
        return level.getBlockState(center).getBlock() instanceof TableBlock table ? table.game() : null;
    }

    private static boolean supports(GameDefinition game, Bearing bearing) {
        return game != null && (!bearing.diagonal() || capacity(game) > ChairOrder.SIDES);
    }

    public static Optional<BlockPos> ownerOf(BlockGetter level, BlockPos chair) {
        BlockState state = level.getBlockState(chair);
        if (!(state.getBlock() instanceof Chair block)) return Optional.empty();
        // 仅放置时自动找桌。拆桌后保持椅子原朝向，避免自动转给另一桌。
        var bearing = block.bearing(state);
        var center = bearing.centerFrom(chair);
        return supports(gameAt(level, center), bearing) ? Optional.of(center) : Optional.empty();
    }

    public static List<Seat> at(BlockGetter level, BlockPos center) {
        BlockState table = level.getBlockState(center);
        if (!(table.getBlock() instanceof TableBlock block)) return List.of();
        return at(center, table.getValue(TableBlock.FACING), capacity(block.game()), chair -> {
            if (level instanceof Level world && !world.hasChunkAt(chair)) return false;
            return ownerOf(level, chair).filter(center::equals).isPresent();
        });
    }

    public static boolean allLoaded(Level level, BlockPos center) {
        if (!level.hasChunkAt(center)) return false;
        var state = level.getBlockState(center);
        return state.getBlock() instanceof TableBlock block
                && positions(center, state.getValue(TableBlock.FACING), block.game()).stream()
                .allMatch(seat -> level.hasChunkAt(seat.chair()));
    }

    /** 从桌子正面顺时针枚举候选位置，缺椅时保留空号。 */
    public static List<Seat> positions(BlockPos center, Direction front, GameDefinition game) {
        return at(center, front, capacity(game), chair -> true);
    }

    static List<Seat> at(BlockPos center, Direction front, Predicate<BlockPos> belongsToTable) {
        return at(center, front, ChairOrder.SIDES, belongsToTable);
    }

    private static List<Seat> at(BlockPos center, Direction front, int capacity, Predicate<BlockPos> belongsToTable) {
        List<Seat> seats = new ArrayList<>(capacity);
        Direction side = front;
        for (int index = 0; index < ChairOrder.SIDES; index++) {
            BlockPos chair = center.relative(side, DISTANCE);
            if (belongsToTable.test(chair)) seats.add(new Seat(index, chair, side.getOpposite()));
            if (capacity > ChairOrder.SIDES) {
                BlockPos corner = chair.relative(side.getClockWise(), DISTANCE);
                if (belongsToTable.test(corner)) {
                    seats.add(new Seat(index + ChairOrder.SIDES, corner, side.getOpposite()));
                }
            }
            side = side.getClockWise();
        }
        return List.copyOf(seats);
    }
}
