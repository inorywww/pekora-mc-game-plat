package dev.gameplat.forge.client;

import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.logging.LogUtils;
import dev.gameplat.common.client.colorcards.tabletop.bloom.BloomAssets;
import dev.gameplat.common.client.colorcards.tabletop.weather.StormTextures;
import dev.gameplat.common.client.effect.FlowMaterial;
import dev.gameplat.common.client.ui.UiTexture;
import dev.gameplat.forge.GamePlat;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManagerReloadListener;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RegisterClientReloadListenersEvent;
import net.minecraftforge.client.event.RegisterShadersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.lwjgl.opengl.GL20;

import java.io.IOException;

/** 资源包切换或按 F3 + T 重载时刷新程序绘制与覆盖贴图的解析缓存。 */
@Mod.EventBusSubscriber(modid = GamePlat.MOD_ID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class ClientResourceRegistration {
    private ClientResourceRegistration() {}

    @SubscribeEvent
    public static void registerReloadListeners(RegisterClientReloadListenersEvent event) {
        event.registerReloadListener((ResourceManagerReloadListener) manager -> {
            UiTexture.clearCache();
            BloomAssets.reload(manager);
            StormTextures.reload(manager);
        });
    }

    @SubscribeEvent
    public static void registerMaterials(RegisterShadersEvent event) {
        // 旧实例随本轮重载由 GameRenderer 回收，不能在新程序缺失时继续持有。
        FlowMaterial.install(null);
        var id = ResourceLocation.tryBuild(GamePlat.MOD_ID, "effect_flow");
        try {
            var shader = new ShaderInstance(event.getResourceProvider(), id, DefaultVertexFormat.POSITION_TEX_COLOR);
            if (GlStateManager.glGetProgrami(shader.getId(), GL20.GL_LINK_STATUS) == 0
                    || !FlowMaterial.compatible(shader)) {
                shader.close();
                throw new IOException("Shader did not link or has incompatible uniforms");
            }
            event.registerShader(shader, FlowMaterial::install);
        } catch (IOException | RuntimeException ex) {
            LogUtils.getLogger().warn("Cannot load {}. Using standard effect materials: {}", id, ex.toString());
        }
    }
}
