package dev.gameplat.common.world.table;

import com.mojang.logging.LogUtils;
import dev.gameplat.common.game.SeatSession;
import dev.gameplat.common.game.colorcards.session.ColorCardsSession;
import dev.gameplat.common.game.colorcards.stats.ColorCardsAccounting;
import dev.gameplat.common.game.colorcards.view.ColorCardsTabletop;
import dev.gameplat.common.game.doudizhu.session.DoudizhuSession;
import dev.gameplat.common.game.doudizhu.stats.DoudizhuAccounting;
import dev.gameplat.engine.control.ComputerAppearance;
import dev.gameplat.engine.games.colorcards.Presence;
import dev.gameplat.engine.games.colorcards.rules.ColorCards;
import dev.gameplat.engine.games.colorcards.save.SnapshotException;
import dev.gameplat.engine.GameDefinition;
import dev.gameplat.engine.room.ChairOrder;
import dev.gameplat.engine.room.GameRoom;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.Connection;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.level.block.Block;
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
import java.util.concurrent.ThreadLocalRandom;
import javax.annotation.Nullable;

/** 每张桌子只有桌心保存实例 ID 与当前对局快照。桌子重放时，即使坐标相同也属于新实例。 */
public final class TableBlockEntity extends BlockEntity {
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final String TABLE_ID = "TableId";
    private UUID tableId;
    private final GameDefinition game;
    private GameRoom room;
    private final TableMatchStorage storage;
    private final TableComputers computers = new TableComputers();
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
        // 席心半径 2 格，满威力云半径约 1.1 格，另留出飘动、云尾和召唤升降的范围。
        if (ColorCards.GAME.equals(game)) return stormBounds(worldPosition);
        var bounds = tabletopBounds(worldPosition);
        return computerChairs().isEmpty() ? bounds : bounds.inflate(1.25, 0, 1.25).expandTowards(0, 0.75, 0);
    }

    static AABB stormBounds(BlockPos center) {
        return new AABB(center).inflate(3.5, 0, 3.5).expandTowards(0, 4.0, 0);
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
        if (room == null) room = new GameRoom(game, TableSeats.capacity(game));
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

    /** 保留固定牌序联调使用的纯真人入口，仍走正式开局与结算。 */
    public ColorCardsSession startColorCards(Map<UUID, String> names, long seed) {
        if (!ColorCards.GAME.equals(game)) throw new IllegalStateException("Expected color cards table");
        int occupiedMask = 0;
        for (var member : room().members()) occupiedMask |= 1 << member.chairIndex();
        startMatch(names, seed, occupiedMask, false);
        return activeSession().orElseThrow();
    }

    /** 已校验房主、准备、实椅和版本后，在同一服务端线程一次提交整桌阵容。 */
    public void startMatch(Map<UUID, String> participantNames, long seed, int availableChairMask, boolean fill) {
        var currentRoom = room();
        var lineup = MatchLineup.create(game, currentRoom.members(), participantNames, availableChairMask, fill,
                ThreadLocalRandom.current(), currentRoom.maids());
        if (ColorCards.GAME.equals(game)) {
            storage.startNew(tableId(), lineup.members(), lineup.names(), lineup.computers(), seed,
                    this::onMatchSettled, this::setChanged);
        } else {
            storage.startDoudizhu(tableId(), lineup.members(), lineup.names(), lineup.computers(), seed,
                    this::onMatchSettled, this::setChanged);
            trackDoudizhuResult();
        }
        matchHostId = currentRoom.host().orElse(null);
        ActiveMatches.register(this);
        refreshComputers(storage.activeSeats().orElseThrow());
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

    /** 经明确确认清空未完成对局或清理损坏快照。 */
    public void clearMatch() {
        storage.clear();
        ActiveMatches.unregister(this);
        if (computers.clear()) syncComputers();
        rebuildRoomFromPhysicalSeats(matchHostId);
        matchHostId = null;
        setChanged();
    }

    /** 仅在方块被真正拆除/替换时调用，避免区块卸载触发误删存档。 */
    void clearMatchOnBreak() {
        storage.clear();
        matchHostId = null;
        ActiveMatches.unregister(this);
        computers.clear();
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
        if (computers.clear()) syncComputers();
        rebuildRoomFromPhysicalSeats(matchHostId);
        matchHostId = null;
        setChanged();
    }

    /**
     * 结算或清档后，按当前真实在座玩家重建准备房间：
     * 原房主仍在座则保留房主，否则按椅位顺延至首位真人。真人重新准备，在座女仆自动准备。
     */
    private void rebuildRoomFromPhysicalSeats(@Nullable UUID preferredHost) {
        if (level == null || level.isClientSide || isRemoved()) {
            if (room != null) room.resetReadiness();
            return;
        }
        Map<BlockPos, Integer> chairIndexByPos = new HashMap<>();
        var chairs = TableMaids.chairs(level, worldPosition);
        for (var seat : chairs) {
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
        TableMaids.rejoin(room, occupied, chairs, TableMaids.availableMask(this, chairs, null));
    }

    /** 纯逻辑重建准备房间，便于单元测试直接校验结算房主交接规则。 */
    public record SeatedOccupant(UUID playerId, int chairIndex) {}

    public static GameRoom rebuildRoom(GameDefinition game, List<SeatedOccupant> seated,
                                       @Nullable UUID preferredHost) {
        GameRoom next = new GameRoom(game, TableSeats.capacity(game));
        List<SeatedOccupant> ordered = new ArrayList<>(seated);
        ordered.sort(Comparator.comparingInt(person -> ChairOrder.rank(person.chairIndex())));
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
        if (!storage.hasActiveMatch() && room != null && !occupied.isEmpty()) {
            TableMaids.reserveChair(this, room, occupied);
        }
        storage.activeSeats().filter(session -> session.tableId().equals(tableId))
                .ifPresent(session -> {
                    refreshComputers(session);
                    session.serverTick();
                });
    }

    public Map<Integer, ComputerAppearance> computerChairs() {
        return computers.visible();
    }

    private void refreshComputers(SeatSession session) {
        boolean wasMissing = computers.missing();
        boolean changed = computers.refresh(session, level, worldPosition, occupied);
        if (changed) syncComputers();
        if (computers.missing() && (!wasMissing || changed)) {
            for (var seat : occupied) {
                if (seat.rider() != null) warnMissingChair(seat.rider());
            }
        }
    }

    /** 归座可能比本刻的牌桌更新更早，先检查实椅再判断是否全员到齐。 */
    public void beforePlayerReturns(ServerPlayer player) {
        storage.activeSeats().ifPresent(this::refreshComputers);
        warnMissingChair(player);
    }

    private void warnMissingChair(ServerPlayer player) {
        if (computers.missing()) {
            player.displayClientMessage(Component.translatable(computers.missingMessage()), true);
        }
    }

    private void syncComputers() {
        var state = getBlockState();
        level.sendBlockUpdated(worldPosition, state, state, Block.UPDATE_CLIENTS);
    }

    @Override
    public CompoundTag getUpdateTag() {
        return TableComputers.updateTag(computerChairs());
    }

    @Override
    public ClientboundBlockEntityDataPacket getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    public void handleUpdateTag(CompoundTag tag) {
        computers.receive(tag);
    }

    @Override
    public void onDataPacket(Connection net, ClientboundBlockEntityDataPacket packet) {
        if (packet.getTag() != null) handleUpdateTag(packet.getTag());
    }

    public void track(TableMount seat) {
        occupied.add(seat);
    }

    public boolean acceptMaid(TableMount mount) {
        return TableMaids.accept(this, mount);
    }

    @Nullable public String seatedMaidName(UUID maid, int chairIndex) {
        return TableMaids.chairs(level, worldPosition).stream().filter(chair -> chair.index() == chairIndex)
                .map(chair -> TableMaids.name(occupied, maid, chair.chair())).filter(java.util.Objects::nonNull)
                .findFirst().orElse(null);
    }

    /** 处理恢复确认前重新检查实椅和实际乘坐，不能直接信任打开弹窗时的状态。 */
    public void refreshMaidSeats() {
        storage.activeSeats().ifPresent(this::refreshComputers);
    }

    public void releaseMaid(TableMount mount, UUID maid, boolean confirmed) {
        if (!occupied.remove(mount)) return;
        if (room != null) room.leave(maid);
        storage.activeSeats().ifPresent(session -> {
            int seat = session.seatOf(maid).orElse(-1);
            if (!maid.equals(session.computers().maids().get(seat))) return;
            int chair = session.chairOfSeat(seat).orElseThrow();
            computers.forgetMaid(chair);
            boolean present = confirmed && level.hasChunkAt(worldPosition)
                    && TableMaids.chairs(level, worldPosition).stream().anyMatch(c -> c.index() == chair
                    && c.chair().equals(mount.chairPosition()));
            if (!present || !session.replaceMissingMaid(seat)) session.updateComputerPresence(seat, false);
        });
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
        // onChunkUnloaded 之后还会调用 setRemoved，不能再弹出相邻区块的乘客。
        if (unloading) occupied.clear();
    }

    @Override
    public void onChunkUnloaded() {
        // 卸载期间只清理临时乘坐实体与内存索引，保留持久化对局快照与坏档原文。
        storage.activeSeats().ifPresent(session -> session.controls().close());
        ActiveMatches.unregister(this);
        clearSeats(true);
        super.onChunkUnloaded();
    }

    @Override
    public void setRemoved() {
        // 区块卸载也会调用 setRemoved；真正的拆桌清档由 TableBlock.onRemove -> clearMatchOnBreak 处理。
        storage.activeSeats().ifPresent(session -> session.controls().close());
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
                refreshComputers(session);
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
        computers.clear();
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
