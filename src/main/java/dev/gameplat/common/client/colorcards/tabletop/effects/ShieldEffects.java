package dev.gameplat.common.client.colorcards.tabletop.effects;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.gameplat.common.client.colorcards.tabletop.layout.TabletopLayout;
import dev.gameplat.common.client.colorcards.tabletop.scene.TabletopScene;
import dev.gameplat.engine.games.colorcards.event.CardEffect;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.world.phys.Vec3;

import static dev.gameplat.common.client.colorcards.tabletop.effects.EffectGeometry.*;

/** 主动护盾和防御护盾。 */
public final class ShieldEffects {
    private ShieldEffects() {}

    /** 护盾 0.6 秒效果：主动护盾在弃牌堆外缘扩散清色银白波纹；防御护盾在席位前方撑起蓝白弧面并消散。 */
    public static void drawShieldEffect(TabletopLayout layout, TabletopScene.ShieldEffect shield, PoseStack pose,
                                        MultiBufferSource buffers, int light, int overlay) {
        float progress = clamp01(shield.progress());
        if (shield.use() == CardEffect.ShieldUse.ACTIVE) {
            drawActiveShieldClearRing(layout, progress, pose, buffers, light, overlay);
            return;
        }
        drawDefenseShieldArc(layout, shield.chair(), shield.use() == CardEffect.ShieldUse.LIGHTNING,
                progress, pose, buffers, light, overlay);
    }

    private static void drawActiveShieldClearRing(TabletopLayout layout, float progress, PoseStack pose,
                                                  MultiBufferSource buffers, int light, int overlay) {
        float fade = Math.min(1f, Math.min(progress / 0.15f, (1f - progress) / 0.45f));
        int alpha = Math.round(fade * 190);
        if (alpha <= 4) return;
        float eased = smoothstep(progress);
        var center = layout.discard().anchor().offset(0, 0, 0.03);
        double innerR = 0.21 + 0.13 * eased;
        double outerR = innerR + 0.045 * (1.0 - 0.35 * eased);
        int color = (alpha << 24) | 0xDCEFFF;

        VertexConsumer out = buffers.getBuffer(RenderType.entityTranslucent(WHITE));
        PoseStack.Pose frame = pose.last();
        int segments = 24;
        for (int i = 0; i < segments; i++) {
            double a0 = (Math.PI * 2.0 * i) / segments;
            double a1 = (Math.PI * 2.0 * (i + 1)) / segments;
            flatQuad(frame, out, light, overlay,
                    center.x + Math.cos(a0) * innerR, center.y, center.z + Math.sin(a0) * innerR,
                    center.x + Math.cos(a0) * outerR, center.y, center.z + Math.sin(a0) * outerR,
                    center.x + Math.cos(a1) * outerR, center.y, center.z + Math.sin(a1) * outerR,
                    center.x + Math.cos(a1) * innerR, center.y, center.z + Math.sin(a1) * innerR,
                    color, color);
        }
    }

    /** 在防御席前方朝桌心绘制约 0.6 秒蓝白防御弧面，最高点严格低于 1.75 格渲染上界。 */
    private static void drawDefenseShieldArc(TabletopLayout layout, int chair, boolean lightning, float progress,
                                             PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        if (chair < 0) return;
        float open = progress < 0.18f ? smoothstep(progress / 0.18f) : 1.0f;
        float fade = progress < 0.15f ? progress / 0.15f
                : progress > 0.55f ? (1.0f - progress) / 0.45f : 1.0f;
        int bodyAlpha = Math.round(clamp01(fade) * 150);
        if (bodyAlpha <= 4) return;

        var anchor = layout.hand(chair);
        double expand = progress > 0.55f ? smoothstep((progress - 0.55f) / 0.45f) * 0.04 : 0.0;
        double radius = 0.28 + expand;
        double centerInward = 0.24 - radius;
        double maxAngle = Math.toRadians(52.0) * (0.35 + 0.65 * open);
        double yBottom = 0.06;
        double yTop = 0.06 + 0.36 * open;

        // 持盾中段闪过柔和蓝白抵挡高光，挡雷时额外增强电白冲击脊线。
        float flash = (float) Math.sin(Math.PI * clamp01((progress - 0.12f) / 0.48f));
        int baseRgb = lightning ? 0x7ED8FF : 0x62C4FF;
        int edgeRgb = 0xEAF9FF;
        int rimAlpha = Math.min(245, Math.round(clamp01(fade) * (205 + 40 * Math.max(0f, flash))));

        VertexConsumer out = buffers.getBuffer(RenderType.entityTranslucent(WHITE));
        PoseStack.Pose frame = pose.last();
        int segments = 12;
        for (int i = 0; i < segments; i++) {
            double u0 = i / (double) segments;
            double u1 = (i + 1) / (double) segments;
            double a0 = -maxAngle + 2.0 * maxAngle * u0;
            double a1 = -maxAngle + 2.0 * maxAngle * u1;
            double r0 = Math.sin(a0) * radius;
            double in0 = centerInward + Math.cos(a0) * radius;
            double r1 = Math.sin(a1) * radius;
            double in1 = centerInward + Math.cos(a1) * radius;

            double bell0 = Math.sin(Math.PI * u0);
            double bell1 = Math.sin(Math.PI * u1);
            int c0 = (Math.max(8, Math.round(bodyAlpha * (float) (0.45 + 0.55 * bell0))) << 24) | baseRgb;
            int c1 = (Math.max(8, Math.round(bodyAlpha * (float) (0.45 + 0.55 * bell1))) << 24) | baseRgb;

            Vec3 b0 = anchor.offset(r0, in0, yBottom);
            Vec3 b1 = anchor.offset(r1, in1, yBottom);
            Vec3 t0 = anchor.offset(r0, in0, yTop);
            Vec3 t1 = anchor.offset(r1, in1, yTop);
            quad3d(frame, out, light, overlay, b0, b1, t1, t0, c0, c1);

            // 弧面上下亮白护边与挡雷顶部电弧冲击亮带。
            double rimThick = lightning ? 0.032 : 0.022;
            int topColor0 = (Math.max(8, Math.round(rimAlpha * (float) (0.40 + 0.60 * bell0))) << 24)
                    | (lightning ? 0xFFFFFF : edgeRgb);
            int topColor1 = (Math.max(8, Math.round(rimAlpha * (float) (0.40 + 0.60 * bell1))) << 24)
                    | (lightning ? 0xFFFFFF : edgeRgb);
            quad3d(frame, out, light, overlay,
                    anchor.offset(r0, in0, Math.max(yBottom, yTop - rimThick)),
                    anchor.offset(r1, in1, Math.max(yBottom, yTop - rimThick)),
                    t1, t0, topColor0, topColor1);
            int botColor0 = (Math.max(8, Math.round(rimAlpha * 0.65f * (float) (0.35 + 0.65 * bell0))) << 24) | edgeRgb;
            int botColor1 = (Math.max(8, Math.round(rimAlpha * 0.65f * (float) (0.35 + 0.65 * bell1))) << 24) | edgeRgb;
            quad3d(frame, out, light, overlay,
                    b0, b1,
                    anchor.offset(r1, in1, Math.min(yTop, yBottom + 0.018)),
                    anchor.offset(r0, in0, Math.min(yTop, yBottom + 0.018)),
                    botColor0, botColor1);
        }
    }
}
