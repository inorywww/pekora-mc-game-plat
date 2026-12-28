package dev.gameplat.common.world.table.layout;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;

/** 以中心格为原点的矩形占地。默认正面朝北，转向东西时交换两轴。 */
public record TableFootprint(int halfWidth, int halfDepth) {
    public static final TableFootprint CARD = new TableFootprint(1, 1);
    public static final TableFootprint LONG = new TableFootprint(2, 1);

    public TableFootprint {
        if (halfWidth < 0 || halfDepth < 0) throw new IllegalArgumentException("Negative table radius");
    }

    public TableFootprint oriented(Direction front) {
        return oriented(front.getAxis());
    }

    public TableFootprint oriented(Direction.Axis axis) {
        return switch (axis) {
            case X -> halfWidth == halfDepth ? this : new TableFootprint(halfDepth, halfWidth);
            case Z -> this;
            case Y -> throw new IllegalArgumentException("Vertical table front");
        };
    }

    public BlockPos min(BlockPos center) {
        return center.offset(-halfWidth, 0, -halfDepth);
    }

    public BlockPos max(BlockPos center) {
        return center.offset(halfWidth, 0, halfDepth);
    }

    /** 与 betweenClosed 一样，保留位置时需要取 immutable()。 */
    public Iterable<BlockPos> cells(BlockPos center) {
        return BlockPos.betweenClosed(min(center), max(center));
    }
}
