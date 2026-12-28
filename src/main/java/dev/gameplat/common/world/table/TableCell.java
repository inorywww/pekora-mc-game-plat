package dev.gameplat.common.world.table;

import dev.gameplat.common.world.table.layout.TableFootprint;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/** 已按正面转向的占地与世界 X、Z 方向上的非负格号。旧存档两轴都以 (1,1) 为中心。 */
record TableCell(TableFootprint area, int x, int z) {
    static TableCell atOffset(TableFootprint footprint, Direction.Axis axis, int dx, int dz) {
        var area = footprint.oriented(axis);
        return new TableCell(area, dx + area.halfWidth(), dz + area.halfDepth());
    }

    BlockPos center(BlockPos pos) {
        return pos.offset(area.halfWidth() - x, 0, area.halfDepth() - z);
    }

    boolean valid() {
        return x >= 0 && x <= area.halfWidth() * 2 && z >= 0 && z <= area.halfDepth() * 2;
    }

    // 原版模型每轴最多跨三格，长桌端盖由两端正中的占位块各画一份。
    boolean rendersEnd() {
        return area.halfWidth() == 2 && Math.abs(x - 2) == 2 && z == 1
                || area.halfDepth() == 2 && Math.abs(z - 2) == 2 && x == 1;
    }

    VoxelShape shape() {
        // 加载方块状态时会枚举全部属性组合，包含短轴上不可能放置的格号。
        if (!valid()) return Shapes.empty();
        return area.equals(TableFootprint.CARD) ? CardTableShape.cell(x, z)
                : LongTableShape.cell(x, z, area.halfDepth() == 2);
    }
}
