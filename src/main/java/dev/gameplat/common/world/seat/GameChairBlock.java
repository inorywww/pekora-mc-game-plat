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
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.Map;
import java.util.function.BiConsumer;
import java.util.function.Supplier;
import javax.annotation.Nullable;

public final class GameChairBlock extends HorizontalDirectionalBlock implements TableSeats.Chair {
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

    private final Supplier<EntityType<SeatEntity>> seatType;
    private final BiConsumer<ServerPlayer, BlockPos> onSit;

    public GameChairBlock(Properties properties, Supplier<EntityType<SeatEntity>> seatType,
                          BiConsumer<ServerPlayer, BlockPos> onSit) {
        super(properties);
        this.seatType = seatType;
        this.onSit = onSit;
        registerDefaultState(defaultBlockState().setValue(FACING, Direction.NORTH));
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
                && (!next.is(this) || next.getValue(FACING) != state.getValue(FACING))) {
            // 即使桌心已被移除，也只清理这把椅子上的乘坐实体。
            for (SeatEntity seat : level.getEntitiesOfClass(SeatEntity.class, new AABB(pos))) {
                seat.dismountAndDiscard();
            }
        }
        super.onRemove(state, level, pos, next, moving);
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING);
    }

    @Override
    public Direction facing(BlockState state) {
        return state.getValue(FACING);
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
