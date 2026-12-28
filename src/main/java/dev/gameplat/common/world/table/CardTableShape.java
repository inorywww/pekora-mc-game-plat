package dev.gameplat.common.world.table;

import dev.gameplat.common.world.table.layout.TableFootprint;
import net.minecraft.world.phys.shapes.BooleanOp;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/** 以桌心方块为基准，每格 16 个模型单位。服务端无需加载客户端模型。 */
final class CardTableShape {
    private static final VoxelShape[][] CELLS = buildCells();

    private CardTableShape() {}

    static VoxelShape cell(int x, int z) {
        return CELLS[x][z];
    }

    private static VoxelShape[][] buildCells() {
        // 三个矩形的并集正好拼成五段切角桌面。四个朝向的轮廓相同。
        VoxelShape table = Shapes.or(box(-10, 13, -14, 26, 15, 30),
                box(-12, 13, -12, 28, 15, 28), box(-14, 13, -10, 30, 15, 26));
        int[] centers = {-9, 25};
        for (int x : centers) {
            table = Shapes.or(table,
                    box(x - 1, 10.75, -7, x + 1, 13, 23),
                    box(-7, 10.75, x - 1, 23, 13, x + 1),
                    box(x - 1.06, 10, -7.06, x + 1.06, 10.75, 23.06),
                    box(-7.06, 10, x - 1.06, 23.06, 10.75, x + 1.06));
            for (int z : centers) {
                table = Shapes.or(table, leg(x, z));
            }
        }

        int x = TableFootprint.CARD.halfWidth();
        int z = TableFootprint.CARD.halfDepth();
        VoxelShape[][] cells = new VoxelShape[2 * x + 1][2 * z + 1];
        for (int dx = -x; dx <= x; dx++) {
            for (int dz = -z; dz <= z; dz++) {
                // 移到当前格的局部坐标系，只保留落在这一格内的部分。
                cells[dx + x][dz + z] = Shapes.join(table.move(-dx, 0, -dz), Shapes.block(), BooleanOp.AND);
            }
        }
        return cells;
    }

    private static VoxelShape leg(int x, int z) {
        // 角扣比桌腿再向外一格模型单位，牌堆所在的中央平面仍是 Y=15。
        int pinX = x + Integer.signum(x - 8), pinZ = z + Integer.signum(z - 8);
        return Shapes.or(box(x - 2, 0, z - 2, x + 2, 1.5, z + 2),
                box(x - 1.875, 1.5, z - 1.875, x + 1.875, 2.25, z + 1.875),
                box(x - 1.75, 2.25, z - 1.75, x + 1.75, 8.5, z + 1.75),
                box(x - 2, 8.5, z - 2, x + 2, 10, z + 2),
                box(x - 2.25, 10, z - 2.25, x + 2.25, 13, z + 2.25),
                box(pinX - 1.25, 15, pinZ - 1.25, pinX + 1.25, 15.75, pinZ + 1.25));
    }

    private static VoxelShape box(double x, double y, double z, double endX, double endY, double endZ) {
        return Shapes.box(x / 16, y / 16, z / 16, endX / 16, endY / 16, endZ / 16);
    }
}
