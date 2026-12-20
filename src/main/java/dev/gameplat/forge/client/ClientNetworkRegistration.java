package dev.gameplat.forge.client;

import dev.gameplat.common.client.ClientColorCards;
import dev.gameplat.common.client.ClientLeaderboard;
import dev.gameplat.common.client.ClientRoom;
import dev.gameplat.common.client.ClientTabletops;
import dev.gameplat.forge.GamePlat;
import dev.gameplat.forge.network.ClientboundHandlers;
import net.minecraft.client.Minecraft;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;

@Mod.EventBusSubscriber(modid = GamePlat.MOD_ID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class ClientNetworkRegistration {
    private ClientNetworkRegistration() {}

    @SubscribeEvent
    public static void register(FMLClientSetupEvent event) {
        ClientboundHandlers.install(new ClientboundHandlers(
                update -> ClientRoom.replace(update.view(), update.panel()),
                update -> ClientColorCards.replace(update.snapshot(), update.panel()),
                ClientLeaderboard::receive,
                (source, update) -> {
                    // 应用消息时再检查连接与维度，切换世界后不能把旧桌面带入新世界。
                    var level = Minecraft.getInstance().level;
                    if (level != null) ClientTabletops.receive(source, level.dimension().location(), update);
                }));
    }
}
