package dev.gameplat.common.world.table;

import dev.gameplat.common.world.table.layout.TableFootprint;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/** 外围各格负责占位、碰撞和定位桌心。长桌两端还负责绘制端盖。 */
public final class TableSpaceBlock extends Block {
    private static final BooleanProperty LONG = BooleanProperty.create("long_table");
    private static final IntegerProperty X = IntegerProperty.create("x", 0, TableFootprint.LONG.halfWidth() * 2);
    private static final IntegerProperty Z = IntegerProperty.create("z", 0, TableFootprint.LONG.halfWidth() * 2);

    public TableSpaceBlock(Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(LONG, false)
                .setValue(BlockStateProperties.HORIZONTAL_AXIS, Direction.Axis.Z));
    }

    @Override
    @SuppressWarnings("deprecation")
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player,
                                 InteractionHand hand, BlockHitResult hit) {
        var cell = cell(state);
        var center = cell.center(pos);
        return belongsTo(cell, level.getBlockState(center))
                ? TableBlock.inspectTable(level, center, player) : InteractionResult.PASS;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        // 旧方桌没有 long_table，读档时沿用默认 false，x/z/axis 含义不变。
        builder.add(X, Z, LONG, BlockStateProperties.HORIZONTAL_AXIS);
    }

    BlockState atOffset(TableFootprint footprint, int dx, int dz, Direction.Axis axis) {
        var cell = TableCell.atOffset(footprint, axis, dx, dz);
        if (!cell.valid()) throw new IllegalArgumentException("Outside table footprint");
        return defaultBlockState().setValue(LONG, footprint.equals(TableFootprint.LONG))
                .setValue(X, cell.x()).setValue(Z, cell.z()).setValue(BlockStateProperties.HORIZONTAL_AXIS, axis);
    }

    private static TableCell cell(BlockState state) {
        var footprint = state.getValue(LONG) ? TableFootprint.LONG : TableFootprint.CARD;
        return new TableCell(footprint.oriented(state.getValue(BlockStateProperties.HORIZONTAL_AXIS)),
                state.getValue(X), state.getValue(Z));
    }

    private static boolean belongsTo(TableCell cell, BlockState state) {
        return cell.valid() && state.getBlock() instanceof TableBlock table
                && cell.area().equals(table.layout().footprint().oriented(state.getValue(TableBlock.FACING)));
    }

    @Override
    @SuppressWarnings("deprecation")
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return cell(state).shape();
    }

    static BlockPos center(BlockPos pos, BlockState state) {
        return cell(state).center(pos);
    }

    @Override
    @SuppressWarnings("deprecation")
    public RenderShape getRenderShape(BlockState state) {
        return cell(state).rendersEnd() ? RenderShape.MODEL : RenderShape.INVISIBLE;
    }

    @Override
    public boolean onDestroyedByPlayer(BlockState state, Level level, BlockPos pos, Player player,
                                       boolean willHarvest, FluidState fluid) {
        if (level.isClientSide || !willHarvest) {
            return super.onDestroyedByPlayer(state, level, pos, player, willHarvest, fluid);
        }

        // onRemove 会连带移除桌心。提前记住桌型，成功拆除后只按桌心掉落一次。
        BlockPos center = center(pos, state);
        BlockState table = level.getBlockState(center);
        boolean removed = super.onDestroyedByPlayer(state, level, pos, player, willHarvest, fluid);
        if (removed && table.getBlock() instanceof TableBlock && !level.getBlockState(center).is(table.getBlock())) {
            Block.dropResources(table, level, pos, null, player, player.getMainHandItem());
        }
        return removed;
    }

    @Override
    @SuppressWarnings("deprecation")
    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState next, boolean moving) {
        if (!level.isClientSide && !level.restoringBlockSnapshots && !next.is(this)) {
            BlockPos center = center(pos, state);
            if (belongsTo(cell(state), level.getBlockState(center))) {
                level.removeBlock(center, false);
            }
        }
        super.onRemove(state, level, pos, next, moving);
    }
}
