package dev.gameplat.common.world.table;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.entity.BlockEntityType.BlockEntitySupplier;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

public final class TableBlock extends HorizontalDirectionalBlock implements EntityBlock {
    private final BlockEntitySupplier<TableBlockEntity> factory;

    public TableBlock(Properties properties, BlockEntitySupplier<TableBlockEntity> factory) {
        super(properties);
        this.factory = factory;
        registerDefaultState(defaultBlockState().setValue(FACING, Direction.NORTH));
    }

    @Override
    public TableBlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return factory.create(pos, state);
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
    }

    @Override
    @SuppressWarnings("deprecation")
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return RoundTableShape.CENTER;
    }

    @Override
    @SuppressWarnings("deprecation")
    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState next, boolean moving) {
        // Forge 取消放置时会逐格恢复快照，此时联动拆桌会干扰恢复。
        if (!level.isClientSide && !level.restoringBlockSnapshots && !next.is(this)) {
            int r = TableSpaceBlock.RADIUS;
            for (BlockPos cell : BlockPos.betweenClosed(pos.offset(-r, 0, -r), pos.offset(r, 0, r))) {
                BlockState part = level.getBlockState(cell);
                if (part.getBlock() instanceof TableSpaceBlock && TableSpaceBlock.center(cell, part).equals(pos)) {
                    level.removeBlock(cell.immutable(), false);
                }
            }
        }
        super.onRemove(state, level, pos, next, moving);
    }
}
