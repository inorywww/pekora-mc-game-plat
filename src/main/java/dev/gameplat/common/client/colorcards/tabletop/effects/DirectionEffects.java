package dev.gameplat.common.client.colorcards.tabletop.effects;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.gameplat.common.client.colorcards.tabletop.layout.TabletopLayout;
import dev.gameplat.common.client.colorcards.tabletop.scene.TabletopScene;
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

    public static void drawSkipMark(TabletopLayout layout, int chair, float alpha, PoseStack pose,
                                    MultiBufferSource buffers, int overlay) {
        SkipStamp.imprint(layout, chair, alpha, pose, buffers.getBuffer(RenderType.entityTranslucentCull(WHITE)), overlay);
    }

    public static void drawSkipEffect(TabletopLayout layout, TabletopScene.SkipEffect skip, boolean decorate,
                                      PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        // 防御跳过由牌摞的跳板承担，不盖禁止章。
        if (skip.bypass()) return;
        var out = buffers.getBuffer(RenderType.entityTranslucentCull(WHITE));
        SkipStamp.draw(layout, skip, decorate, pose, out, light, overlay);
    }
}
