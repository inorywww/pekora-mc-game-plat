package dev.gameplat.common.world.table;

import dev.gameplat.common.world.table.layout.TableFootprint;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;

import java.util.LinkedHashMap;
import java.util.Map;

public final class TableItem extends BlockItem {
    private final TableSpaceBlock space;
    private final TableFootprint footprint;

    public TableItem(TableBlock table, TableSpaceBlock space, Properties properties) {
        super(table, properties);
        this.space = space;
        footprint = table.layout().footprint();
        if (!footprint.equals(TableFootprint.CARD) && !footprint.equals(TableFootprint.LONG)) {
            throw new IllegalArgumentException("Incompatible table space");
        }
    }

    @Override
    public InteractionResult place(BlockPlaceContext context) {
        String reason = checkSpace(context);
        if (reason == null) {
            InteractionResult result = super.place(context);
            if (result != InteractionResult.FAIL) return result;
            reason = "blocked";
        }
        if (!context.getLevel().isClientSide && context.getPlayer() != null) {
            if (footprint.equals(TableFootprint.LONG) && reason.equals("blocked")) reason = "long_blocked";
            context.getPlayer().displayClientMessage(Component.translatable("message.pekora_game_plat.table." + reason), true);
        }
        return InteractionResult.FAIL;
    }

    /** 放置前检查两层净空，实际只占下层。返回失败提示的键名后缀，检查通过时返回 null。 */
    private String checkSpace(BlockPlaceContext context) {
        Level level = context.getLevel();
        BlockPos center = context.getClickedPos();
        if (level.isOutsideBuildHeight(center) || level.isOutsideBuildHeight(center.above())) return "height";
        BlockState table = getBlock().getStateForPlacement(context);
        if (table == null) return "blocked";
        var area = footprint.oriented(table.getValue(TableBlock.FACING));
        var border = level.getWorldBorder();
        if (!border.isWithinBounds(area.min(center)) || !border.isWithinBounds(area.max(center))) return "border";
        BlockPos below = center.below();
        if (!level.getBlockState(below).isFaceSturdy(level, below, Direction.UP)) return "support";

        var player = context.getPlayer();
        var collision = player == null ? CollisionContext.empty() : CollisionContext.of(player);
        for (BlockPos pos : area.cells(center)) {
            if (player != null && !level.mayInteract(player, pos)) return "protected";
            for (int y = 0; y < 2; y++) {
                BlockState existing = level.getBlockState(pos.above(y));
                if (!existing.getFluidState().isEmpty()) return "fluid";
                if (!existing.canBeReplaced() || existing.hasBlockEntity()) return "blocked";
            }
            BlockState target = pos.equals(center) ? table : part(center, pos, table);
            if (!level.isUnobstructed(target, pos, collision)) return "occupied";
        }
        return null;
    }

    private BlockState part(BlockPos center, BlockPos pos, BlockState table) {
        return space.atOffset(footprint, pos.getX() - center.getX(), pos.getZ() - center.getZ(),
                table.getValue(TableBlock.FACING).getAxis());
    }

    @Override
    protected boolean updateCustomBlockEntityTag(BlockPos pos, Level level, Player player, ItemStack stack, BlockState state) {
        // 创造模式复制的物品可能携带 BlockEntityTag，不能用它覆盖新桌的身份和存档。
        return false;
    }

    @Override
    protected boolean placeBlock(BlockPlaceContext context, BlockState state) {
        Level level = context.getLevel();
        BlockPos center = context.getClickedPos();
        var area = footprint.oriented(state.getValue(TableBlock.FACING));
        // 回滚时先恢复桌心，让联动清理先执行，再逐格还原被替换的草等方块。
        Map<BlockPos, BlockState> previous = new LinkedHashMap<>();
        previous.put(center, level.getBlockState(center));
        if (!super.placeBlock(context, state)) return false;

        // 只有整桌放好并返回 true 后，原版 BlockItem 才会扣除物品。
        for (BlockPos pos : area.cells(center)) {
            if (pos.equals(center)) continue;
            BlockState old = level.getBlockState(pos);
            if (!level.setBlock(pos.immutable(), part(center, pos, state), Block.UPDATE_ALL_IMMEDIATE)) {
                previous.forEach((cell, original) -> level.setBlock(cell, original, Block.UPDATE_ALL));
                return false;
            }
            previous.put(pos.immutable(), old);
        }
        return true;
    }
}
