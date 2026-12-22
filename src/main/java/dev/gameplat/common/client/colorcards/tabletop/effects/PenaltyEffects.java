package dev.gameplat.common.client.colorcards.tabletop.effects;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.gameplat.common.client.colorcards.tabletop.style.PenaltyStyle;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.world.phys.Vec3;

import static dev.gameplat.common.client.colorcards.tabletop.effects.EffectGeometry.*;

/** 数字旁的汗滴和惩罚传递轨迹。 */
public final class PenaltyEffects {
    private PenaltyEffects() {}

    public static void drawDrops(Vec3 center, PenaltyStyle style, float scale, float alphaFactor,
                                 PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        if (style.drops() == 0 || alphaFactor < .02f) return;
        int color = (Math.round(clamp01(alphaFactor) * 241) << 24) | 0x70DFFF;
        pose.pushPose();
        pose.translate(center.x, center.y, center.z);
        pose.mulPose(Minecraft.getInstance().getEntityRenderDispatcher().cameraOrientation());
        pose.scale(scale, scale, scale);
        VertexConsumer out = buffers.getBuffer(RenderType.entityTranslucent(WHITE));
        for (int i = 0; i < style.drops(); i++) {
            float x = i == 0 ? -.177f : .177f;
            float y = i == 0 ? .01f : -.01f;
            billboardQuad(pose.last(), out, light, overlay, x, y + .075f, x + .031f, y, x, y - .034f, x - .031f, y, color);
            billboardQuad(pose.last(), out, light, overlay, x, y + .04f, x + .011f, y, x, y - .01f, x - .011f, y,
                    (color & 0xFF000000) | 0xE2FCFF);
        }
        pose.popPose();
    }

    public static Vec3 penaltyPoint(Vec3 from, Vec3 to, double arcHeight, float t) {
        return arcPoint(from, to, arcHeight, clamp01(t));
    }
}
