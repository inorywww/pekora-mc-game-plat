package dev.gameplat.forge.event;

import dev.gameplat.common.world.table.ActiveMatches;
import dev.gameplat.common.world.table.SeatEntity;
import dev.gameplat.forge.GamePlat;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = GamePlat.MOD_ID)
public final class SeatEvents {
    private SeatEvents() {}

    @SubscribeEvent
    public static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            ActiveMatches.onPlayerLogin(player.getUUID());
        }
    }

    @SubscribeEvent
    public static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        // Forge 在保存玩家位置前通知退出，此时仍能选择椅子旁的安全落点。
        var player = event.getEntity();
        if (player.level().isClientSide) return;
        if (player.getVehicle() instanceof SeatEntity seat) {
            seat.dismountForLogout();
        }
        // 已先潜行离座（AWAY）再下线的参与者也要同步切为 OFFLINE。
        ActiveMatches.onPlayerLogout(player.getUUID());
    }

    @SubscribeEvent
    public static void onDeath(LivingDeathEvent event) {
        // 对局中死亡视为在线暂离（AWAY），保留席位绑定，回到原桌可自动归位。
        if (event.getEntity() instanceof ServerPlayer player && !player.level().isClientSide
                && player.getVehicle() instanceof SeatEntity seat) {
            seat.dismountAndDiscard();
        }
    }

    @SubscribeEvent
    public static void onChangeDimension(PlayerEvent.PlayerChangedDimensionEvent event) {
        // 切换维度同样视为在线暂离（AWAY），保留席位绑定。
        if (event.getEntity() instanceof ServerPlayer player && !player.level().isClientSide
                && player.getVehicle() instanceof SeatEntity seat) {
            seat.dismountAndDiscard();
        }
    }
}
