package dev.gameplat.common.world.room;

import dev.gameplat.common.world.table.TableBlockEntity;
import dev.gameplat.engine.GameDefinition;
import dev.gameplat.engine.games.colorcards.rules.ColorCards;
import dev.gameplat.engine.games.doudizhu.Doudizhu;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

import java.util.UUID;

/** 桌边查房只在准备阶段有效，开局后不能沿用它订阅对局。 */
record WatchTarget(UUID table) {
    boolean canWatch(GameDefinition game) {
        return ColorCards.GAME.equals(game) || Doudizhu.GAME.equals(game);
    }

    boolean matches(UUID currentTable, boolean active) {
        return table.equals(currentTable) && !active;
    }

    static boolean reachable(ServerPlayer player, TableBlockEntity table) {
        return table != null && player.isAlive()
                && inRange(table.getLevel() == player.level(), !table.isRemoved(), table.getBlockPos(), player.position())
                && player.level().hasChunkAt(table.getBlockPos())
                && player.level().getBlockEntity(table.getBlockPos()) == table;
    }

    static boolean inRange(boolean sameLevel, boolean liveTable, BlockPos center, Vec3 position) {
        return sameLevel && liveTable && center.closerToCenterThan(position, 8);
    }
}
