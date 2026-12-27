package dev.gameplat.forge.client;

import dev.gameplat.common.client.colorcards.tabletop.effects.LightningEffects;
import dev.gameplat.common.client.colorcards.tabletop.render.TabletopRenderer;
import dev.gameplat.common.client.computer.ComputerRenderer;
import dev.gameplat.common.client.doudizhu.DoudizhuRenderer;
import dev.gameplat.engine.games.doudizhu.Doudizhu;
import dev.gameplat.forge.GamePlat;
import dev.gameplat.forge.registry.FurnitureRegistry;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.ForgeRenderTypes;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = GamePlat.MOD_ID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class TableRendererRegistration {
    private TableRendererRegistration() {}

    @SubscribeEvent
    public static void register(EntityRenderersEvent.RegisterRenderers event) {
        event.registerBlockEntityRenderer(FurnitureRegistry.TABLE_ENTITY.get(), context -> {
            var colors = new TabletopRenderer(context, new LightningEffects(ForgeRenderTypes::getUnlitTranslucent));
            var poker = new DoudizhuRenderer(context);
            var computers = new ComputerRenderer(context);
            return (table, tick, pose, buffers, light, overlay) -> {
                computers.render(table, tick, pose, buffers);
                if (Doudizhu.GAME.equals(table.game())) poker.render(table, tick, pose, buffers, light, overlay);
                else colors.render(table, tick, pose, buffers, light, overlay);
            };
        });
    }
}
