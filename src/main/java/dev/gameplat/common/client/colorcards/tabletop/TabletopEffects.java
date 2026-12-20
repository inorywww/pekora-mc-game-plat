package dev.gameplat.common.client.colorcards.tabletop;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.gameplat.common.client.colorcards.CardFaceRenderer;
import dev.gameplat.engine.games.colorcards.CardEffect;
import dev.gameplat.engine.games.colorcards.card.CardColor;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;

import java.util.Optional;

/**
 * 世界桌面特殊效果的简单 3D 几何绘制器（光带、方向环、反转翻转、禁止符号）。
 * 统一复用原版白底材质与半透明渲染层，所有顶点保持在桌心方块 1.75 格渲染上界内，不改变世界光照。
 */
final class TabletopEffects {
    private static final ResourceLocation WHITE = ResourceLocation.tryParse("minecraft:textures/block/white_concrete.png");

    private TabletopEffects() {}

    /** 沿席位到中央弃牌堆的收拢弧线绘制双面同色半透明光带。 */
    static void drawClearRibbon(TabletopLayout layout, TabletopScene.ClearRibbon ribbon, PoseStack pose,
                                MultiBufferSource buffers, int light, int overlay) {
        var from = layout.hand(ribbon.chair()).offset(0, 0.06, 0.20);
        var to = layout.discard().anchor().offset(0, 0, 0.14);
        drawSweepingArc(from, to, 0.24, 0.07, clearTintRgb(ribbon.color()), ribbon.progress(),
                pose, buffers, light, overlay);
    }

    /**
     * 绘制中央常驻/翻转方向箭头环；反转期间在 0.5 秒内翻转箭头并亮起指向目标席的方向弧线，
     * 防御反转以暖橙色表现沿原路反弹，暂停时停止转动。
     */
    static void drawDirectionRing(TabletopLayout layout, boolean steadyClockwise, boolean paused,
                                  Optional<TabletopScene.ReverseEffect> reverse, long nowMillis,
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

        int rgb = !active ? 0xE6C784 : (reverse.get().defense() ? 0xFFA252 : 0x7CE6FF);
        int alpha = active ? Math.round(140 + 100 * (float) Math.sin(Math.PI * flip)) : 95;
        int color = (Math.min(255, alpha) << 24) | rgb;

        VertexConsumer out = buffers.getBuffer(RenderType.entityTranslucent(WHITE));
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

        // 反转生效期间绘制指向下一席（或防御反弹返回来源席）的弧形指向光带。
        if (active) {
            var effect = reverse.get();
            if (effect.sourceChair() >= 0 && effect.targetChair() >= 0) {
                var from = layout.hand(effect.sourceChair()).offset(0, 0.10, 0.24);
                var to = layout.hand(effect.targetChair()).offset(0, 0.10, 0.24);
                drawSweepingArc(from, to, effect.defense() ? 0.30 : 0.22, 0.045,
                        effect.defense() ? 0xFF9C4A : 0x7CE6FF,
                        flip < 0.99f ? flip : 0.55f, pose, buffers, light, overlay);
            }
        }
    }

