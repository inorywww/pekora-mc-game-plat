package dev.gameplat.common.client.colorcards.tabletop.effects;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.gameplat.common.client.colorcards.card.CardFaceRenderer;
import dev.gameplat.common.client.colorcards.tabletop.layout.TabletopLayout;
import dev.gameplat.common.client.colorcards.tabletop.scene.TabletopScene;
import dev.gameplat.common.client.colorcards.tabletop.style.LightningStyle;
import dev.gameplat.engine.games.colorcards.card.CardColor;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.world.phys.Vec3;

import static dev.gameplat.common.client.colorcards.tabletop.effects.EffectGeometry.*;

/** 闪电持有、传递、判定和落雷。 */
public final class LightningEffects {
    private LightningEffects() {}

    /** 计算雷球当前世界位置：持有时悬于席位侧上方，传递时沿最新顺/逆时针偏弧平滑飞行。 */
    public static Vec3 lightningPoint(TabletopLayout layout, TabletopScene.LightningState state) {
        Vec3 from = layout.hand(state.chair()).offset(0.18, 0.14, 0.52);
        if (state.phase() != TabletopScene.LightningPhase.PASSING || state.targetChair() < 0) {
            return from;
        }
        Vec3 to = layout.hand(state.targetChair()).offset(0.18, 0.14, 0.52);
        return lightningArcPoint(from, to, state.clockwise(), smoothstep(clamp01(state.progress())));
    }

    /**
     * 绘制紫色雷球、随威力 2～8 递增的跃动电弧、威力 8 封顶能量环及传递电弧尾迹。
     * 暂停时冻结脉动与旋转，所有顶点严格保持在 1.75 格渲染上界内，不改光照，不生成真实落雷。
     */
    public static void drawLightning(TabletopLayout layout, TabletopScene.LightningState state,
                                     boolean paused, long nowMillis, PoseStack pose,
                                     MultiBufferSource buffers, int light, int overlay) {
        if (state.chair() < 0) return;
        var style = state.style();
        boolean passing = state.phase() == TabletopScene.LightningPhase.PASSING && state.targetChair() >= 0;
        if (passing) {
            Vec3 from = layout.hand(state.chair()).offset(0.18, 0.14, 0.52);
            Vec3 to = layout.hand(state.targetChair()).offset(0.18, 0.14, 0.52);
            drawLightningTrail(from, to, state.clockwise(), style.arcRgb(), state.progress(),
                    pose, buffers, light, overlay);
        }

        Vec3 center = lightningPoint(layout, state);
        float scale = style.pulseScale(nowMillis, paused) * (passing ? 1.08f : 1.0f);
        double spin = paused ? 0.0 : ((nowMillis % 2200L) / 2200.0) * Math.PI * 2.0;

        pose.pushPose();
        try {
            pose.translate(center.x, center.y, center.z);
            pose.mulPose(Minecraft.getInstance().getEntityRenderDispatcher().cameraOrientation());
            pose.scale(scale, scale, scale);
            VertexConsumer out = buffers.getBuffer(RenderType.entityTranslucent(WHITE));
            PoseStack.Pose frame = pose.last();

            float r = style.radius();
            // 外层紫色柔晕、主体紫核与中心高亮点。
            drawDisc(frame, out, light, overlay, r * 1.45f, 12, (88 << 24) | style.coreRgb());
            drawDisc(frame, out, light, overlay, r, 12, (225 << 24) | style.coreRgb());
            drawDisc(frame, out, light, overlay, r * 0.45f, 8, (240 << 24) | 0xF7ECFF);

            // 随威力 2～8 递增的锯齿电弧条，暂停时冻结相位。
            int arcColor = (225 << 24) | style.arcRgb();
            int arcs = style.arcCount();
            double jitterPhase = paused ? 0.0 : ((nowMillis % 600L) / 600.0) * Math.PI * 2.0;
            for (int i = 0; i < arcs; i++) {
                double baseAngle = spin * 0.7 + (Math.PI * 2.0 * i) / arcs;
                double bend = Math.sin(jitterPhase + i * 2.1) * 0.32;
                float rMid = r * 1.38f;
                float rTip = r * (1.85f + 0.08f * (style.power() - LightningStyle.MIN_POWER));
                float x0 = (float) (Math.cos(baseAngle) * r * 0.72f);
                float y0 = (float) (Math.sin(baseAngle) * r * 0.72f);
                float xm = (float) (Math.cos(baseAngle + bend) * rMid);
                float ym = (float) (Math.sin(baseAngle + bend) * rMid);
                float x1 = (float) (Math.cos(baseAngle - bend * 0.6) * rTip);
                float y1 = (float) (Math.sin(baseAngle - bend * 0.6) * rTip);
                drawBillboardSegment(frame, out, light, overlay, x0, y0, xm, ym, 0.011f, arcColor);
                drawBillboardSegment(frame, out, light, overlay, xm, ym, x1, y1, 0.008f, arcColor);
            }

            // 威力 8 封顶加双层旋转紫白能量环。
            if (style.capped()) {
                drawSegmentedRing(frame, out, light, overlay, r * 1.55f, r * 1.80f, spin, 3,
                        (220 << 24) | 0xC46BFF);
                drawSegmentedRing(frame, out, light, overlay, r * 1.92f, r * 2.12f, -spin * 1.35, 4,
                        (185 << 24) | 0xF5E0FF);
            }
        } finally {
            pose.popPose();
        }
    }

