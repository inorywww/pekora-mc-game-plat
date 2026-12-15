package dev.gameplat.common.world.table;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/** 桌面由中心方块统一绘制，外围八格只负责占位、碰撞和定位桌心。 */
public final class TableSpaceBlock extends Block {
    static final int RADIUS = 1;
    private static final IntegerProperty X = IntegerProperty.create("x", 0, RADIUS * 2);
    private static final IntegerProperty Z = IntegerProperty.create("z", 0, RADIUS * 2);

    public TableSpaceBlock(Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_AXIS, Direction.Axis.Z));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(X, Z, BlockStateProperties.HORIZONTAL_AXIS);
    }

    // 将相对桌心的偏移 -1、0、1 编码为 0、1、2。center() 反向换算，避免误认邻桌。
    BlockState atOffset(int dx, int dz, Direction.Axis axis) {
        return defaultBlockState().setValue(X, RADIUS + dx).setValue(Z, RADIUS + dz)
                .setValue(BlockStateProperties.HORIZONTAL_AXIS, axis);
    }

    @Override
    @SuppressWarnings("deprecation")
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return RoundTableShape.edge(state.getValue(X), state.getValue(Z),
                state.getValue(BlockStateProperties.HORIZONTAL_AXIS));
    }

    static BlockPos center(BlockPos pos, BlockState state) {
        return pos.offset(RADIUS - state.getValue(X), 0, RADIUS - state.getValue(Z));
    }

    @Override
    @SuppressWarnings("deprecation")
    public RenderShape getRenderShape(BlockState state) {
        return RenderShape.INVISIBLE;
    }

    @Override
    @SuppressWarnings("deprecation")
    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState next, boolean moving) {
        if (!level.isClientSide && !level.restoringBlockSnapshots && !next.is(this)) {
            BlockPos center = center(pos, state);
            if (level.getBlockState(center).getBlock() instanceof TableBlock) {
                level.removeBlock(center, false);
            }
        }
        super.onRemove(state, level, pos, next, moving);
    }
}
