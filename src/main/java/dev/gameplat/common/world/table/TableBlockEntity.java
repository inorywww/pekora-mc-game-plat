package dev.gameplat.common.world.table;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

import java.util.UUID;

/** 每张桌子只有桌心保存实例 ID。桌子重放时，即使坐标相同也属于新实例。 */
public final class TableBlockEntity extends BlockEntity {
    private static final String TABLE_ID = "TableId";
    private UUID tableId;

    public TableBlockEntity(BlockEntityType<TableBlockEntity> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    @Override
    public void onLoad() {
        super.onLoad();
        // 区块读档先调用 load，再挂入世界。只有新桌和旧版无 ID 的桌子需要初始化。
        if (level != null && !level.isClientSide && tableId == null) {
            tableId = UUID.randomUUID();
            setChanged();
        }
    }

    public UUID tableId() {
        if (tableId == null) {
            throw new IllegalStateException("Table ID is only available on a loaded server table");
        }
        return tableId;
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        if (tag.hasUUID(TABLE_ID)) {
            tableId = tag.getUUID(TABLE_ID);
        }
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        if (tableId != null) {
            tag.putUUID(TABLE_ID, tableId);
        }
    }
}
