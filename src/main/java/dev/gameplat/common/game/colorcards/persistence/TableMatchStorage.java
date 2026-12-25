package dev.gameplat.common.game.colorcards.persistence;

import dev.gameplat.common.game.colorcards.session.ColorCardsSession;
import dev.gameplat.common.game.colorcards.view.ColorCardsTabletop;
import dev.gameplat.engine.GameId;
import dev.gameplat.engine.games.colorcards.rules.ColorCards;
import dev.gameplat.engine.games.colorcards.save.SnapshotException;
import dev.gameplat.engine.games.colorcards.save.SnapshotException.Reason;
import dev.gameplat.engine.room.GameRoom.Member;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;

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
    @Nullable private ColorCardsSession session;
    @Nullable private Tag preservedCorruptTag;
    @Nullable private Reason corruptReason;
    @Nullable private String corruptDetail;

    public TableMatchStorage() {
        this(ColorCards.GAME.id());
    }

    public TableMatchStorage(GameId tableGame) {
        this.tableGame = tableGame;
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

    /** 结算后仍可看收尾牌，清档或尚未开局时没有桌面。 */
    public Optional<ColorCardsTabletop> tabletop() {
        return latestSession().map(ColorCardsSession::tabletop);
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

    public ColorCardsSession startNew(UUID tableId, List<Member> members, Map<UUID, String> names,
                                      long seed, Runnable onSettled, Runnable onDirty) {
        if (!ColorCards.GAME.id().equals(tableGame)) {
            throw new IllegalStateException("Cannot start color cards on " + tableGame.value());
        }
        if (preservedCorruptTag != null) {
            throw new IllegalStateException("Cannot overwrite preserved corrupt match snapshot");
        }
        session = ColorCardsSession.start(tableId, members, names, seed, onSettled, onDirty);
        onDirty.run();
        return session;
    }

    /** 拆桌或经明确确认清档时调用：清除活跃会话及保留的坏档原文。 */
    public void clear() {
        session = null;
        preservedCorruptTag = null;
        corruptReason = null;
        corruptDetail = null;
    }

    public void load(UUID tableId, CompoundTag tableTag, Runnable onSettled, Runnable onDirty) {
        load(tableId, tableTag, null, onSettled, onDirty);
    }

    void load(UUID tableId, CompoundTag tableTag, @Nullable LongSupplier clockMillis,
              Runnable onSettled, Runnable onDirty) {
        clear();
        Tag value = tableTag.get(KEY_MATCH_SNAPSHOT);
        if (value == null) return;
        // 两种桌共用方块实体 ID。即使误附有效的四色牌快照，也不能在其他桌型恢复。
        if (!ColorCards.GAME.id().equals(tableGame)) {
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
            var decoded = ColorCardsNbt.read(raw);
            ColorCardsSession restored = clockMillis == null
                    ? ColorCardsSession.restore(tableId, decoded.save(), decoded.seatChairs(),
                            decoded.playerNames(), decoded.announceSeq(), decoded.announcedPlayer(),
                            onSettled, onDirty)
                    : ColorCardsSession.restore(tableId, decoded.save(), decoded.seatChairs(),
                            decoded.playerNames(), decoded.announceSeq(), decoded.announcedPlayer(),
                            clockMillis, onSettled, onDirty);
            // 仅保留活跃对局；历史已终局快照不阻塞新开局。
            if (restored.isActive()) {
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
            tableTag.put(KEY_MATCH_SNAPSHOT, ColorCardsNbt.write(session));
        }
    }
}
