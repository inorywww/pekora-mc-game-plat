package dev.gameplat.forge.client;

import dev.gameplat.common.client.colorcards.tabletop.effects.LightningEffects;
import dev.gameplat.common.client.colorcards.tabletop.render.TabletopRenderer;
import dev.gameplat.common.client.computer.ComputerRenderer;
import dev.gameplat.common.client.doudizhu.DoudizhuRenderer;
import dev.gameplat.common.client.texasholdem.HoldemRenderer;
import dev.gameplat.common.world.table.TableBlockEntity;
import dev.gameplat.engine.GameId;
import dev.gameplat.engine.games.colorcards.rules.ColorCards;
import dev.gameplat.engine.games.doudizhu.Doudizhu;
import dev.gameplat.engine.games.texasholdem.TexasHoldem;
import dev.gameplat.engine.registry.BuiltInGames;
import dev.gameplat.forge.GamePlat;
import dev.gameplat.forge.registry.FurnitureRegistry;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.ForgeRenderTypes;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.Map;

@Mod.EventBusSubscriber(modid = GamePlat.MOD_ID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class TableRendererRegistration {
    private TableRendererRegistration() {}

    // 每次资源重载都使用新的渲染上下文，不能把字体、材质或烘焙模型缓存在静态表里。
    static Map<GameId, BlockEntityRenderer<TableBlockEntity>> renderers(
            BlockEntityRendererProvider.Context context, LightningEffects lightning) {
        return BuiltInGames.REGISTRY.bind(Map.of(
                ColorCards.GAME, new TabletopRenderer(context, lightning),
                Doudizhu.GAME, new DoudizhuRenderer(context),
                TexasHoldem.GAME, new HoldemRenderer(context)));
    }

    @SubscribeEvent
    public static void register(EntityRenderersEvent.RegisterRenderers event) {
        event.registerBlockEntityRenderer(FurnitureRegistry.TABLE_ENTITY.get(), context -> {
            var renderers = renderers(context, new LightningEffects(ForgeRenderTypes::getUnlitTranslucent));
            var computers = new ComputerRenderer(context);
            return (table, tick, pose, buffers, light, overlay) -> {
                var renderer = renderers.get(table.game().id());
                if (renderer == null) return;
                computers.render(table, tick, pose, buffers);
                renderer.render(table, tick, pose, buffers, light, overlay);
            };
        });
    }
}
