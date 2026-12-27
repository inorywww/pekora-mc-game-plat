package dev.gameplat.common.client.colorcards.tabletop.wheel;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import dev.gameplat.common.client.colorcards.tabletop.layout.PileProfile;
import dev.gameplat.common.client.colorcards.tabletop.layout.TabletopLayout;
import dev.gameplat.common.world.seat.SeatEntity;
import dev.gameplat.common.world.table.TableSeats;
import dev.gameplat.engine.games.colorcards.view.PublicWheel;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import org.joml.Quaternionf;

import java.util.UUID;

/** 桌心弃牌堆上方的独立盘面，只旋转本地绘制坐标，不改变相机或玩家朝向。 */
public final class WheelRenderer {
    private static final ResourceLocation WHITE = ResourceLocation.tryParse("minecraft:textures/block/white_concrete.png");
    private final WheelPlacement.Anchor anchor = new WheelPlacement.Anchor();

    public void draw(PublicWheel wheel, TabletopLayout layout, int discards, BlockPos table, UUID round,
                     PoseStack pose, MultiBufferSource buffers, int overlay) {
        var frame = WheelMotion.sample(wheel);
        if (frame.scale() <= .001f) return;
        var mc = Minecraft.getInstance();
        var camera = mc.gameRenderer.getMainCamera();
        var placement = WheelPlacement.SPECTATOR;
        // 只适配本桌的第一人称座位。旁观另一桌及第三人称仍遵守世界距离。
        if (mc.player != null && mc.level != null && camera.getEntity() == mc.player && !camera.isDetached()
                && mc.player.getVehicle() instanceof SeatEntity seat && !seat.isRemoved()
                && TableSeats.ownerOf(mc.level, seat.chairPosition()).filter(table::equals).isPresent()) {
            var eye = camera.getPosition();
            var base = layout.discard().anchor();
            var center = base.world(table);
            double horizontal = Math.hypot(center.x - eye.x, center.z - eye.z);
            // 用满堆作为下限，飞牌途中洗牌不会改变尺寸。
            double floor = base.base().y + PileProfile.of(124).height() + .005;
            placement = anchor.seated(round, wheel.turnId(), horizontal, eye.y - table.getY(), camera.getXRot(),
                    RenderSystem.getProjectionMatrix().m11(), floor);
        }
        if (frame.jackpot() && frame.scatter() < 1) {
            WheelWave.draw(frame.scatter(), layout, pose.last(),
                    buffers.getBuffer(RenderType.entityTranslucent(WHITE)), overlay);
        }
        draw(frame, layout, discards, placement, mc.getEntityRenderDispatcher().cameraOrientation(), pose,
                buffers.getBuffer(RenderType.entityCutoutNoCull(WHITE)), overlay);
    }

    static void draw(WheelMotion.Frame frame, TabletopLayout layout, int discards, WheelPlacement placement,
                     Quaternionf camera, PoseStack pose, VertexConsumer out, int overlay) {
        var center = layout.discard().anchor().base();
        double floor = center.y + PileProfile.of(discards).height() + .005;
        float scale = placement.unit() * frame.scale();
        var up = pose.last().normal();
        pose.pushPose();
        try {
            pose.translate(center.x, floor + (placement.centerY() - floor) * frame.scale(), center.z);
            pose.mulPose(camera);
            if (frame.tilt() != 0) pose.mulPose(Axis.XP.rotationDegrees(frame.tilt() * 68));
            // 与原版名牌相同的轴向。局部坐标向右为正 x、向下为正 y。
            pose.scale(-scale, -scale, scale);
            new WheelFace(pose.last(), up, out, LightTexture.FULL_BRIGHT, overlay).draw(frame);
        } finally {
            pose.popPose();
        }
    }
}
