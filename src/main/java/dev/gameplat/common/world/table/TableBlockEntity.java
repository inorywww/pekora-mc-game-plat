package dev.gameplat.common.world.table;

import dev.gameplat.engine.registry.GameDefinition;
import dev.gameplat.engine.room.GameRoom;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

import javax.annotation.Nullable;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

/** 每张桌子只有桌心保存实例 ID。桌子重放时，即使坐标相同也属于新实例。 */
public final class TableBlockEntity extends BlockEntity {
    private static final String TABLE_ID = "TableId";
    private UUID tableId;
    private final GameDefinition game;
    private GameRoom room;
    private final Set<SeatEntity> occupied = new HashSet<>();

    public TableBlockEntity(BlockEntityType<TableBlockEntity> type, BlockPos pos, BlockState state,
                            GameDefinition game) {
        super(type, pos, state);
        this.game = game;
    }

    // 准备房间只在服务端按需创建，不写入桌子存档。
    public GameRoom room() {
        if (level == null || level.isClientSide || isRemoved()) {
            throw new IllegalStateException("Room requires a loaded server table");
        }
        if (room == null) room = new GameRoom(game, TableSeats.CAPACITY);
        return room;
    }

    GameDefinition game() {
        return game;
    }

    @Nullable
    ServerPlayer occupant(BlockPos chair) {
        for (SeatEntity seat : occupied) {
            if (!seat.isRemoved() && seat.blockPosition().equals(chair)
                    && seat.getFirstPassenger() instanceof ServerPlayer player && player.getVehicle() == seat) {
                return player;
            }
        }
        return null;
    }

    void track(SeatEntity seat) {
        occupied.add(seat);
    }

    void release(SeatEntity seat, UUID playerId) {
        if (occupied.remove(seat)) room.leave(playerId);
    }

    private void clearSeats(boolean unloading) {
        // 下座回调会同步移除登记。按实例清理，避免误伤相同位置重放的新桌。
        for (SeatEntity seat : Set.copyOf(occupied)) {
            if (unloading) seat.discard();
            else seat.dismountAndDiscard();
        }
    }

    @Override
    public void onChunkUnloaded() {
        // 卸载期间不再搜索周围的落脚点，防止重新加载区块。
        clearSeats(true);
        super.onChunkUnloaded();
    }

    @Override
    public void setRemoved() {
        clearSeats(false);
        super.setRemoved();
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
