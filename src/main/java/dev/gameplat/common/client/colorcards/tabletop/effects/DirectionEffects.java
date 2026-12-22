package dev.gameplat.common.client.colorcards.tabletop.effects;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.gameplat.common.client.colorcards.tabletop.layout.TabletopLayout;
import dev.gameplat.common.client.colorcards.tabletop.scene.TabletopScene;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.world.phys.Vec3;

import java.util.Optional;

import static dev.gameplat.common.client.colorcards.tabletop.effects.EffectGeometry.*;

/** 方向环、反转和跳过标记。 */
public final class DirectionEffects {
    private DirectionEffects() {}

    static double leafAngle(boolean clockwise, float t) {
        return (clockwise ? 1 : -1) * smoothstep(t) * Math.PI * 1.5;
    }

    static double stampLift(float t) {
        if (t < .28f) return .18 * (1 - Math.pow(t / .28, 2));
        double u = clamp01((t - .28f) / .27f);
        return .045 * 4 * u * (1 - u);
    }

    /**
     * 绘制中央常驻/翻转方向箭头环；反转期间在 0.5 秒内翻转箭头并亮起指向目标席的方向弧线，
     * 防御反转以暖橙色表现沿原路反弹，暂停时停止转动。
     */
    public static void drawDirectionRing(TabletopLayout layout, boolean steadyClockwise, boolean paused,
                                         Optional<TabletopScene.ReverseEffect> reverse, long nowMillis, boolean decorate,
                                         PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        var center = layout.discard().anchor().offset(0, 0, 0.02);
        boolean active = reverse.isPresent();
        boolean clockwise = active ? reverse.get().clockwise() : steadyClockwise;
        float flip = active ? clamp01(reverse.get().progress()) : -1f;

        // 翻转前半段沿旧方向减速收缩，后半段翻至新方向加速展开。
        boolean visualClockwise = (active && flip < 0.5f) ? !clockwise : clockwise;
        float flipScale = active ? Math.max(0.15f, Math.abs(1f - 2f * flip)) : 1f;
        double baseAngle = paused ? 0.0 : ((nowMillis % 8000L) / 8000.0) * (Math.PI * 2.0);
        if (active) {
            baseAngle += smoothstep(flip) * Math.PI * 0.75;
        }
        double dirSign = visualClockwise ? 1.0 : -1.0;
        double startPhase = dirSign * baseAngle;

        int rgb = !active ? 0xE6C784 : (reverse.get().defense() ? 0xFFA252 : 0x9FD965);
        int alpha = active ? Math.round(140 + 100 * (float) Math.sin(Math.PI * flip)) : 95;
        int color = (Math.min(255, alpha) << 24) | rgb;

        VertexConsumer out = buffers.getBuffer(RenderType.entityTranslucent(WHITE));
        PoseStack.Pose frame = pose.last();
        double radius = 0.36;
        double halfWidth = 0.022 * flipScale;
        double arcSpan = Math.PI * 0.55;
        int segments = 8;

        for (int arm = 0; arm < 2; arm++) {
            if (decorate && active && flip < 1) {
                double angle = leafAngle(clockwise, flip) + arm * Math.PI;
                Vec3 at = ringPoint(center, .41, angle).add(0, .065 * Math.sin(flip * Math.PI), 0);
                OrchardDecor.leaf(frame, out, light, overlay, at, angle + (clockwise ? 1.25 : -1.25),
                        .085, (Math.round(255 * (float) Math.sin(Math.PI * flip)) << 24) | 0xA9DF59);
            }
            double armStart = startPhase + arm * Math.PI;
            for (int i = 0; i < segments; i++) {
                double a0 = armStart + dirSign * (arcSpan * i / segments);
                double a1 = armStart + dirSign * (arcSpan * (i + 1) / segments);
                Vec3 p0 = ringPoint(center, radius, a0);
                Vec3 p1 = ringPoint(center, radius, a1);
                double r0x = Math.cos(a0), r0z = Math.sin(a0);
                double r1x = Math.cos(a1), r1z = Math.sin(a1);
                flatQuad(frame, out, light, overlay,
                        p0.x - r0x * halfWidth, p0.y, p0.z - r0z * halfWidth,
                        p0.x + r0x * halfWidth, p0.y, p0.z + r0z * halfWidth,
                        p1.x + r1x * halfWidth, p1.y, p1.z + r1z * halfWidth,
                        p1.x - r1x * halfWidth, p1.y, p1.z - r1z * halfWidth,
                        color, color);
            }
            // 箭头的三角尖端指向当前旋转方向。
            double tipAngle = armStart + dirSign * arcSpan;
            double headBase = tipAngle - dirSign * 0.14;
            Vec3 tip = ringPoint(center, radius, tipAngle + dirSign * 0.10);
            Vec3 left = ringPoint(center, radius + 0.055 * flipScale, headBase);
            Vec3 right = ringPoint(center, radius - 0.055 * flipScale, headBase);
            flatQuad(frame, out, light, overlay,
                    left.x, left.y, left.z,
                    right.x, right.y, right.z,
                    tip.x, tip.y, tip.z,
                    tip.x, tip.y, tip.z,
                    color, color);
        }

        // 反转生效期间绘制指向下一席（或防御反弹返回来源席）的弧形指向光带。
        if (active) {
            var effect = reverse.get();
            if (effect.sourceChair() >= 0 && effect.targetChair() >= 0) {
                var from = layout.hand(effect.sourceChair()).offset(0, 0.10, 0.24);
                var to = layout.hand(effect.targetChair()).offset(0, 0.10, 0.24);
                drawSweepingArc(from, to, effect.defense() ? 0.30 : 0.22, 0.045,
                        effect.defense() ? 0xFF9C4A : 0xA8D765,
                        flip < 0.99f ? flip : 0.55f, pose, buffers, light, overlay);
            }
        }
    }

