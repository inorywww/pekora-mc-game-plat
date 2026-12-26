package dev.gameplat.common.world.table;

import com.mojang.logging.LogUtils;
import dev.gameplat.common.game.SeatSession;
import dev.gameplat.common.game.colorcards.session.ColorCardsSession;
import dev.gameplat.common.game.colorcards.stats.ColorCardsAccounting;
import dev.gameplat.common.game.colorcards.view.ColorCardsTabletop;
import dev.gameplat.common.game.doudizhu.session.DoudizhuSession;
import dev.gameplat.common.game.doudizhu.stats.DoudizhuAccounting;
import dev.gameplat.engine.games.colorcards.Presence;
import dev.gameplat.engine.games.colorcards.rules.ColorCards;
import dev.gameplat.engine.games.colorcards.save.SnapshotException;
import dev.gameplat.engine.GameDefinition;
import dev.gameplat.engine.room.GameRoom;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import org.slf4j.Logger;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import javax.annotation.Nullable;

/** 每张桌子只有桌心保存实例 ID 与当前对局快照。桌子重放时，即使坐标相同也属于新实例。 */
public final class TableBlockEntity extends BlockEntity {
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final String TABLE_ID = "TableId";
    private UUID tableId;
    private final GameDefinition game;
    private GameRoom room;
    private final TableMatchStorage storage;
    private final Set<TableMount> occupied = new HashSet<>();
    @Nullable private UUID matchHostId;

    public TableBlockEntity(BlockEntityType<TableBlockEntity> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
        // 新放置与区块重载共用同一实体类型，玩法只由桌心方块决定。
        this.game = ((TableBlock) state.getBlock()).game();
        this.storage = new TableMatchStorage(game.id());
    }

    @Override
    public AABB getRenderBoundingBox() {
        var bounds = tabletopBounds(worldPosition);
        // 仅四色牌有高于飞牌的转盘。给宽视野下的指针留出空间，不改变碰撞和交互范围。
        return ColorCards.GAME.equals(game) ? bounds.expandTowards(0, 2, 0) : bounds;
    }

    public static AABB tabletopBounds(BlockPos center) {
        // 额外覆盖桌面和飞牌。最高牌心约 1.40 格，翻面时再预留放大后半对角线约 0.31 格。
        int radius = TableSpaceBlock.RADIUS;
        return new AABB(center).inflate(radius, 0, radius).expandTowards(0, 0.75, 0);
    }

    // 准备房间只在服务端按需创建，不写入桌子存档。
    public GameRoom room() {
        if (level == null || level.isClientSide || isRemoved()) {
            throw new IllegalStateException("Room requires a loaded server table");
        }
        if (room == null) room = new GameRoom(game, TableSeats.CAPACITY);
        return room;
    }

    public GameDefinition game() {
        return game;
    }

    @Nullable
    public ServerPlayer occupant(BlockPos chair) {
        for (TableMount seat : occupied) {
            if (!seat.chairPosition().equals(chair)) continue;
            var rider = seat.rider();
            if (rider != null) return rider;
        }
        return null;
    }

    public boolean hasActiveMatch() {
        return storage.hasActiveMatch();
    }

    public Optional<SeatSession> activeSeats() {
        return storage.activeSeats();
    }

    public Optional<DoudizhuSession> latestDoudizhu() {
        return storage.latestDoudizhu();
    }

    public void startDoudizhu(Map<UUID, String> names, long seed) {
        var currentRoom = room();
        matchHostId = currentRoom.host().orElse(null);
        storage.startDoudizhu(tableId(), currentRoom.members(), names, seed, this::onMatchSettled, this::setChanged);
        trackDoudizhuResult();
        ActiveMatches.register(this);
    }

    private void trackDoudizhuResult() {
        if (level instanceof ServerLevel serverLevel) {
            storage.latestDoudizhu().ifPresent(session -> session.whenResultReady(result -> {
                try {
                    DoudizhuAccounting.forServer(serverLevel.getServer()).settle(result);
                } catch (RuntimeException ex) {
                    LOGGER.error("Failed to process doudizhu settlement {}", result.roundId(), ex);
                }
            }));
        }
    }

    public Optional<ColorCardsSession> activeSession() {
        return storage.activeSession();
    }

    public Optional<ColorCardsSession> latestSession() {
        return storage.latestSession();
    }

    public Optional<ColorCardsTabletop> tabletop() {
        return storage.tabletop();
    }

    public boolean hasBlockedCorruptSnapshot() {
        return storage.hasBlockedCorruptSnapshot();
    }

    public Optional<SnapshotException.Reason> corruptSnapshotReason() {
        return storage.corruptReason();
    }

    public Component corruptSnapshotMessage() {
        boolean unsupported = storage.corruptReason().filter(r -> r == SnapshotException.Reason.UNSUPPORTED_VERSION)
                .isPresent();
        return Component.translatable(unsupported
                ? "message.pekora_game_plat.table.snapshot_unsupported"
                : "message.pekora_game_plat.table.snapshot_corrupted");
    }

    /** 仅在房主开局校验通过且不存在被保护的坏档时调用。 */
    public ColorCardsSession startColorCards(Map<UUID, String> names, long seed) {
        var currentRoom = room();
        matchHostId = currentRoom.host().orElse(null);
        ColorCardsSession started = storage.startNew(tableId(), currentRoom.members(), names, seed,
                this::onMatchSettled, this::setChanged);
        ActiveMatches.register(this);
        return started;
    }

    /** 经明确确认清空未完成对局或清理损坏快照。 */
    public void clearMatch() {
        storage.clear();
        ActiveMatches.unregister(this);
        rebuildRoomFromPhysicalSeats(matchHostId);
        matchHostId = null;
        setChanged();
    }

