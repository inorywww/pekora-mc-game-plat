package dev.gameplat.common.world.table;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.entity.BlockEntityType.BlockEntitySupplier;
import net.minecraft.world.level.block.state.BlockState;

import javax.annotation.Nullable;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.phys.BlockHitResult;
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
    @SuppressWarnings("deprecation")
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player,
                                 InteractionHand hand, BlockHitResult hit) {
        return TableBlock.showInfo(level, pos, player);
    }

    // 桌心和外围共用入口。只在服务端统计，避免客户端重复提示或显示过期椅位。
    static InteractionResult showInfo(Level level, BlockPos center, Player player) {
        if (!(level.getBlockState(center).getBlock() instanceof TableBlock table)) {
            return InteractionResult.PASS;
        }
        if (!level.isClientSide) {
            if (player instanceof ServerPlayer viewer
                    && level.getBlockEntity(center) instanceof TableBlockEntity entity) {
                if (entity.hasBlockedCorruptSnapshot()) {
                    viewer.displayClientMessage(entity.corruptSnapshotMessage(), true);
                    return InteractionResult.sidedSuccess(false);
                }
                RoomViews.inspect(viewer, entity);
                if (entity.hasActiveMatch()) {
                    return InteractionResult.sidedSuccess(false);
                }
            }
            int seats = TableSeats.at(level, center).size();
            player.displayClientMessage(Component.translatable(
                    "message.pekora_game_plat.table.info", table.getName(), seats), true);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    public TableBlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return factory.create(pos, state);
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state,
                                                                  BlockEntityType<T> type) {
        if (level.isClientSide) return null;
        return (lvl, pos, blockState, blockEntity) -> {
            if (blockEntity instanceof TableBlockEntity table) table.serverTick();
        };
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
            if (level.getBlockEntity(pos) instanceof TableBlockEntity entity) {
                entity.clearMatchOnBreak();
            }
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
