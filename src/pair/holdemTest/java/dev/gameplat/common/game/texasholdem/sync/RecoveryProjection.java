package dev.gameplat.common.game.texasholdem.sync;

import dev.gameplat.common.game.texasholdem.network.HoldemState;
import dev.gameplat.common.game.texasholdem.session.HoldemSession;
import dev.gameplat.common.world.room.HoldemPanels;
import dev.gameplat.common.world.table.TableBlockEntity;
import dev.gameplat.engine.Presence;
import net.minecraft.server.level.ServerPlayer;

import java.util.Optional;

/** 仅在双人恢复测试读取原席投影，避免调用 current 消费正式同步的开窗标记。 */
public final class RecoveryProjection {
    private RecoveryProjection() {}

    public static HoldemState seated(ServerPlayer player, TableBlockEntity table, HoldemSession session) {
        if (player == null || !HoldemPanels.mounted(player, table, session)) return null;
        var id = player.getUUID();
        int seat = session.seatOf(id).orElseThrow();
        if (!session.controls().allowsPlayer(seat, id)
                || session.isActive() && session.presence(seat).orElseThrow() != Presence.SEATED) return null;
        return HoldemSync.state(player.level().dimension().location(), table.getBlockPos(), session,
                id, true, Optional.empty());
    }
}
