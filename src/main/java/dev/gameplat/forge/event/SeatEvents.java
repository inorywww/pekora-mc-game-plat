package dev.gameplat.forge.event;

import dev.gameplat.common.world.table.SeatEntity;
import dev.gameplat.forge.GamePlat;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = GamePlat.MOD_ID)
public final class SeatEvents {
    private SeatEvents() {}

    @SubscribeEvent
    public static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        // Forge 在保存玩家位置前通知退出，此时仍能选择椅子旁的安全落点。
        var player = event.getEntity();
        if (!player.level().isClientSide && player.getVehicle() instanceof SeatEntity seat) {
            seat.dismountAndDiscard();
        }
    }
}