    /** 绘制 0.6 秒跳过禁止符号（⊘）；防御跳过时额外绘制绕过本席顺向传递的弧形光带。 */
    static void drawSkipEffect(TabletopLayout layout, TabletopScene.SkipEffect skip, PoseStack pose,
                               MultiBufferSource buffers, int light, int overlay) {
        float progress = clamp01(skip.progress());
        float fade = Math.min(1f, Math.min(progress / 0.15f, (1f - progress) / 0.25f));
        int alpha = Math.round(fade * 225);
        if (alpha <= 4) return;

        int anchorChair = skip.bypass() ? skip.sourceChair() : skip.targetChair();
        if (anchorChair >= 0) {
            var point = layout.hand(anchorChair).offset(0, 0.14, 0.44);
            float scale = 0.85f + 0.20f * (float) Math.sin(Math.min(1f, progress / 0.30f) * Math.PI * 0.5);
            int rgb = skip.bypass() ? 0xFFA454 : 0xFF5C5C;
            int color = (alpha << 24) | rgb;
            pose.pushPose();
            try {
                pose.translate(point.x, point.y, point.z);
                pose.mulPose(Minecraft.getInstance().getEntityRenderDispatcher().cameraOrientation());
                pose.scale(scale, scale, scale);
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

    /** +10 及以上普通惩罚围绕数字绘制旋转能量环（+12 封顶增加外圈），暂停时冻结。 */
    static void drawPenaltyEnergyRing(Vec3 center, PenaltyStyle style, float scale, float alphaFactor,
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

    static Vec3 penaltyPoint(Vec3 from, Vec3 to, double arcHeight, float t) {
        return arcPoint(from, to, arcHeight, clamp01(t));
    }

    /** 万能牌待选色期间围绕中央弃牌堆缓转的四色环（红/黄/蓝/绿），暂停时冻结，选色或终局即熄灭。 */
    static void drawWildColorRing(TabletopLayout layout, boolean paused, long nowMillis,
                                  PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        var center = layout.discard().anchor().offset(0, 0, 0.025);
        double spin = paused ? 0.0 : ((nowMillis % 6000L) / 6000.0) * Math.PI * 2.0;
        CardColor[] palette = {CardColor.RED, CardColor.YELLOW, CardColor.BLUE, CardColor.GREEN};
        VertexConsumer out = buffers.getBuffer(RenderType.entityTranslucent(WHITE));
        PoseStack.Pose frame = pose.last();
        double innerR = 0.255;
        double outerR = 0.295;
        double span = Math.PI * 0.42;
        int segments = 6;
        for (int q = 0; q < palette.length; q++) {
            double start = spin + q * (Math.PI / 2.0);
            int color = (185 << 24) | (CardFaceRenderer.fillColor(palette[q]) & 0x00FFFFFF);
            for (int i = 0; i < segments; i++) {
                double a0 = start + span * i / segments;
                double a1 = start + span * (i + 1) / segments;
                flatQuad(frame, out, light, overlay,
                        center.x + Math.cos(a0) * innerR, center.y, center.z + Math.sin(a0) * innerR,
                        center.x + Math.cos(a0) * outerR, center.y, center.z + Math.sin(a0) * outerR,
                        center.x + Math.cos(a1) * outerR, center.y, center.z + Math.sin(a1) * outerR,
                        center.x + Math.cos(a1) * innerR, center.y, center.z + Math.sin(a1) * innerR,
                        color, color);
            }
        }
    }

    /** 万能选色确认后在顶牌内框范围内用 0.4 秒从中心向外平滑扩散选定颜色，结束后不残留光环。 */
    static void drawColorSpread(TabletopLayout layout, int discardSize, TabletopScene.ColorSpread spread,
                                PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        if (discardSize < 1) return;
        float t = smoothstep(clamp01(spread.progress()));
        if (t <= 0.01f) return;
        float maxW = (float) TabletopLayout.CARD_WIDTH / 2f - 0.012f;
        float maxH = (float) TabletopLayout.CARD_HEIGHT / 2f - 0.012f;
        float hw = maxW * t;
        float hh = maxH * t;
        int fillAlpha = Math.round((0.65f + 0.35f * t) * 235);
        int fillColor = (fillAlpha << 24) | (CardFaceRenderer.fillColor(spread.color()) & 0x00FFFFFF);

        pose.pushPose();
        try {
            layout.discard().apply(pose);
            pose.translate(0, 0, PileProfile.of(discardSize).height() + 0.002f);
            VertexConsumer out = buffers.getBuffer(RenderType.entityTranslucent(WHITE));
            PoseStack.Pose frame = pose.last();
            billboardQuad(frame, out, light, overlay, -hw, -hh, hw, -hh, hw, hh, -hw, hh, fillColor);
            // 牌内扩散前缘柔和亮边，临近结束自动淡出不残留。
            float rimFade = (float) Math.sin(Math.PI * clamp01(spread.progress()));
            int rimAlpha = Math.round(rimFade * 170);
            if (rimAlpha > 4) {
                int rimColor = (rimAlpha << 24) | 0xFFFFFF;
                float bw = Math.min(0.014f, hw * 0.25f);
                float bh = Math.min(0.014f, hh * 0.25f);
                billboardQuad(frame, out, light, overlay, -hw, hh - bh, hw, hh - bh, hw, hh, -hw, hh, rimColor);
                billboardQuad(frame, out, light, overlay, -hw, -hh, hw, -hh, hw, -hh + bh, -hw, -hh + bh, rimColor);
                billboardQuad(frame, out, light, overlay, -hw, -hh + bh, -hw + bw, -hh + bh, -hw + bw, hh - bh, -hw, hh - bh, rimColor);
                billboardQuad(frame, out, light, overlay, hw - bw, -hh + bh, hw, -hh + bh, hw, hh - bh, hw - bw, hh - bh, rimColor);
            }
        } finally {
            pose.popPose();
        }
    }

    /** 计算雷球当前世界位置：持有时悬于席位侧上方，传递时沿最新顺/逆时针偏弧平滑飞行。 */
    static Vec3 lightningPoint(TabletopLayout layout, TabletopScene.LightningState state) {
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
    static void drawLightning(TabletopLayout layout, TabletopScene.LightningState state,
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

    private static void drawDisc(PoseStack.Pose frame, VertexConsumer out, int light, int overlay,
                                 float radius, int segments, int color) {
        for (int i = 0; i < segments; i++) {
            double a0 = (Math.PI * 2.0 * i) / segments;
            double a1 = (Math.PI * 2.0 * (i + 1)) / segments;
            billboardQuad(frame, out, light, overlay,
                    0, 0,
                    (float) (Math.cos(a0) * radius), (float) (Math.sin(a0) * radius),
                    (float) (Math.cos(a1) * radius), (float) (Math.sin(a1) * radius),
                    0, 0, color);
        }
    }

    private static void drawBillboardSegment(PoseStack.Pose frame, VertexConsumer out, int light, int overlay,
                                             float x0, float y0, float x1, float y1, float halfThick, int color) {
        float dx = x1 - x0;
        float dy = y1 - y0;
        float len = (float) Math.hypot(dx, dy);
        if (len < 1e-5f) return;
        float nx = -dy / len * halfThick;
        float ny = dx / len * halfThick;
        billboardQuad(frame, out, light, overlay,
                x0 - nx, y0 - ny,
                x0 + nx, y0 + ny,
                x1 + nx, y1 + ny,
                x1 - nx, y1 - ny,
                color);
    }

    /** 为最后一张手牌背叠加柔和脉动的金色外框光晕（在单牌局部坐标系下绘制，暂停时冻结）。 */
    static void drawLastCardGlow(boolean paused, long nowMillis, PoseStack pose,
                                 MultiBufferSource buffers, int light, int overlay) {
        double phase = paused ? 0.25 : ((nowMillis % 1200L) / 1200.0);
        float pulse = 0.70f + 0.30f * (float) (0.5 + 0.5 * Math.sin(phase * Math.PI * 2.0));
        int alpha = Math.round(pulse * 190);
        if (alpha <= 4) return;
        int color = (alpha << 24) | 0xFFD966;

        float hw = (float) TabletopLayout.CARD_WIDTH / 2f;
        float hh = (float) TabletopLayout.CARD_HEIGHT / 2f;
        float pad = 0.024f;
        float zFront = PileProfile.of(1).height() + 0.002f;
        float zBack = -0.002f;
        VertexConsumer out = buffers.getBuffer(RenderType.entityTranslucent(WHITE));
        for (float z : new float[]{zFront, zBack}) {
            pose.pushPose();
            try {
                pose.translate(0, 0, z);
                PoseStack.Pose frame = pose.last();
                // 围绕最后一张牌背四边泛出金色光边。
                billboardQuad(frame, out, light, overlay, -hw - pad, hh, hw + pad, hh, hw + pad, hh + pad, -hw - pad, hh + pad, color);
                billboardQuad(frame, out, light, overlay, -hw - pad, -hh - pad, hw + pad, -hh - pad, hw + pad, -hh, -hw - pad, -hh, color);
                billboardQuad(frame, out, light, overlay, -hw - pad, -hh, -hw, -hh, -hw, hh, -hw - pad, hh, color);
                billboardQuad(frame, out, light, overlay, hw, -hh, hw + pad, -hh, hw + pad, hh, hw, hh, color);
            } finally {
                pose.popPose();
            }
        }
    }

    /** 报单席位常驻金色菱形标识，持续显示直至补牌或终局，暂停时冻结脉动。 */
    static void drawLastCardMarker(TabletopLayout layout, int chair, boolean paused, long nowMillis,
                                   PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        if (chair < 0) return;
        double phase = paused ? 0.25 : ((nowMillis % 1200L) / 1200.0);
        float pulse = 0.85f + 0.15f * (float) (0.5 + 0.5 * Math.sin(phase * Math.PI * 2.0));
        int color = (Math.round(pulse * 225) << 24) | 0xFFE07A;
        Vec3 point = layout.hand(chair).offset(-0.18, 0.12, 0.48);
        pose.pushPose();
        try {
            pose.translate(point.x, point.y, point.z);
            pose.mulPose(Minecraft.getInstance().getEntityRenderDispatcher().cameraOrientation());
            pose.scale(pulse, pulse, pulse);
            float r = 0.048f;
            billboardQuad(pose.last(), buffers.getBuffer(RenderType.entityTranslucent(WHITE)),
                    light, overlay, 0, -r, r, 0, 0, r, -r, 0, color);
        } finally {
            pose.popPose();
        }
    }

    /**
     * 约 1 秒终局表现：有赢家时绘制获胜席位双层胜利金环、中央金色符号与升散光点；
     * 平局无赢家时仅绘制中央柔和银金收束环，不亮任何席位金环。顶点低于 1.75 格上界。
     */
    static void drawRoundEnd(TabletopLayout layout, TabletopScene.RoundEndEffect end,
                             PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        float progress = clamp01(end.progress());
        float fade = Math.min(1f, Math.min(progress / 0.12f, (1f - progress) / 0.22f));
        int alpha = Math.round(fade * 225);
        if (alpha <= 4) return;
        float eased = smoothstep(progress);

        VertexConsumer out = buffers.getBuffer(RenderType.entityTranslucent(WHITE));
        PoseStack.Pose frame = pose.last();
        var center = layout.discard().anchor().offset(0, 0, 0.04);

        if (end.winnerChair().isEmpty()) {
            // 平局无赢家：仅在桌面中央展示柔和银金收束环。
            int drawColor = (Math.round(alpha * 0.78f) << 24) | 0xD8D4C2;
            drawHorizontalRing(frame, out, light, overlay, center, 0.22 + 0.10 * (1.0 - eased), 0.26 + 0.10 * (1.0 - eased), 24, drawColor);
            drawHorizontalRing(frame, out, light, overlay, center.add(0, 0.06, 0), 0.14 + 0.08 * eased, 0.17 + 0.08 * eased, 20, drawColor);
            return;
        }

        // 1) 获胜席位双层胜利金环。
        int winChair = end.winnerChair().getAsInt();
        if (winChair >= 0) {
            Vec3 seatCenter = layout.hand(winChair).offset(0, 0.08, 0.04);
            int gold = (alpha << 24) | 0xFFD85E;
            int brightGold = (Math.min(255, alpha + 20) << 24) | 0xFFF3B0;
            drawHorizontalRing(frame, out, light, overlay, seatCenter, 0.24 + 0.12 * eased, 0.29 + 0.12 * eased, 24, gold);
            drawHorizontalRing(frame, out, light, overlay, seatCenter.add(0, 0.10 * eased, 0),
                    0.18 + 0.10 * eased, 0.22 + 0.10 * eased, 24, brightGold);
        }

        // 2) 桌心金色符号（旋转双菱形八芒星）。
        Vec3 emblemPos = center.add(0, 0.30 + 0.16 * eased, 0);
        pose.pushPose();
        try {
            pose.translate(emblemPos.x, emblemPos.y, emblemPos.z);
            pose.mulPose(Minecraft.getInstance().getEntityRenderDispatcher().cameraOrientation());
            float s = 0.75f + 0.35f * (float) Math.sin(Math.min(1f, progress / 0.45f) * Math.PI * 0.5);
            pose.scale(s, s, s);
            PoseStack.Pose emblemFrame = pose.last();
            VertexConsumer emblemOut = buffers.getBuffer(RenderType.entityTranslucent(WHITE));
            int emblemColor = (alpha << 24) | 0xFFE070;
            float r = 0.13f;
            float d = r * 0.7071f;
            billboardQuad(emblemFrame, emblemOut, light, overlay, 0, -r, r, 0, 0, r, -r, 0, emblemColor);
            billboardQuad(emblemFrame, emblemOut, light, overlay, -d, -d, d, -d, d, d, -d, d, (Math.round(alpha * 0.85f) << 24) | 0xFFF2A6);
        } finally {
            pose.popPose();
        }

        // 3) 8 颗金色光点螺旋缓升（最高约 1.60 格 < 1.75 格上界）。
        int motes = 8;
        for (int i = 0; i < motes; i++) {
            double angle = (Math.PI * 2.0 * i) / motes + progress * Math.PI * 1.4;
            double dist = 0.20 + 0.22 * eased + 0.04 * (i % 2);
            double height = 0.08 + (0.48 + 0.06 * (i % 3)) * eased;
            Vec3 p = center.add(Math.cos(angle) * dist, height, Math.sin(angle) * dist);
            pose.pushPose();
            try {
                pose.translate(p.x, p.y, p.z);
                pose.mulPose(Minecraft.getInstance().getEntityRenderDispatcher().cameraOrientation());
                float mr = 0.022f * (1.1f - 0.4f * eased);
                int mColor = (Math.round(alpha * (0.65f + 0.35f * (i % 2))) << 24) | 0xFFF099;
                billboardQuad(pose.last(), buffers.getBuffer(RenderType.entityTranslucent(WHITE)),
                        light, overlay, -mr, -mr, mr, -mr, mr, mr, -mr, mr, mColor);
            } finally {
                pose.popPose();
            }
        }
    }

    private static void drawHorizontalRing(PoseStack.Pose frame, VertexConsumer out, int light, int overlay,
                                           Vec3 center, double innerR, double outerR, int segments, int color) {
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

    /** 约 0.5 秒双色闪电判定环：外环恒显判定色，内环前半段轮转四色、后半段锁定服务端随机结果。 */
    static void drawLightningCheck(TabletopLayout layout, TabletopScene.LightningCheck check,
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
    static void drawLightningStrike(TabletopLayout layout, TabletopScene.LightningStrike strike,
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

    private static void drawSolidRing(PoseStack.Pose frame, VertexConsumer out, int light, int overlay,
                                      float innerR, float outerR, int segments, int color) {
        for (int i = 0; i < segments; i++) {
            double a0 = (Math.PI * 2.0 * i) / segments;
            double a1 = (Math.PI * 2.0 * (i + 1)) / segments;
            billboardQuad(frame, out, light, overlay,
                    (float) (Math.cos(a0) * innerR), (float) (Math.sin(a0) * innerR),
                    (float) (Math.cos(a0) * outerR), (float) (Math.sin(a0) * outerR),
                    (float) (Math.cos(a1) * outerR), (float) (Math.sin(a1) * outerR),
                    (float) (Math.cos(a1) * innerR), (float) (Math.sin(a1) * innerR),
                    color);
        }
    }

    /** 护盾 0.6 秒效果：主动护盾在弃牌堆外缘扩散清色银白波纹；防御护盾在席位前方撑起蓝白弧面并消散。 */
    static void drawShieldEffect(TabletopLayout layout, TabletopScene.ShieldEffect shield, PoseStack pose,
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

    private static void quad3d(PoseStack.Pose frame, VertexConsumer out, int light, int overlay,
                               Vec3 p0, Vec3 p1, Vec3 p2, Vec3 p3, int c0, int c1) {
        out.vertex(frame.pose(), (float) p0.x, (float) p0.y, (float) p0.z).color(c0)
                .uv(0, 0).overlayCoords(overlay).uv2(light).normal(frame.normal(), 0, 1, 0).endVertex();
        out.vertex(frame.pose(), (float) p1.x, (float) p1.y, (float) p1.z).color(c1)
                .uv(1, 0).overlayCoords(overlay).uv2(light).normal(frame.normal(), 0, 1, 0).endVertex();
        out.vertex(frame.pose(), (float) p2.x, (float) p2.y, (float) p2.z).color(c1)
                .uv(1, 1).overlayCoords(overlay).uv2(light).normal(frame.normal(), 0, 1, 0).endVertex();
        out.vertex(frame.pose(), (float) p3.x, (float) p3.y, (float) p3.z).color(c0)
                .uv(0, 1).overlayCoords(overlay).uv2(light).normal(frame.normal(), 0, 1, 0).endVertex();

        out.vertex(frame.pose(), (float) p3.x, (float) p3.y, (float) p3.z).color(c0)
                .uv(0, 1).overlayCoords(overlay).uv2(light).normal(frame.normal(), 0, -1, 0).endVertex();
        out.vertex(frame.pose(), (float) p2.x, (float) p2.y, (float) p2.z).color(c1)
                .uv(1, 1).overlayCoords(overlay).uv2(light).normal(frame.normal(), 0, -1, 0).endVertex();
        out.vertex(frame.pose(), (float) p1.x, (float) p1.y, (float) p1.z).color(c1)
                .uv(1, 0).overlayCoords(overlay).uv2(light).normal(frame.normal(), 0, -1, 0).endVertex();
        out.vertex(frame.pose(), (float) p0.x, (float) p0.y, (float) p0.z).color(c0)
                .uv(0, 0).overlayCoords(overlay).uv2(light).normal(frame.normal(), 0, -1, 0).endVertex();
    }

    private static void drawSegmentedRing(PoseStack.Pose frame, VertexConsumer out, int light, int overlay,
                                          float innerR, float outerR, double angleOffset, int arcs, int color) {
        double arcSpan = (Math.PI * 2.0 / arcs) * 0.65;
        int sub = 5;
        for (int a = 0; a < arcs; a++) {
            double start = angleOffset + (Math.PI * 2.0 * a) / arcs;
            for (int i = 0; i < sub; i++) {
                double a0 = start + arcSpan * i / sub;
                double a1 = start + arcSpan * (i + 1) / sub;
                billboardQuad(frame, out, light, overlay,
                        (float) (Math.cos(a0) * innerR), (float) (Math.sin(a0) * innerR),
                        (float) (Math.cos(a0) * outerR), (float) (Math.sin(a0) * outerR),
                        (float) (Math.cos(a1) * outerR), (float) (Math.sin(a1) * outerR),
                        (float) (Math.cos(a1) * innerR), (float) (Math.sin(a1) * innerR),
                        color);
            }
        }
    }

    static int clearTintRgb(CardColor color) {
        return switch (color) {
            case RED -> 0xFFFF8C8C;
            case YELLOW -> 0xFFFFE47A;
            case BLUE -> 0xFF86C5FF;
            case GREEN -> 0xFF8AEBA0;
            case NONE -> 0xFFFFE69A;
        };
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

    private static void drawSweepingArc(Vec3 from, Vec3 to, double arcHeight, double maxHalfWidth, int rgb,
                                        float progress, PoseStack pose, MultiBufferSource buffers,
                                        int light, int overlay) {
        float clamped = clamp01(progress);
        float head = Math.min(1f, clamped * 1.35f);
        float tail = Math.max(0f, (clamped - 0.25f) / 0.75f);
        if (head - tail <= 0.01f) return;
        float fade = Math.min(1f, Math.min(clamped / 0.15f, (1f - clamped) / 0.20f));
        int baseAlpha = Math.round(fade * 175);
        if (baseAlpha <= 4) return;

        var delta = to.subtract(from);
        double horizLen = Math.hypot(delta.x, delta.z);
        double sideX = horizLen > 1e-5 ? -delta.z / horizLen : 1.0;
        double sideZ = horizLen > 1e-5 ? delta.x / horizLen : 0.0;
        int pureRgb = rgb & 0x00FFFFFF;

        VertexConsumer out = buffers.getBuffer(RenderType.entityTranslucent(WHITE));
        PoseStack.Pose frame = pose.last();
        int segments = 10;
        for (int i = 0; i < segments; i++) {
            float u0 = i / (float) segments;
            float u1 = (i + 1) / (float) segments;
            float t0 = tail + (head - tail) * u0;
            float t1 = tail + (head - tail) * u1;
            Vec3 p0 = arcPoint(from, to, arcHeight, t0);
            Vec3 p1 = arcPoint(from, to, arcHeight, t1);
            double w0 = maxHalfWidth * Math.sin(Math.PI * u0);
            double w1 = maxHalfWidth * Math.sin(Math.PI * u1);
            int a0 = Math.max(8, Math.round(baseAlpha * (float) Math.sin(Math.PI * u0)));
            int a1 = Math.max(8, Math.round(baseAlpha * (float) Math.sin(Math.PI * u1)));
            int c0 = (a0 << 24) | pureRgb;
            int c1 = (a1 << 24) | pureRgb;
            flatQuad(frame, out, light, overlay,
                    p0.x - sideX * w0, p0.y, p0.z - sideZ * w0,
                    p0.x + sideX * w0, p0.y, p0.z + sideZ * w0,
                    p1.x + sideX * w1, p1.y, p1.z + sideZ * w1,
                    p1.x - sideX * w1, p1.y, p1.z - sideZ * w1,
                    c0, c1);
        }
    }

    private static Vec3 ringPoint(Vec3 center, double radius, double angle) {
        return new Vec3(center.x + Math.cos(angle) * radius, center.y, center.z + Math.sin(angle) * radius);
    }

    private static Vec3 arcPoint(Vec3 from, Vec3 to, double arcHeight, float t) {
        double lift = 4.0 * arcHeight * t * (1.0 - t);
        return new Vec3(
                from.x + (to.x - from.x) * t,
                from.y + (to.y - from.y) * t + lift,
                from.z + (to.z - from.z) * t);
    }

    private static void flatQuad(PoseStack.Pose frame, VertexConsumer out, int light, int overlay,
                                 double x0, double y0, double z0, double x1, double y1, double z1,
                                 double x2, double y2, double z2, double x3, double y3, double z3,
                                 int c0, int c1) {
        out.vertex(frame.pose(), (float) x0, (float) y0, (float) z0).color(c0)
                .uv(0, 0).overlayCoords(overlay).uv2(light).normal(frame.normal(), 0, 1, 0).endVertex();
        out.vertex(frame.pose(), (float) x1, (float) y1, (float) z1).color(c0)
                .uv(1, 0).overlayCoords(overlay).uv2(light).normal(frame.normal(), 0, 1, 0).endVertex();
        out.vertex(frame.pose(), (float) x2, (float) y2, (float) z2).color(c1)
                .uv(1, 1).overlayCoords(overlay).uv2(light).normal(frame.normal(), 0, 1, 0).endVertex();
        out.vertex(frame.pose(), (float) x3, (float) y3, (float) z3).color(c1)
                .uv(0, 1).overlayCoords(overlay).uv2(light).normal(frame.normal(), 0, 1, 0).endVertex();

        out.vertex(frame.pose(), (float) x3, (float) y3, (float) z3).color(c1)
                .uv(0, 1).overlayCoords(overlay).uv2(light).normal(frame.normal(), 0, -1, 0).endVertex();
        out.vertex(frame.pose(), (float) x2, (float) y2, (float) z2).color(c1)
                .uv(1, 1).overlayCoords(overlay).uv2(light).normal(frame.normal(), 0, -1, 0).endVertex();
        out.vertex(frame.pose(), (float) x1, (float) y1, (float) z1).color(c0)
                .uv(1, 0).overlayCoords(overlay).uv2(light).normal(frame.normal(), 0, -1, 0).endVertex();
        out.vertex(frame.pose(), (float) x0, (float) y0, (float) z0).color(c0)
                .uv(0, 0).overlayCoords(overlay).uv2(light).normal(frame.normal(), 0, -1, 0).endVertex();
    }

    private static void billboardQuad(PoseStack.Pose frame, VertexConsumer out, int light, int overlay,
                                      float x0, float y0, float x1, float y1,
                                      float x2, float y2, float x3, float y3, int color) {
        out.vertex(frame.pose(), x0, y0, 0).color(color)
                .uv(0, 0).overlayCoords(overlay).uv2(light).normal(frame.normal(), 0, 0, 1).endVertex();
        out.vertex(frame.pose(), x1, y1, 0).color(color)
                .uv(1, 0).overlayCoords(overlay).uv2(light).normal(frame.normal(), 0, 0, 1).endVertex();
        out.vertex(frame.pose(), x2, y2, 0).color(color)
                .uv(1, 1).overlayCoords(overlay).uv2(light).normal(frame.normal(), 0, 0, 1).endVertex();
        out.vertex(frame.pose(), x3, y3, 0).color(color)
                .uv(0, 1).overlayCoords(overlay).uv2(light).normal(frame.normal(), 0, 0, 1).endVertex();

        out.vertex(frame.pose(), x3, y3, 0).color(color)
                .uv(0, 1).overlayCoords(overlay).uv2(light).normal(frame.normal(), 0, 0, -1).endVertex();
        out.vertex(frame.pose(), x2, y2, 0).color(color)
                .uv(1, 1).overlayCoords(overlay).uv2(light).normal(frame.normal(), 0, 0, -1).endVertex();
        out.vertex(frame.pose(), x1, y1, 0).color(color)
                .uv(1, 0).overlayCoords(overlay).uv2(light).normal(frame.normal(), 0, 0, -1).endVertex();
        out.vertex(frame.pose(), x0, y0, 0).color(color)
                .uv(0, 0).overlayCoords(overlay).uv2(light).normal(frame.normal(), 0, 0, -1).endVertex();
    }

    private static float clamp01(float value) {
        return Math.max(0f, Math.min(1f, value));
    }

    private static float smoothstep(float t) {
        return t * t * (3f - 2f * t);
    }
}
