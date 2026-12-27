package dev.gameplat.common.client.colorcards.tabletop.effects;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import dev.gameplat.common.client.ClientColorCards;
import dev.gameplat.common.client.colorcards.screen.MatchDisplay;
import dev.gameplat.common.client.colorcards.tabletop.layout.TabletopLayout;
import dev.gameplat.common.client.colorcards.tabletop.lightning.CloudView;
import dev.gameplat.common.client.colorcards.tabletop.lightning.LightningModel;
import dev.gameplat.common.client.colorcards.tabletop.scene.TabletopScene;
import dev.gameplat.common.client.colorcards.tabletop.weather.StormPass;
import dev.gameplat.common.client.colorcards.tabletop.weather.StormSky;
import dev.gameplat.common.client.colorcards.tabletop.weather.StormTextures;
import dev.gameplat.common.client.effect.ShaderPack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;

import java.util.function.Function;

/** 头顶云及云影仅在本桌入座时显示。命中的雷道作为公共桌面动作保留。 */
public final class LightningEffects {
    private final RenderType layer;
    private final RenderType haloLayer;

    public LightningEffects(Function<ResourceLocation, RenderType> unlit) {
        // 云团各面的颜色由模型控制，避免方向光再次压暗雷芯和外光。
        var white = ResourceLocation.tryParse("minecraft:textures/misc/white.png");
        layer = unlit.apply(white);
        // 光晕和席前映光不写深度。主雷与分叉的亮芯均需挡住稍后绘制的远云。
        haloLayer = RenderType.entityTranslucentEmissive(white, false);
    }

    public void draw(BlockPos table, TabletopLayout layout, TabletopScene scene, boolean paused,
                     boolean decorate, long nowMillis, PoseStack pose, MultiBufferSource buffers,
                     int overlay) {
        if (scene.lightning().isEmpty() && scene.lightningStrike().isEmpty()) return;
        if (StormPass.INSTANCE.late()) {
            if (!ShaderPack.shadowPass() && (scene.lightningStrike().isPresent() || StormSky.onTable(table))) {
                StormPass.INSTANCE.submit(table, layout, scene, trayLift(table, layout, scene), paused, decorate, nowMillis);
            }
            return;
        }
        var cloud = LightningModel.Cloud.select(StormSky.onTable(table), StormTextures.current().billow().isPresent());
        if (cloud == LightningModel.Cloud.HIDDEN && scene.lightningStrike().isEmpty()) return;
        var mc = Minecraft.getInstance();
        var camera = mc.getEntityRenderDispatcher().cameraOrientation();
        var view = CloudView.at(mc.gameRenderer.getMainCamera().getPosition(), table,
                RenderSystem.getProjectionMatrix().m11());
        var out = buffers.getBuffer(layer);
        LightningModel.draw(layout, scene.lightning().orElse(null), scene.lightningCheck().orElse(null),
                scene.lightningStrike().orElse(null), trayLift(table, layout, scene), paused, decorate, nowMillis, cloud,
                pose.last(), out, () -> buffers.getBuffer(haloLayer), camera, overlay, view);
    }

    // 只有受击者自己的第一人称需要避让手牌。未遮挡、环顾、第三人称与其他席仍看到真实桌沿。
    private static double trayLift(BlockPos table, TabletopLayout layout, TabletopScene scene) {
        var mc = Minecraft.getInstance();
        var camera = mc.gameRenderer.getMainCamera();
        if (camera.isDetached() || camera.getEntity() != mc.player || mc.options.hideGui) return 0;
        var view = ClientColorCards.current().orElse(null);
        if (view == null || view.personal().isEmpty() || !view.center().equals(table)
                || !MatchDisplay.mountedHere(mc, view)) return 0;
        var strike = scene.lightningStrike().orElse(null);
        var cloud = scene.lightning().orElse(null);
        if (strike != null && strike.outcome() != TabletopScene.StrikeOutcome.HAND_STRIKE) return 0;
        int chair = strike != null ? strike.chair() : cloud.chair();
        double factor = 1;
        if (strike == null && cloud.phase() == TabletopScene.LightningPhase.PASSING) {
            // 云进出本席的末段才逐渐贴近牌托。
            if (cloud.progress() >= .5) chair = cloud.targetChair();
            factor = Math.max(0, 1 - 4 * Math.min(cloud.progress(), 1 - cloud.progress()));
            if (cloud.summoned() && cloud.progress() < .5) return 0;
        }
        for (var hand : scene.hands()) {
            if (hand.chairIndex() != chair || hand.seat() != view.personal().get().seat()) continue;
            var target = layout.hand(chair).offset(0, .16, .04)
                    .add(table.getX(), table.getY(), table.getZ()).subtract(camera.getPosition());
            double yaw = Math.toRadians(camera.getYRot());
            double depth = target.z * Math.cos(yaw) - target.x * Math.sin(yaw);
            float top = ClientColorCards.display().trayTop(mc.getWindow().getGuiScaledHeight());
            return factor * lift(depth, -target.y, camera.getXRot(), RenderSystem.getProjectionMatrix().m11(), top);
        }
        return 0;
    }

    static double lift(double depth, double drop, float pitch, float projection, float trayTop) {
        if (depth < .9 || pitch < 0 || pitch > 45 || !Float.isFinite(projection) || projection <= 0 || trayTop >= 1) {
            return 0;
        }
        // 从牌托上沿往上留 2% 屏高，按垂直投影反解同一水平落点需要抬高多少格。
        double angle = Math.toRadians(pitch) + Math.atan((2 * (trayTop - .02) - 1) / projection);
        return Math.max(0, Math.min(.46, drop - depth * Math.tan(angle)));
    }

    /** 旧版护盾在桌面上方截住雷束。 */
    public static Vec3 strikeTarget(TabletopLayout layout, TabletopScene.LightningStrike strike) {
        return LightningModel.strikeTarget(layout, strike);
    }
}
