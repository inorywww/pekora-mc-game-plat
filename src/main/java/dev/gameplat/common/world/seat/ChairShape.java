package dev.gameplat.common.world.seat;

import net.minecraft.core.Direction;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.EnumMap;
import java.util.Map;

final class ChairShape {
    private static final Map<Direction, VoxelShape> SHAPES = buildShapes();

    private ChairShape() {}

    static VoxelShape facing(Direction facing) {
        return SHAPES.get(facing);
    }

    private static Map<Direction, VoxelShape> buildShapes() {
        // 北向椅的靠背在南侧。坐垫止于立柱前沿，两根横档中间可以点穿。
        VoxelShape north = Shapes.or(
                box(1, 8, 1, 15, 9, 15), box(1, 9, 1, 15, 10, 13),
                box(2, 0, 2, 4, 8, 4), box(12, 0, 2, 14, 8, 4),
                box(2, 0, 12, 4, 8, 14), box(12, 0, 12, 14, 8, 14),
                box(1, 9, 13, 3, 16, 15), box(13, 9, 13, 15, 16, 15),
                box(3, 10, 13, 13, 11, 15), box(3, 14, 13, 13, 16, 15));
        var shapes = new EnumMap<Direction, VoxelShape>(Direction.class);
        shapes.put(Direction.NORTH, north);
        for (Direction d = Direction.NORTH; d != Direction.WEST; d = d.getClockWise()) {
            VoxelShape rotated = Shapes.empty();
            for (AABB box : shapes.get(d).toAabbs()) {
                rotated = Shapes.or(rotated, Shapes.box(1 - box.maxZ, box.minY, box.minX,
                        1 - box.minZ, box.maxY, box.maxX));
            }
            shapes.put(d.getClockWise(), rotated);
        }
        return shapes;
    }

    private static VoxelShape box(int x, int y, int z, int endX, int endY, int endZ) {
        return Shapes.box(x / 16.0, y / 16.0, z / 16.0, endX / 16.0, endY / 16.0, endZ / 16.0);
    }
}
