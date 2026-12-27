package dev.gameplat.common.world.seat;

import net.minecraft.core.Direction;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.shapes.BooleanOp;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.EnumMap;
import java.util.Map;

final class ChairShape {
    private static final Map<Direction, VoxelShape> SHAPES = buildShapes(north());
    private static final Map<Direction, VoxelShape> CORNERS = buildShapes(diagonal(SHAPES.get(Direction.NORTH)));

    private ChairShape() {}

    static VoxelShape facing(Direction facing) {
        return SHAPES.get(facing);
    }

    static VoxelShape facing(Direction facing, boolean diagonal) {
        return diagonal ? CORNERS.get(facing) : facing(facing);
    }

    private static VoxelShape north() {
        // 北向椅的靠背在南侧。坐垫止于立柱前沿，两根横档中间可以点穿。
        return Shapes.or(
                box(1, 8, 1, 15, 9, 15), box(1, 9, 1, 15, 10, 13),
                box(2, 0, 2, 4, 8, 4), box(12, 0, 2, 14, 8, 4),
                box(2, 0, 12, 4, 8, 14), box(12, 0, 12, 14, 8, 14),
                box(1, 9, 13, 3, 16, 15), box(13, 9, 13, 15, 16, 15),
                box(3, 10, 13, 13, 11, 15), box(3, 14, 13, 13, 16, 15));
    }

    /** 与家具导出脚本共用 0.8 水平比例。反向采样旋转后的体素中心，保留椅脚与靠背空隙。 */
    private static VoxelShape diagonal(VoxelShape original) {
        var shape = Shapes.empty();
        double scale = 0.8 * Math.sqrt(2);
        for (AABB part : original.toAabbs()) {
            for (int x = 0; x < 16; x++) {
                for (int z = 0; z < 16; z++) {
                    double sourceX = (8 + (x + z - 15) / scale) / 16;
                    double sourceZ = (8 + (z - x) / scale) / 16;
                    if (sourceX < part.minX || sourceX >= part.maxX || sourceZ < part.minZ || sourceZ >= part.maxZ) {
                        continue;
                    }
                    var column = Shapes.box(x / 16.0, part.minY, z / 16.0,
                            (x + 1) / 16.0, part.maxY, (z + 1) / 16.0);
                    shape = Shapes.joinUnoptimized(shape, column, BooleanOp.OR);
                }
            }
        }
        return shape.optimize();
    }

    private static Map<Direction, VoxelShape> buildShapes(VoxelShape north) {
        var shapes = new EnumMap<Direction, VoxelShape>(Direction.class);
        shapes.put(Direction.NORTH, north);
        for (Direction d = Direction.NORTH; d != Direction.WEST; d = d.getClockWise()) {
            VoxelShape rotated = Shapes.empty();
            for (AABB box : shapes.get(d).toAabbs()) {
                rotated = Shapes.joinUnoptimized(rotated, Shapes.box(1 - box.maxZ, box.minY, box.minX,
                        1 - box.minZ, box.maxY, box.maxX), BooleanOp.OR);
            }
            shapes.put(d.getClockWise(), rotated.optimize());
        }
        return shapes;
    }

    private static VoxelShape box(int x, int y, int z, int endX, int endY, int endZ) {
        return Shapes.box(x / 16.0, y / 16.0, z / 16.0, endX / 16.0, endY / 16.0, endZ / 16.0);
    }
}
