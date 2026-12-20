package dev.gameplat.common.client.colorcards.tabletop.effects;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.gameplat.common.client.colorcards.tabletop.style.PenaltyStyle;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.world.phys.Vec3;

import static dev.gameplat.common.client.colorcards.tabletop.effects.EffectGeometry.*;

/** 普通惩罚的传递路径和能量环。 */
public final class PenaltyEffects {
    private PenaltyEffects() {}

    /** +10 及以上普通惩罚围绕数字绘制旋转能量环（+12 封顶增加外圈），暂停时冻结。 */
    public static void drawPenaltyEnergyRing(Vec3 center, PenaltyStyle style, float scale, float alphaFactor,
                                             boolean paused, long nowMillis, PoseStack pose,
                                             MultiBufferSource buffers, int light, int overlay) {
        if (!style.energyRing()) return;
        int alpha = Math.round(clamp01(alphaFactor) * (style.capped() ? 220 : 175));
        if (alpha <= 4) return;
        double spin = paused ? 0.0 : ((nowMillis % 2400L) / 2400.0) * Math.PI * 2.0;
        int color = (alpha << 24) | (style.rgb() & 0x00FFFFFF);
        pose.pushPose();
        try {
            pose.translate(center.x, center.y, center.z);
            pose.mulPose(Minecraft.getInstance().getEntityRenderDispatcher().cameraOrientation());
            pose.scale(scale, scale, scale);
            VertexConsumer out = buffers.getBuffer(RenderType.entityTranslucent(WHITE));
            drawSegmentedRing(pose.last(), out, light, overlay, 0.145f, 0.175f, spin, 3, color);
            if (style.capped()) {
                int outerColor = (Math.round(alpha * 0.7f) << 24) | 0xFF6B4A;
                drawSegmentedRing(pose.last(), out, light, overlay, 0.195f, 0.215f, -spin * 1.4, 4, outerColor);
            }
        } finally {
            pose.popPose();
        }
    }

    public static Vec3 penaltyPoint(Vec3 from, Vec3 to, double arcHeight, float t) {
        return arcPoint(from, to, arcHeight, clamp01(t));
    }
}
