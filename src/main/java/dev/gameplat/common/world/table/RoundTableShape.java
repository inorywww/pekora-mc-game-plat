package dev.gameplat.common.world.table;

import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.shapes.BooleanOp;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/** 以桌心方块为基准，每格 16 个模型像素。服务端按这些尺寸计算碰撞，无需加载客户端模型。 */
final class RoundTableShape {
    private RoundTableShape() {}

    static final VoxelShape CENTER = Shapes.or(
            Block.box(2, 0, 2, 14, 2, 14),
            Block.box(5, 2, 5, 11, 13, 11),
            Block.box(0, 13, 0, 16, 15, 16));

    // 阶梯形桌面旋转 180° 后轮廓相同，所以四个朝向只需缓存两套形状。
    private static final VoxelShape[][] NORTH_SOUTH = buildEdges(false);
    private static final VoxelShape[][] EAST_WEST = buildEdges(true);

    static VoxelShape edge(int x, int z, Direction.Axis axis) {
        return (axis == Direction.Axis.X ? EAST_WEST : NORTH_SOUTH)[x][z];
    }

    private static VoxelShape[][] buildEdges(boolean swapAxes) {
        // 用四个重叠矩形拼出 color_cards_table.json 的七条桌面木板。
        VoxelShape top = Shapes.or(strip(9, 22, swapAxes), strip(16, 18, swapAxes),
                strip(20, 12, swapAxes), strip(22, 4, swapAxes));
        int r = TableSpaceBlock.RADIUS;
        VoxelShape[][] cells = new VoxelShape[2 * r + 1][2 * r + 1];
        for (int dx = -r; dx <= r; dx++) {
            for (int dz = -r; dz <= r; dz++) {
                // 先把桌面移到当前格的局部坐标系，再只保留落在这一格内的部分。
                cells[dx + r][dz + r] = Shapes.join(top.move(-dx, 0, -dz), Shapes.block(), BooleanOp.AND);
            }
        }
        return cells;
    }

    private static VoxelShape strip(int halfWidth, int halfDepth, boolean swapAxes) {
        int x = swapAxes ? halfDepth : halfWidth;
        int z = swapAxes ? halfWidth : halfDepth;
        return Block.box(8 - x, 13, 8 - z, 8 + x, 15, 8 + z);
    }
}