    private static Vec3 lightningArcPoint(Vec3 from, Vec3 to, boolean clockwise, float t) {
        double dx = to.x - from.x;
        double dz = to.z - from.z;
        double len = Math.hypot(dx, dz);
        double sideX = len > 1e-5 ? -dz / len : 0.0;
        double sideZ = len > 1e-5 ? dx / len : 1.0;
        double curveSign = clockwise ? 1.0 : -1.0;
        double bend = 4.0 * 0.16 * curveSign * t * (1.0 - t);
        double lift = 4.0 * 0.14 * t * (1.0 - t);
        return new Vec3(
                from.x + dx * t + sideX * bend,
                from.y + (to.y - from.y) * t + lift,
                from.z + dz * t + sideZ * bend);
    }

    private static void drawLightningTrail(Vec3 from, Vec3 to, boolean clockwise, int rgb, float progress,
                                           PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        float clamped = clamp01(progress);
        float head = smoothstep(clamped);
        float tail = Math.max(0f, head - 0.36f);
        if (head - tail <= 0.02f) return;
        float fade = Math.min(1f, Math.min(clamped / 0.12f, (1f - clamped) / 0.18f));
        int baseAlpha = Math.round(fade * 185);
        if (baseAlpha <= 4) return;

        var delta = to.subtract(from);
        double len = Math.hypot(delta.x, delta.z);
        double sideX = len > 1e-5 ? -delta.z / len : 1.0;
        double sideZ = len > 1e-5 ? delta.x / len : 0.0;
        int pureRgb = rgb & 0x00FFFFFF;

        VertexConsumer out = buffers.getBuffer(RenderType.entityTranslucent(WHITE));
        PoseStack.Pose frame = pose.last();
        int segments = 8;
        for (int i = 0; i < segments; i++) {
            float u0 = i / (float) segments;
            float u1 = (i + 1) / (float) segments;
            Vec3 p0 = lightningArcPoint(from, to, clockwise, tail + (head - tail) * u0);
            Vec3 p1 = lightningArcPoint(from, to, clockwise, tail + (head - tail) * u1);
            double w0 = 0.032 * u0;
            double w1 = 0.032 * u1;
            int c0 = (Math.max(8, Math.round(baseAlpha * u0)) << 24) | pureRgb;
            int c1 = (Math.max(8, Math.round(baseAlpha * u1)) << 24) | pureRgb;
            flatQuad(frame, out, light, overlay,
                    p0.x - sideX * w0, p0.y, p0.z - sideZ * w0,
                    p0.x + sideX * w0, p0.y, p0.z + sideZ * w0,
                    p1.x + sideX * w1, p1.y, p1.z + sideZ * w1,
                    p1.x - sideX * w1, p1.y, p1.z - sideZ * w1,
                    c0, c1);
        }
    }

    /** 约 0.5 秒双色闪电判定环：外环恒显判定色，内环前半段轮转四色、后半段锁定服务端随机结果。 */
    public static void drawLightningCheck(TabletopLayout layout, TabletopScene.LightningCheck check,
                                          PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        if (check.chair() < 0) return;
        float progress = clamp01(check.progress());
        float fade = Math.min(1f, Math.min(progress / 0.12f, (1f - progress) / 0.18f));
        int baseAlpha = Math.round(fade * 225);
        if (baseAlpha <= 4) return;

        CardColor[] palette = {CardColor.RED, CardColor.YELLOW, CardColor.BLUE, CardColor.GREEN};
        CardColor innerCardColor = progress < 0.45f
                ? palette[(int) (progress * 18f) % palette.length]
                : check.rolledColor();
        int outerRgb = CardFaceRenderer.fillColor(check.targetColor()) & 0x00FFFFFF;
        int innerRgb = CardFaceRenderer.fillColor(innerCardColor) & 0x00FFFFFF;

        Vec3 center = layout.hand(check.chair()).offset(0.18, 0.14, 0.52);
        float pulse = check.hit() && progress >= 0.45f
                ? 1.0f + 0.14f * (float) Math.sin(((progress - 0.45f) / 0.55f) * Math.PI)
                : 1.0f;

        pose.pushPose();
        try {
            pose.translate(center.x, center.y, center.z);
            pose.mulPose(Minecraft.getInstance().getEntityRenderDispatcher().cameraOrientation());
            pose.scale(pulse, pulse, pulse);
            VertexConsumer out = buffers.getBuffer(RenderType.entityTranslucent(WHITE));
            PoseStack.Pose frame = pose.last();
            // 外环显示判定色，内环显示服务端抽色结果。
            drawSolidRing(frame, out, light, overlay, 0.155f, 0.186f, 20, (baseAlpha << 24) | outerRgb);
            drawSolidRing(frame, out, light, overlay, 0.106f, 0.136f, 20, (baseAlpha << 24) | innerRgb);
            if (check.hit() && progress >= 0.45f) {
                float flash = (float) Math.sin(((progress - 0.45f) / 0.55f) * Math.PI);
                int flashAlpha = Math.round(flash * 210);
                if (flashAlpha > 4) {
                    drawSolidRing(frame, out, light, overlay, 0.136f, 0.155f, 20, (flashAlpha << 24) | 0xFFFFFF);
                }
            }
        } finally {
            pose.popPose();
        }
    }

