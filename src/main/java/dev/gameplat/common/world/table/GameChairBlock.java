package dev.gameplat.common.world.table;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.Map;

public final class GameChairBlock extends HorizontalDirectionalBlock {
    private static final VoxelShape BASE = Shapes.or(
            box(1, 8, 1, 15, 10, 15),
            box(2, 0, 2, 4, 8, 4), box(12, 0, 2, 14, 8, 4),
            box(2, 0, 12, 4, 8, 14), box(12, 0, 12, 14, 8, 14));

    // FACING 表示坐下后看的方向，靠背始终在反面。
    private static final Map<Direction, VoxelShape> SHAPES = Map.of(
            Direction.NORTH, Shapes.or(BASE, box(1, 10, 13, 15, 16, 15)),
            Direction.EAST,  Shapes.or(BASE, box(1, 10, 1, 3, 16, 15)),
            Direction.SOUTH, Shapes.or(BASE, box(1, 10, 1, 15, 16, 3)),
            Direction.WEST,  Shapes.or(BASE, box(13, 10, 1, 15, 16, 15)));

    public GameChairBlock(Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(FACING, Direction.NORTH));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        Direction facing = TableSeats.placementFacing(context.getLevel(), context.getClickedPos(),
                context.getHorizontalDirection());
        return defaultBlockState().setValue(FACING, facing);
    }

    @Override
    @SuppressWarnings("deprecation")
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPES.get(state.getValue(FACING));
    }
}
