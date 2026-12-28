package dev.gameplat.common.world.table;

import dev.gameplat.common.game.DisconnectNbt;
import dev.gameplat.common.game.SeatSession;
import dev.gameplat.common.game.SessionType;
import dev.gameplat.engine.GameId;
import dev.gameplat.engine.SnapshotException;
import dev.gameplat.engine.SnapshotException.Reason;
import dev.gameplat.engine.control.ComputerRoster;
import dev.gameplat.engine.room.GameRoom.Member;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.LongSupplier;
import javax.annotation.Nullable;

/**
 * 单张桌子的对局持久化状态容器。
 * 负责活跃会话与坏档/未知版本原始 NBT 的隔离保管，确保异常存档永不被静默覆盖。
 */
public final class TableMatchStorage {
    public static final String KEY_MATCH_SNAPSHOT = "MatchSnapshot";

    private final GameId tableGame;
    private final Optional<SessionType<?>> type;
    @Nullable private SeatSession session;
    private boolean trackingResult;
    @Nullable private Tag preservedCorruptTag;
    @Nullable private Reason corruptReason;
    @Nullable private String corruptDetail;

    public TableMatchStorage(GameId tableGame) {
        this.tableGame = tableGame;
        this.type = SessionType.find(tableGame);
    }

    public boolean hasActiveMatch() {
        return session != null && session.isActive();
    }

    public Optional<SeatSession> activeSeats() {
        return Optional.ofNullable(session).filter(SeatSession::isActive);
    }

    public <S extends SeatSession> Optional<S> activeSession(Class<S> expected) {
        return latestSession(expected).filter(SeatSession::isActive);
    }

    /** 终局保留桌面供原游戏收尾，其他游戏的同步通道看不到此会话。 */
    public <S extends SeatSession> Optional<S> latestSession(Class<S> expected) {
        return Optional.ofNullable(session).filter(expected::isInstance).map(expected::cast);
    }

    void trackResult(MinecraftServer server) {
        if (session == null || trackingResult) return;
        type.orElseThrow().trackResult(session, server);
        trackingResult = true;
    }

    public boolean hasBlockedCorruptSnapshot() {
        return preservedCorruptTag != null;
    }

    public Optional<Reason> corruptReason() {
        return Optional.ofNullable(corruptReason);
    }

    public Optional<String> corruptDetail() {
        return Optional.ofNullable(corruptDetail);
    }

    public SeatSession start(UUID tableId, List<Member> members, Map<UUID, String> names,
                             long seed, Runnable onSettled, Runnable onDirty) {
        return start(tableId, members, names, ComputerRoster.EMPTY, seed, onSettled, onDirty);
    }

    public SeatSession start(UUID tableId, List<Member> members, Map<UUID, String> names, ComputerRoster computers,
                             long seed, Runnable onSettled, Runnable onDirty) {
        if (hasActiveMatch() || hasBlockedCorruptSnapshot()) {
            throw new IllegalStateException("Cannot overwrite active or protected match");
        }
        var factory = type.orElseThrow(() -> new IllegalStateException("Unknown game " + tableGame.value()));
        session = factory.start(tableId, members, names, computers, seed, onSettled, onDirty);
        trackingResult = false;
        onDirty.run();
        return session;
    }

    /** 拆桌或经明确确认清档时调用：清除活跃会话及保留的坏档原文。 */
    public void clear() {
        // 重载可保留原桌号和局号，必须让旧会话中尚未提交的决定失效。
        if (session != null) session.controls().close();
        session = null;
        trackingResult = false;
        preservedCorruptTag = null;
        corruptReason = null;
        corruptDetail = null;
    }

    public void load(UUID tableId, CompoundTag tableTag, Runnable onSettled, Runnable onDirty) {
        load(tableId, tableTag, null, onSettled, onDirty);
    }

    public void load(UUID tableId, CompoundTag tableTag, @Nullable LongSupplier clockMillis,
                     Runnable onSettled, Runnable onDirty) {
        clear();
        Tag value = tableTag.get(KEY_MATCH_SNAPSHOT);
        if (value == null) return;
        // 只按桌心的游戏标识选读档器，不能由存档内容切换玩法。
        if (type.isEmpty()) {
            preservedCorruptTag = value.copy();
            corruptReason = Reason.UNSUPPORTED_VERSION;
            corruptDetail = "No snapshot reader for " + tableGame.value();
            return;
        }
        if (!(value instanceof CompoundTag raw)) {
            preservedCorruptTag = value.copy();
            corruptReason = Reason.CORRUPTED;
            corruptDetail = "Unexpected MatchSnapshot tag type " + value.getId();
            return;
        }
        try {
            LongSupplier clock = clockMillis == null ? SeatSession.MILLIS : clockMillis;
            var restored = type.orElseThrow().read(tableId, raw, clock, onSettled, onDirty);
            // 仅保留活跃对局；历史已终局快照不阻塞新开局。
            if (restored.isActive()) {
                DisconnectNbt.restore(raw, restored);
                session = restored;
            }
        } catch (SnapshotException ex) {
            preservedCorruptTag = raw.copy();
            corruptReason = ex.reason();
            corruptDetail = ex.getMessage();
        }
    }

    public void save(CompoundTag tableTag) {
        if (preservedCorruptTag != null) {
            tableTag.put(KEY_MATCH_SNAPSHOT, preservedCorruptTag.copy());
            return;
        }
        if (session != null && session.isActive()) {
            var snapshot = type.orElseThrow().write(session);
            DisconnectNbt.write(snapshot, session);
            tableTag.put(KEY_MATCH_SNAPSHOT, snapshot);
        }
    }
}
