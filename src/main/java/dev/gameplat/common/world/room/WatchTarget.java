package dev.gameplat.common.world.room;

import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;

import java.util.Optional;
import java.util.UUID;

/** 空局号只订阅准备房间。开局、清档或原桌重开都需要重新选择旁观目标。 */
record WatchTarget(UUID table, Optional<UUID> round) {
    enum Action { RETURN, STOP, OPEN }

    Action click(WatchTarget previous, boolean participant) {
        if (participant) return Action.RETURN;
        return round.isPresent() && equals(previous) ? Action.STOP : Action.OPEN;
    }

    boolean matches(UUID currentTable, Optional<UUID> latestRound, boolean active) {
        return table.equals(currentTable) && (round.isPresent() ? round.equals(latestRound) : !active);
    }

    static boolean inRange(boolean sameLevel, boolean liveTable, BlockPos center, Vec3 position) {
        return sameLevel && liveTable && center.closerToCenterThan(position, 8);
    }
}
