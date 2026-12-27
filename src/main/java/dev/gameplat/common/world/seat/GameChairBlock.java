package dev.gameplat.common.world.seat;

import dev.gameplat.common.world.table.TableSeats;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.function.BiConsumer;
import java.util.function.Supplier;
import javax.annotation.Nullable;

public final class GameChairBlock extends HorizontalDirectionalBlock implements TableSeats.Chair {
    public static final BooleanProperty DIAGONAL = BooleanProperty.create("diagonal");
    private final Supplier<EntityType<SeatEntity>> seatType;
    private final BiConsumer<ServerPlayer, BlockPos> onSit;

    public GameChairBlock(Properties properties, Supplier<EntityType<SeatEntity>> seatType,
                          BiConsumer<ServerPlayer, BlockPos> onSit) {
        super(properties);
        this.seatType = seatType;
        this.onSit = onSit;
        registerDefaultState(defaultBlockState().setValue(FACING, Direction.NORTH).setValue(DIAGONAL, false));
    }

    @Nullable
    SeatEntity createSeat(Level level) {
        return seatType.get().create(level);
    }

    @Override
    @SuppressWarnings("deprecation")
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player,
                                 InteractionHand hand, BlockHitResult hit) {
        if (player.isShiftKeyDown()) return InteractionResult.PASS;
        if (player instanceof ServerPlayer serverPlayer) {
            onSit.accept(serverPlayer, pos);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    @SuppressWarnings("deprecation")
    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState next, boolean moving) {
        if (!level.isClientSide && !level.restoringBlockSnapshots
                && (!next.is(this) || !bearing(next).equals(bearing(state)))) {
            // 即使桌心已被移除，也只清理这把椅子上的乘坐实体。
            for (SeatEntity seat : level.getEntitiesOfClass(SeatEntity.class, new AABB(pos))) {
                seat.chairRemoved();
            }
        }
        super.onRemove(state, level, pos, next, moving);
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, DIAGONAL);
    }

    @Override
    public TableSeats.Bearing bearing(BlockState state) {
        return new TableSeats.Bearing(state.getValue(FACING), state.getValue(DIAGONAL));
    }

    @Override
    @SuppressWarnings("deprecation")
    public BlockState mirror(BlockState state, Mirror mirror) {
        if (mirror == Mirror.NONE || !state.getValue(DIAGONAL)) return super.mirror(state, mirror);
        // 镜像将顺时针偏角变成逆时针，基准方向需再退一格。
        return state.setValue(FACING, mirror.mirror(state.getValue(FACING)).getCounterClockWise());
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        var bearing = TableSeats.placementFacing(context.getLevel(), context.getClickedPos(),
                context.getHorizontalDirection(), context.getRotation());
        return defaultBlockState().setValue(FACING, bearing.facing()).setValue(DIAGONAL, bearing.diagonal());
    }

    @Override
    @SuppressWarnings("deprecation")
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return ChairShape.facing(state.getValue(FACING), state.getValue(DIAGONAL));
    }
}
