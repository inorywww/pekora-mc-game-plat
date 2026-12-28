package dev.gameplat.common.world.table;

import dev.gameplat.common.world.table.layout.TableLayout.Slot;
import dev.gameplat.common.world.table.layout.TableLayouts;
import dev.gameplat.engine.GameDefinition;
import dev.gameplat.engine.registry.BuiltInGames;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.Optional;
import java.util.function.Function;
import java.util.function.Predicate;

/** 当前 3×3 桌型的物理椅位。游戏人数和行动顺序由各自的规则决定。 */
public final class TableSeats {
    // 只探测已注册布局中出现过的偏移。按朝向反查归属时，现有八向各只需读一个桌心。
    private static final Map<Bearing, Set<BlockPos>> OFFSETS = indexOffsets();
    private static final List<BlockPos> ALL_OFFSETS = OFFSETS.values().stream().flatMap(Set::stream).distinct().toList();

    private static Map<Bearing, Set<BlockPos>> indexOffsets() {
        Map<Bearing, Set<BlockPos>> offsets = new HashMap<>();
        for (var game : BuiltInGames.REGISTRY.definitions()) {
            var layout = TableLayouts.forGame(game);
            for (var front : Direction.Plane.HORIZONTAL) {
                for (var slot : layout.slots(front)) {
                    var bearing = new Bearing(slot.facing(), slot.diagonal());
                    offsets.computeIfAbsent(bearing, key -> new HashSet<>()).add(slot.offset());
                }
            }
        }
        return offsets;
    }

    private TableSeats() {}

    public static int capacity(GameDefinition game) {
        return BuiltInGames.chairs(game.id()).size();
    }

    /** 角椅相对原 facing 顺时针偏转 45°。保留原有四向方块状态、椅号与旧存档的含义。 */
    public record Bearing(Direction facing, boolean diagonal) {
        public float yaw() {
            return facing.toYRot() + (diagonal ? 45f : 0f);
        }

        public static Bearing fromYaw(float yaw) {
            int octant = Math.floorMod(Math.round(yaw / 45f), 360 / 45);
            return new Bearing(Direction.from2DDataValue(octant / 2), octant % 2 != 0);
        }

        /** 四角的相邻格都在桌面之外。先选椅背两侧，再选通往正位的两个空隙。 */
        public List<Direction> approaches() {
            return diagonal
                    ? List.of(facing.getOpposite(), facing.getCounterClockWise(), facing, facing.getClockWise())
                    : List.of(facing.getOpposite(), facing.getClockWise(), facing.getCounterClockWise());
        }
    }

    public record Seat(int index, BlockPos chair, Direction facing, boolean diagonal) {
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
        return placementFacing(chair, looking, yaw, center -> slotsAt(level, center));
    }

    static Bearing placementFacing(BlockPos chair, Direction looking, float yaw,
                                   Function<BlockPos, List<Slot>> slotsAt) {
        var aim = Bearing.fromYaw(yaw);
        Bearing only = null;
        boolean multiple = false;
        for (var offset : ALL_OFFSETS) {
            var bearing = bearingAt(slotsAt.apply(chair.subtract(offset)), offset);
            if (bearing == null) continue;
            // 多桌时只选视线对准的桌子。没有对准时仍按原来的四向规则放独立椅。
            if (bearing.equals(aim)) return bearing;
            if (only != null) multiple = true;
            only = bearing;
        }
        return only != null && !multiple ? only : new Bearing(looking, false);
    }

    private static List<Slot> slotsAt(BlockGetter level, BlockPos center) {
        if (level instanceof Level world && !world.hasChunkAt(center)) return List.of();
        var state = level.getBlockState(center);
        return state.getBlock() instanceof TableBlock table
                ? table.layout().slots(state.getValue(TableBlock.FACING)) : List.of();
    }

    private static Bearing bearingAt(List<Slot> slots, BlockPos offset) {
        for (var slot : slots) {
            if (slot.offset().equals(offset)) return new Bearing(slot.facing(), slot.diagonal());
        }
        return null;
    }

    public static Optional<BlockPos> ownerOf(BlockGetter level, BlockPos chair) {
        BlockState state = level.getBlockState(chair);
        if (!(state.getBlock() instanceof Chair block)) return Optional.empty();
        // 仅放置时自动找桌。拆桌后保持椅子原朝向，避免自动转给另一桌。
        var bearing = block.bearing(state);
        return ownerOf(chair, bearing, center -> slotsAt(level, center));
    }

    static Optional<BlockPos> ownerOf(BlockPos chair, Bearing bearing, Function<BlockPos, List<Slot>> slotsAt) {
        BlockPos owner = null;
        for (var offset : OFFSETS.getOrDefault(bearing, Set.of())) {
            var center = chair.subtract(offset);
            if (!bearing.equals(bearingAt(slotsAt.apply(center), offset))) continue;
            if (owner != null) return Optional.empty();
            owner = center;
        }
        return Optional.ofNullable(owner);
    }

    public static List<Seat> at(BlockGetter level, BlockPos center) {
        BlockState table = level.getBlockState(center);
        if (!(table.getBlock() instanceof TableBlock block)) return List.of();
        return at(center, table.getValue(TableBlock.FACING), block.game(), chair -> {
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
        return at(center, front, game, chair -> true);
    }

    static List<Seat> at(BlockPos center, Direction front, GameDefinition game, Predicate<BlockPos> belongsToTable) {
        var layout = TableLayouts.forGame(game);
        var slots = layout.slots(front);
        List<Seat> seats = new ArrayList<>(slots.size());
        for (int rank = 0; rank < slots.size(); rank++) {
            var slot = slots.get(rank);
            var chair = center.offset(slot.offset());
            if (belongsToTable.test(chair)) {
                seats.add(new Seat(layout.order().at(rank), chair, slot.facing(), slot.diagonal()));
            }
        }
        return List.copyOf(seats);
    }
}