    /** 闪电命中电弧终点：击盾落在蓝白盾面顶端，接受雷击落在手牌前方桌面。 */
    static Vec3 strikeTarget(TabletopLayout layout, TabletopScene.LightningStrike strike) {
        var anchor = layout.hand(strike.chair());
        return strike.outcome() == TabletopScene.StrikeOutcome.SHIELD_BLOCKED
                ? anchor.offset(0, 0.24, 0.40)
                : anchor.offset(0, 0.16, 0.04);
    }

    /**
     * 绘制闪电命中电弧（区分击盾与手牌前方落雷），纯 3D 半透明几何，不改变光照、不生成真实落雷。
     */
    public static void drawLightningStrike(TabletopLayout layout, TabletopScene.LightningStrike strike,
                                           PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        if (strike.chair() < 0) return;
        float progress = clamp01(strike.progress());
        float fade = progress < 0.12f ? progress / 0.12f
                : progress > 0.55f ? (1f - progress) / 0.45f : 1f;
        int alpha = Math.round(clamp01(fade) * 235);
        if (alpha <= 4) return;

        var anchor = layout.hand(strike.chair());
        Vec3 from = anchor.offset(0.18, 0.14, 0.52);
        Vec3 to = strikeTarget(layout, strike);
        boolean blocked = strike.outcome() == TabletopScene.StrikeOutcome.SHIELD_BLOCKED;
        int boltRgb = blocked ? 0xB8E8FF : 0xD28CFF;
        int coreRgb = 0xFFFFFF;

        // 从雷球劈向目标的锯齿电弧（主弧 + 亮白核心），全部位于桌面 1.75 格渲染上界内。
        VertexConsumer out = buffers.getBuffer(RenderType.entityTranslucent(WHITE));
        PoseStack.Pose frame = pose.last();
        double phase = progress * Math.PI * 6.0;
        drawJaggedArc3d(frame, out, light, overlay, from, to, anchor, phase, 0.026,
                (alpha << 24) | boltRgb);
        drawJaggedArc3d(frame, out, light, overlay, from, to, anchor, phase, 0.012,
                (Math.min(255, alpha + 15) << 24) | coreRgb);

        // 命中瞬间交界处反馈：击盾迸发蓝白火花，落雷在手牌前方桌面泛起紫白电光波纹。
        float impact = smoothstep(clamp01((progress - 0.08f) / 0.72f));
        if (impact > 0.01f) {
            int rippleAlpha = Math.round(clamp01(fade) * 195);
            if (rippleAlpha > 4) {
                double innerR = (blocked ? 0.05 : 0.07) + (blocked ? 0.11 : 0.16) * impact;
                double outerR = innerR + 0.032 * (1.0 - 0.35 * impact);
                int rippleColor = (rippleAlpha << 24) | (blocked ? 0xD8F6FF : 0xD699FF);
                int segments = 16;
                for (int i = 0; i < segments; i++) {
                    double a0 = (Math.PI * 2.0 * i) / segments;
                    double a1 = (Math.PI * 2.0 * (i + 1)) / segments;
                    flatQuad(frame, out, light, overlay,
                            to.x + Math.cos(a0) * innerR, to.y, to.z + Math.sin(a0) * innerR,
                            to.x + Math.cos(a0) * outerR, to.y, to.z + Math.sin(a0) * outerR,
                            to.x + Math.cos(a1) * outerR, to.y, to.z + Math.sin(a1) * outerR,
                            to.x + Math.cos(a1) * innerR, to.y, to.z + Math.sin(a1) * innerR,
                            rippleColor, rippleColor);
                }
            }
        }
    }

    private static void drawJaggedArc3d(PoseStack.Pose frame, VertexConsumer out, int light, int overlay,
                                        Vec3 from, Vec3 to, TabletopLayout.Anchor anchor,
                                        double phase, double halfWidth, int color) {
        int steps = 5;
        Vec3 side = anchor.offset(1, 0, 0).subtract(anchor.base());
        Vec3 prev = from;
        for (int i = 1; i <= steps; i++) {
            double t = i / (double) steps;
            Vec3 p = new Vec3(
                    from.x + (to.x - from.x) * t,
                    from.y + (to.y - from.y) * t,
                    from.z + (to.z - from.z) * t);
            if (i < steps) {
                double jitter = Math.sin(phase + i * 2.4) * 0.055;
                p = p.add(side.scale(jitter));
            }
            Vec3 offset = side.scale(halfWidth);
            quad3d(frame, out, light, overlay,
                    prev.subtract(offset), prev.add(offset),
                    p.add(offset), p.subtract(offset),
                    color, color);
            prev = p;
        }
    }
}
