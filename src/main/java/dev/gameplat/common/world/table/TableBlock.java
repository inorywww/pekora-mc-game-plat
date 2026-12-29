package dev.gameplat.common.world.table;

import dev.gameplat.common.world.table.layout.TableLayout;
import dev.gameplat.common.world.table.layout.TableLayouts;
import dev.gameplat.engine.GameDefinition;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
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
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.function.BiConsumer;
import javax.annotation.Nullable;

public final class TableBlock extends HorizontalDirectionalBlock implements EntityBlock {
    private final GameDefinition game;
    private final TableLayout layout;
    private final BlockEntitySupplier<TableBlockEntity> factory;
    private final BiConsumer<ServerPlayer, TableBlockEntity> onInspect;

    public TableBlock(Properties properties, GameDefinition game, BlockEntitySupplier<TableBlockEntity> factory,
                      BiConsumer<ServerPlayer, TableBlockEntity> onInspect) {
        super(properties);
        this.game = game;
        this.layout = TableLayouts.forGame(game);
        this.factory = factory;
        this.onInspect = onInspect;
        registerDefaultState(defaultBlockState().setValue(FACING, Direction.NORTH));
    }

    TableLayout layout() {
        return layout;
    }

    public GameDefinition game() {
        return game;
    }

    @Override
    @SuppressWarnings("deprecation")
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player,
                                 InteractionHand hand, BlockHitResult hit) {
        return TableBlock.inspectTable(level, pos, player);
    }

    // 桌心和外围共用房间入口，椅位状态只在房间面板展示。
    static InteractionResult inspectTable(Level level, BlockPos center, Player player) {
        if (!(level.getBlockState(center).getBlock() instanceof TableBlock table)) {
            return InteractionResult.PASS;
        }
        if (!level.isClientSide && player instanceof ServerPlayer viewer
                && level.getBlockEntity(center) instanceof TableBlockEntity entity) {
            if (entity.hasBlockedCorruptSnapshot()) {
                viewer.displayClientMessage(entity.corruptSnapshotMessage(), true);
            } else {
                table.onInspect.accept(viewer, entity);
            }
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
        // 原版放置后还会应用物品的 BlockStateTag。净空检查和外围摆放必须使用相同朝向。
        var front = context.getHorizontalDirection().getOpposite();
        var tag = context.getItemInHand().getTagElement("BlockStateTag");
        if (tag != null) front = FACING.getValue(tag.getString(FACING.getName())).orElse(front);
        return defaultBlockState().setValue(FACING, front);
    }

    @Override
    @SuppressWarnings("deprecation")
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return TableCell.atOffset(layout.footprint(), state.getValue(FACING).getAxis(), 0, 0).shape();
    }

    @Override
    @SuppressWarnings("deprecation")
    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState next, boolean moving) {
        // Forge 取消放置时会逐格恢复快照，此时联动拆桌会干扰恢复。
        if (!level.isClientSide && !level.restoringBlockSnapshots && !next.is(this)) {
            if (level.getBlockEntity(pos) instanceof TableBlockEntity entity) {
                entity.clearMatchOnBreak();
            }
            var footprint = layout.footprint().oriented(state.getValue(FACING));
            for (BlockPos cell : footprint.cells(pos)) {
                BlockState part = level.getBlockState(cell);
                if (part.getBlock() instanceof TableSpaceBlock && TableSpaceBlock.center(cell, part).equals(pos)) {
                    level.removeBlock(cell.immutable(), false);
                }
            }
        }
        super.onRemove(state, level, pos, next, moving);
    }
}
