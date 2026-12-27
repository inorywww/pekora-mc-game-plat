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
        boolean weather = event.getStage() == RenderLevelStageEvent.Stage.AFTER_WEATHER;
        if (!weather && event.getStage() != RenderLevelStageEvent.Stage.AFTER_SKY) return;
        if (event.getCamera().getFluidInCamera() != FogType.NONE) return;
        StormDome.draw(event.getPoseStack(), weather, event.getCamera().getPosition());
    }

    @SubscribeEvent
    public static void fog(ViewportEvent.ComputeFogColor event) {
        if (event.getCamera().getFluidInCamera() != FogType.NONE) return;
        var sky = StormSky.current();
        // 初档保留蓝天与远景，威力增加后才把冷雾压到地平线。
        float k = sky.intensity() * (.46f + .09f * (sky.power() - 2));
        if (k == 0) return;
        event.setRed(event.getRed() * (1 - .51f * k));
        event.setGreen(event.getGreen() * (1 - .49f * k));
        event.setBlue(event.getBlue() * (1 - .46f * k));
    }
}
