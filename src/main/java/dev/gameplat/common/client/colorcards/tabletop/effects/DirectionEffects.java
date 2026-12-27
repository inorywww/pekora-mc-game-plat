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

    /** 桌面常驻箭头与头像于翻转中点换向，主动反转另有立体双箭头。 */
    public static void drawDirectionRing(TabletopLayout layout, boolean steadyClockwise, boolean paused,
                                         Optional<TabletopScene.ReverseEffect> reverse, int discardSize,
                                         long nowMillis, boolean decorate,
                                         PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        var center = layout.discard().anchor().offset(0, 0, 0.02);
        boolean active = reverse.isPresent();
        boolean clockwise = active ? reverse.get().clockwise() : steadyClockwise;
        float flip = active ? clamp01(reverse.get().progress()) : -1f;

        // 翻转前半段沿旧方向减速收缩，后半段翻至新方向加速展开。
        boolean visualClockwise = active ? reverse.get().visualClockwise() : clockwise;
        float flipScale = active ? Math.max(0.15f, Math.abs(1f - 2f * flip)) : 1f;
        double baseAngle = paused ? 0.0 : ((nowMillis % 8000L) / 8000.0) * (Math.PI * 2.0);
        if (active) {
            baseAngle += smoothstep(flip) * Math.PI;
        }
        double dirSign = visualClockwise ? 1.0 : -1.0;
        double startPhase = dirSign * baseAngle;

        int rgb = !active ? 0xE6C784 : (reverse.get().defense() ? 0xFFA252 : 0x9FD965);
        int alpha = active ? Math.round(140 + 100 * (float) Math.sin(Math.PI * flip)) : 95;
        int color = (Math.min(255, alpha) << 24) | rgb;

        VertexConsumer out = buffers.getBuffer(RenderType.entityTranslucentCull(WHITE));
        PoseStack.Pose frame = pose.last();
        double radius = 0.36;
        double halfWidth = 0.022 * flipScale;
        double arcSpan = Math.PI * 0.55;
        int segments = 8;

        for (int arm = 0; arm < 2; arm++) {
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

        if (!active) return;
        var effect = reverse.get();
        if (!effect.defense()) {
            TurnArrows.draw(layout, effect, discardSize, decorate, pose, out, light, overlay);
        }
    }

    public static void drawSkipEffect(TabletopLayout layout, TabletopScene.SkipEffect skip, boolean decorate,
                                      PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        // 防御跳过由牌摞的跳板承担，不盖禁止章。
        if (skip.bypass()) return;
        var out = buffers.getBuffer(RenderType.entityTranslucentCull(WHITE));
        SkipStamp.draw(layout, skip, decorate, pose, out, light, overlay);
    }

    static void sign(Vec3 point, float width, float height, int color, PoseStack pose, VertexConsumer out,
                     int light, int overlay) {
        pose.pushPose();
        try {
            pose.translate(point.x, point.y, point.z);
            pose.mulPose(Minecraft.getInstance().getEntityRenderDispatcher().cameraOrientation());
            pose.scale(width, height, 1);
            drawForbiddenRing(pose.last(), out, light, overlay, color);
        } finally {
            pose.popPose();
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
