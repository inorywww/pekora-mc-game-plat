package dev.gameplat.common.world.table;

import net.minecraft.world.phys.shapes.BooleanOp;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/** 长圆桌两种轴向的碰撞和选框。与模型相同，以桌心为原点，16 个单位为一格。 */
final class LongTableShape {
    private static final VoxelShape[][] EAST_WEST = build(false);
    private static final VoxelShape[][] NORTH_SOUTH = build(true);

    private LongTableShape() {}

    static VoxelShape cell(int x, int z, boolean swapped) {
        return swapped ? NORTH_SOUTH[z][x] : EAST_WEST[x][z];
    }

    private static VoxelShape[][] build(boolean swapped) {
        // 每列由下层整板和上层扶手组成。桌面高 16，扶手比桌面高 1。
        var table = strip(swapped, -24, 24, 24, 21);
        for (int side : new int[] {-1, 1}) {
            table = Shapes.or(table,
                    strip(swapped, side * 24, side * 27, 22, 18),
                    strip(swapped, side * 27, side * 30, 20, 16),
                    strip(swapped, side * 30, side * 33, 18, 13),
                    strip(swapped, side * 33, side * 36, 15, 9),
                    strip(swapped, side * 36, side * 38, 12, 5),
                    strip(swapped, side * 38, side * 40, 8, 0));
            int x = side * 18;
            table = Shapes.or(table, box(swapped, x - 6, 0, -7, x + 6, 2, 7),
                    box(swapped, x - 5, 2, -5, x + 5, 3, 5),
                    box(swapped, x - 4, 3, -4, x + 4, 11, 4),
                    box(swapped, x - 6, 11, -6, x + 6, 13, 6));
        }
        var cells = new VoxelShape[5][3];
        for (int x = -2; x <= 2; x++) {
            for (int z = -1; z <= 1; z++) {
                // 只切分水平占地，避免裁掉 Y=17 的扶手。
                int dx = swapped ? z : x, dz = swapped ? x : z;
                cells[x + 2][z + 1] = Shapes.join(table.move(-dx, 0, -dz),
                        Shapes.box(0, 0, 0, 1, 17 / 16d, 1), BooleanOp.AND);
            }
        }
        return cells;
    }

    private static VoxelShape strip(boolean swap, int a, int b, int outer, int inner) {
        int x = Math.min(a, b), end = Math.max(a, b);
        return Shapes.or(box(swap, x, 13, -outer, end, 16, outer),
                box(swap, x, 16, -outer, end, 17, -inner), box(swap, x, 16, inner, end, 17, outer));
    }

    private static VoxelShape box(boolean swap, int x, int y, int z, int endX, int endY, int endZ) {
        double left = (x + 8) / 16d, right = (endX + 8) / 16d;
        double front = (z + 8) / 16d, back = (endZ + 8) / 16d;
        return swap ? Shapes.box(front, y / 16d, left, back, endY / 16d, right)
                : Shapes.box(left, y / 16d, front, right, endY / 16d, back);
    }
}