    /** 仅在方块被真正拆除/替换时调用，避免区块卸载触发误删存档。 */
    void clearMatchOnBreak() {
        storage.clear();
        matchHostId = null;
        ActiveMatches.unregister(this);
        clearSeats(false);
    }

    private void onMatchSettled() {
        // 斗地主在末手时已记账。两种游戏都在终局展示后按实际乘坐重建房间。
        if (level instanceof ServerLevel serverLevel) {
            storage.latestSession().ifPresent(session -> {
                try {
                    ColorCardsAccounting.forServer(serverLevel.getServer()).settle(session);
                } catch (RuntimeException ex) {
                    LOGGER.error("Failed to process settlement {}", session.roundId(), ex);
                }
            });
        }
        // 保留在已加载桌子索引中，附近玩家仍能收到终局顶牌。
        rebuildRoomFromPhysicalSeats(matchHostId);
        matchHostId = null;
        setChanged();
    }

    /**
     * 结算或清档后，按当前真实在座玩家重建准备房间：
     * 原房主仍在座则保留房主，否则按椅位顺序（0～3）自动顺延房主，并清空所有准备状态。
     */
    private void rebuildRoomFromPhysicalSeats(@Nullable UUID preferredHost) {
        if (level == null || level.isClientSide || isRemoved()) {
            if (room != null) room.resetReadiness();
            return;
        }
        Map<BlockPos, Integer> chairIndexByPos = new HashMap<>();
        for (var seat : TableSeats.at(level, worldPosition)) {
            chairIndexByPos.put(seat.chair(), seat.index());
        }
        List<SeatedOccupant> seated = new ArrayList<>();
        for (TableMount mount : Set.copyOf(occupied)) {
            var player = mount.rider();
            if (player == null) continue;
            Integer chairIndex = chairIndexByPos.get(mount.chairPosition());
            if (chairIndex != null) {
                seated.add(new SeatedOccupant(player.getUUID(), chairIndex));
            }
        }
        room = rebuildRoom(game, seated, preferredHost);
    }

    /** 纯逻辑重建准备房间，便于单元测试直接校验结算房主交接规则。 */
    public record SeatedOccupant(UUID playerId, int chairIndex) {}

    public static GameRoom rebuildRoom(GameDefinition game, List<SeatedOccupant> seated,
                                       @Nullable UUID preferredHost) {
        GameRoom next = new GameRoom(game, TableSeats.CAPACITY);
        List<SeatedOccupant> ordered = new ArrayList<>(seated);
        ordered.sort(Comparator.comparingInt(SeatedOccupant::chairIndex));
        if (preferredHost != null) {
            for (int i = 0; i < ordered.size(); i++) {
                if (ordered.get(i).playerId().equals(preferredHost)) {
                    SeatedOccupant host = ordered.remove(i);
                    ordered.add(0, host);
                    break;
                }
            }
        }
        for (SeatedOccupant occupant : ordered) {
            next.join(occupant.playerId(), occupant.chairIndex());
        }
        return next;
    }

    public void serverTick() {
        storage.activeSeats().ifPresent(SeatSession::tick);
    }

    public void track(TableMount seat) {
        occupied.add(seat);
    }

    public void release(TableMount seat, UUID playerId, boolean offline) {
        if (!occupied.remove(seat)) return;
        storage.activeSeats().ifPresent(s -> s.updatePresence(playerId, offline ? Presence.OFFLINE : Presence.AWAY));
        if (room != null) room.leave(playerId);
    }

    private void clearSeats(boolean unloading) {
        // 下座回调会同步移除登记。按实例清理，避免误伤相同位置重放的新桌。
        for (TableMount seat : Set.copyOf(occupied)) {
            seat.detachFromTable(unloading);
        }
    }

    @Override
    public void onChunkUnloaded() {
        // 卸载期间只清理临时乘坐实体与内存索引，保留持久化对局快照与坏档原文。
        ActiveMatches.unregister(this);
        clearSeats(true);
        super.onChunkUnloaded();
    }

    @Override
    public void setRemoved() {
        // 区块卸载也会调用 setRemoved；真正的拆桌清档由 TableBlock.onRemove -> clearMatchOnBreak 处理。
        ActiveMatches.unregister(this);
        clearSeats(false);
        super.setRemoved();
    }

    @Override
    public void onLoad() {
        super.onLoad();
        // 区块读档先调用 load，再挂入世界。只有新桌和旧版无 ID 的桌子需要初始化。
        if (level != null && !level.isClientSide) {
            if (tableId == null) {
                tableId = UUID.randomUUID();
                setChanged();
            }
            trackDoudizhuResult();
            storage.activeSeats().ifPresent(session -> {
                ActiveMatches.register(this);
                // 已在线的玩家不会因区块加载再次触发登录事件。
                var players = level.getServer().getPlayerList();
                for (var player : players.getPlayers()) session.markOnline(player.getUUID());
            });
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
        if (tag.contains(TableMatchStorage.KEY_MATCH_SNAPSHOT)) {
            if (tableId == null) tableId = UUID.randomUUID();
            storage.load(tableId, tag, this::onMatchSettled, this::setChanged);
            if (storage.hasBlockedCorruptSnapshot()) {
                LOGGER.warn("Preserved unreadable match snapshot at {} (reason={}, detail={})",
                        worldPosition, storage.corruptReason().orElse(null), storage.corruptDetail().orElse(""));
            }
        } else {
            storage.clear();
        }
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        if (tableId != null) {
            tag.putUUID(TABLE_ID, tableId);
        }
        storage.save(tag);
    }
}