    /** 绘制 0.6 秒跳过禁止符号（⊘）；防御跳过时额外绘制绕过本席顺向传递的弧形光带。 */
    public static void drawSkipEffect(TabletopLayout layout, TabletopScene.SkipEffect skip, PoseStack pose,
                                      MultiBufferSource buffers, int light, int overlay) {
        float progress = clamp01(skip.progress());
        float fade = Math.min(1f, Math.min(progress / 0.15f, (1f - progress) / 0.25f));
        int alpha = Math.round(fade * 225);
        if (alpha <= 4) return;

        int anchorChair = skip.bypass() ? skip.sourceChair() : skip.targetChair();
        if (anchorChair >= 0) {
            var point = layout.hand(anchorChair).offset(0, 0.14, 0.40 + stampLift(progress));
            float scale = 1f + .17f * Math.max(0, 1 - Math.abs(progress - .28f) / .10f);
            int rgb = skip.bypass() ? 0xFFA454 : 0xFF5C5C;
            int color = (alpha << 24) | rgb;
            pose.pushPose();
            try {
                pose.translate(point.x, point.y, point.z);
                pose.mulPose(Minecraft.getInstance().getEntityRenderDispatcher().cameraOrientation());
                pose.scale(scale, scale - (scale - 1) * 1.7f, scale);
                drawForbiddenRing(pose.last(), buffers.getBuffer(RenderType.entityTranslucent(WHITE)),
                        light, overlay, color);
            } finally {
                pose.popPose();
            }
        }

        // 防御跳过：惩罚绕过本席，沿顺向弧线传给下一席。
        if (skip.bypass() && skip.sourceChair() >= 0 && skip.targetChair() >= 0) {
            var from = layout.hand(skip.sourceChair()).offset(0, 0.10, 0.26);
            var to = layout.hand(skip.targetChair()).offset(0, 0.10, 0.26);
            drawSweepingArc(from, to, 0.30, 0.05, 0xFFA454, progress, pose, buffers, light, overlay);
        }
    }

    private static void drawForbiddenRing(PoseStack.Pose frame, VertexConsumer out,
                                          int light, int overlay, int color) {
        float outerR = 0.145f;
        float innerR = 0.105f;
        int segments = 16;
        for (int i = 0; i < segments; i++) {
            double a0 = (Math.PI * 2.0 * i) / segments;
            double a1 = (Math.PI * 2.0 * (i + 1)) / segments;
            float ox0 = (float) (Math.cos(a0) * outerR), oy0 = (float) (Math.sin(a0) * outerR);
            float ix0 = (float) (Math.cos(a0) * innerR), iy0 = (float) (Math.sin(a0) * innerR);
            float ox1 = (float) (Math.cos(a1) * outerR), oy1 = (float) (Math.sin(a1) * outerR);
            float ix1 = (float) (Math.cos(a1) * innerR), iy1 = (float) (Math.sin(a1) * innerR);
            billboardQuad(frame, out, light, overlay, ix0, iy0, ox0, oy0, ox1, oy1, ix1, iy1, color);
        }
        // 中央 45° 斜杠。
        float len = 0.115f;
        float thick = 0.020f;
        float d = (float) (len * 0.70710678);
        float t = (float) (thick * 0.70710678);
        billboardQuad(frame, out, light, overlay,
                -d - t, d - t, -d + t, d + t, d + t, -d + t, d - t, -d - t, color);
    }
}
