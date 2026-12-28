package dev.gameplat.common.world.table;

import dev.gameplat.common.game.SeatSession;
import dev.gameplat.engine.control.ComputerAppearance;
import dev.gameplat.engine.control.ComputerRoster;
import dev.gameplat.engine.room.ChairOrder;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.Level;

import java.util.HashMap;
import java.util.Map;
import java.util.Set;

/** 服务端将逻辑席投影到仍有实椅的位置。客户端仅保留可见外观，不接收牌局快照。 */
final class TableComputers {
    private Map<Integer, ComputerAppearance> visible = Map.of();
    private int chairMask = -1;
    private int maidMask;
    private ComputerRoster roster = ComputerRoster.EMPTY;
    private boolean missing;
    private boolean missingPlayerChair;
    private boolean missingMaidChair;

    Map<Integer, ComputerAppearance> visible() {
        return visible;
    }

    boolean missing() {
        return missing || missingPlayerChair || missingMaidChair;
    }

    String missingMessage() {
        if (missingMaidChair) return "message.pekora_game_plat.table.maid_missing_chair";
        return missingPlayerChair ? "message.pekora_game_plat.table.player_missing_chair"
                : "message.pekora_game_plat.table.computer_missing_chair";
    }

    boolean clear() {
        chairMask = -1;
        maidMask = 0;
        roster = ComputerRoster.EMPTY;
        missingMaidChair = false;
        missing = false;
        missingPlayerChair = false;
        if (visible.isEmpty()) return false;
        visible = Map.of();
        return true;
    }

    boolean refresh(SeatSession session, Level level, BlockPos center, Set<TableMount> occupied) {
        if (session.computers().ranked() && !session.disconnects().needsChairs()) {
            missingPlayerChair = false;
            return false;
        }
        // 跨区块时等相邻区块自然加载，不能为检查椅子每刻强制加载。
        int mask = 0, mounted = 0;
        for (var chair : TableMaids.chairs(level, center)) {
            mask |= 1 << chair.index();
            for (var entry : session.computers().maids().entrySet()) {
                if (session.chairOfSeat(entry.getKey()).orElseThrow() == chair.index()
                        && TableMaids.find(occupied, entry.getValue(), chair.chair()) != null) {
                    mounted |= 1 << chair.index();
                }
            }
        }
        return updateChairs(session, mask, mounted);
    }

    void forgetMaid(int chair) {
        maidMask &= ~(1 << chair);
    }

    boolean updateChairs(SeatSession session, int mask) {
        return updateChairs(session, mask, 0);
    }

    boolean updateChairs(SeatSession session, int mask, int mounted) {
        session.disconnects().updateChairs(mask);
        missingPlayerChair = session.disconnects().missingChair(session);
        mounted &= mask;
        if (mask == chairMask && maidMask == mounted && roster == session.computers()) return false;
        int changed = chairMask ^ mask;
        chairMask = mask;
        maidMask = mounted;
        roster = session.computers();
        missingMaidChair = false;
        for (var seat : roster.maids().keySet()) {
            int bit = 1 << session.chairOfSeat(seat).orElseThrow();
            if ((changed & bit) != 0) session.maidAvailabilityChanged();
            if ((mask & bit) == 0) missingMaidChair = true;
            if ((mounted & bit) == 0) session.updateComputerPresence(seat, false);
            if (!session.isActive()) return false;
        }
        var next = new HashMap<Integer, ComputerAppearance>();
        for (var entry : session.computers().bySeat().entrySet()) {
            int seat = entry.getKey();
            int chair = session.chairOfSeat(seat).orElseThrow();
            // 同一刻换了两把椅子时，先处理所有离席，避免中途误判到齐、自动恢复。
            if ((mask & (1 << chair)) != 0) {
                next.put(chair, entry.getValue());
                continue;
            }
            session.updateComputerPresence(seat, false);
            // 出入座校时可能恰好结束终局展示，回房回调已经清空了外观。
            if (!session.isActive()) return false;
        }
        for (int seat : roster.controlledSeats()) {
            int chair = session.chairOfSeat(seat).orElseThrow();
            if (next.containsKey(chair) || (mounted & (1 << chair)) != 0) {
                session.updateComputerPresence(seat, true);
                if (!session.isActive()) return false;
            }
        }
        missing = next.size() < session.computers().bySeat().size();
        if (visible.equals(next)) return false;
        visible = Map.copyOf(next);
        return true;
    }

    // 空桌也要带非空标签，否则原版会把清除包的空 NBT 转为 null。
    static CompoundTag updateTag(Map<Integer, ComputerAppearance> chairs) {
        var tag = new CompoundTag();
        var models = new CompoundTag();
        chairs.forEach((chair, appearance) -> models.putString(chair.toString(), appearance.name()));
        tag.put("ComputerChairs", models);
        return tag;
    }

    void receive(CompoundTag tag, ChairOrder chairs) {
        var models = tag.getCompound("ComputerChairs");
        var next = new HashMap<Integer, ComputerAppearance>();
        for (int chair = 0; chair < chairs.size(); chair++) {
            String name = models.getString(Integer.toString(chair));
            if (name.isEmpty()) continue;
            try {
                next.put(chair, ComputerAppearance.valueOf(name));
            } catch (IllegalArgumentException ignored) {
                // 本端不认识的外观不显示，不影响其余椅位或继续打牌。
            }
        }
        visible = Map.copyOf(next);
    }
}
