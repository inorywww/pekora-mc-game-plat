package dev.gameplat.forge.client;

import dev.gameplat.forge.GamePlat;
import dev.gameplat.forge.registry.SeatRegistry;
import net.minecraft.client.renderer.entity.NoopRenderer;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = GamePlat.MOD_ID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class SeatRendererRegistration {
    private SeatRendererRegistration() {}

    @SubscribeEvent
    public static void register(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(SeatRegistry.SEAT.get(), NoopRenderer::new);
        event.registerEntityRenderer(SeatRegistry.MAID_SEAT.get(), NoopRenderer::new);
        if (ModList.get().isLoaded("touhou_little_maid")) {
            MaidRoomPortrait.install();
        }
    }
}
