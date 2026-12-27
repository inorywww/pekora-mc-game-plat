package dev.gameplat.forge.client;

import dev.gameplat.common.client.colorcards.tabletop.weather.StormDome;
import dev.gameplat.common.client.colorcards.tabletop.weather.StormSky;
import dev.gameplat.forge.GamePlat;
import net.minecraft.world.level.material.FogType;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.client.event.ViewportEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = GamePlat.MOD_ID, value = Dist.CLIENT)
public final class StormEvents {
    private StormEvents() {}

    @SubscribeEvent
    public static void sky(RenderLevelStageEvent event) {
        if (event.getStage() == RenderLevelStageEvent.Stage.AFTER_SKY
                && event.getCamera().getFluidInCamera() == FogType.NONE) {
            StormDome.draw(event.getPoseStack(), StormSky.current());
        }
    }

    @SubscribeEvent
    public static void fog(ViewportEvent.ComputeFogColor event) {
        if (event.getCamera().getFluidInCamera() != FogType.NONE) return;
        float k = StormSky.current().intensity();
        if (k == 0) return;
        event.setRed(event.getRed() * (1 - .66f * k));
        event.setGreen(event.getGreen() * (1 - .72f * k));
        event.setBlue(event.getBlue() * (1 - .48f * k));
    }
}
