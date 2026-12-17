package dev.gameplat.common.world.table;

import dev.gameplat.common.game.colorcards.ColorCardsSession;
import dev.gameplat.engine.games.colorcards.Presence;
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
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/** 每张桌子只有桌心保存实例 ID。桌子重放时，即使坐标相同也属于新实例。 */
public final class TableBlockEntity extends BlockEntity {
    private static final String TABLE_ID = "TableId";
    private UUID tableId;
    private final GameDefinition game;
    private GameRoom room;
    @Nullable private ColorCardsSession session;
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

    public boolean hasActiveMatch() {
        return session != null && session.isActive();
    }

    public Optional<ColorCardsSession> activeSession() {
        return hasActiveMatch() ? Optional.of(session) : Optional.empty();
    }

    public Optional<ColorCardsSession> latestSession() {
        return Optional.ofNullable(session);
    }

    /** 仅在房主开局校验通过后调用。新对局会替换旧结算，终局自动复位准备状态。 */
    public ColorCardsSession startColorCards(Map<UUID, String> names, long seed) {
        var currentRoom = room();
        session = ColorCardsSession.start(tableId(), currentRoom.members(), names, seed, currentRoom::resetReadiness);
        return session;
    }

    public void serverTick() {
        if (session != null && session.isActive()) {
            session.tick();
        }
    }

    void track(SeatEntity seat) {
        occupied.add(seat);
    }

    void release(SeatEntity seat, UUID playerId, boolean offline) {
        if (!occupied.remove(seat)) return;
        if (session != null && session.isActive()) {
            session.updatePresence(playerId, offline ? Presence.OFFLINE : Presence.AWAY);
        }
        if (room != null) room.leave(playerId);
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
        // 拆桌直接清除当前对局与旧结算，不触发结算回调。
        session = null;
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
