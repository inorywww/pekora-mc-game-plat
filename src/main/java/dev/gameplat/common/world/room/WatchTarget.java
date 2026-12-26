package dev.gameplat.common.world.room;

import dev.gameplat.engine.GameDefinition;
import dev.gameplat.engine.games.colorcards.rules.ColorCards;
import dev.gameplat.engine.games.doudizhu.Doudizhu;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;

import java.util.Optional;
import java.util.UUID;

/** 空局号只订阅准备房间。开局、清档或原桌重开都需要重新选择旁观目标。 */
record WatchTarget(UUID table, Optional<UUID> round) {
    enum Action { RETURN, STOP, OPEN }

    static boolean supportsSpectators(GameDefinition game) {
        return ColorCards.GAME.equals(game);
    }

    boolean canWatch(GameDefinition game) {
        // 两款都可以从桌旁查看准备房间。斗地主不订阅局中旁观。
        return supportsSpectators(game) || round.isEmpty() && Doudizhu.GAME.equals(game);
    }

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
