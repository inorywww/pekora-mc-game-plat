package dev.gameplat.forge.client;

import dev.gameplat.common.client.colorcards.card.CardTextures;
import dev.gameplat.forge.GamePlat;
import net.minecraft.server.packs.resources.ResourceManagerReloadListener;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RegisterClientReloadListenersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** 资源包切换或按 F3 + T 重载时刷新程序绘制与覆盖贴图的解析缓存。 */
@Mod.EventBusSubscriber(modid = GamePlat.MOD_ID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class ClientResourceRegistration {
    private ClientResourceRegistration() {}

    @SubscribeEvent
    public static void registerReloadListeners(RegisterClientReloadListenersEvent event) {
        event.registerReloadListener((ResourceManagerReloadListener) manager -> CardTextures.clearCache());
    }
}
