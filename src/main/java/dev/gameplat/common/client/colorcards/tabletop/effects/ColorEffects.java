package dev.gameplat.common.client.colorcards.tabletop.effects;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.gameplat.common.client.colorcards.card.CardFaceRenderer;
import dev.gameplat.common.client.colorcards.tabletop.layout.PileProfile;
import dev.gameplat.common.client.colorcards.tabletop.layout.TabletopLayout;
import dev.gameplat.common.client.colorcards.tabletop.scene.TabletopScene;
import dev.gameplat.engine.games.colorcards.card.CardColor;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;

import static dev.gameplat.common.client.colorcards.tabletop.effects.EffectGeometry.*;

/** 清空光带、待选色环和选色扩散。 */
public final class ColorEffects {
    private ColorEffects() {}

    /** 沿席位到中央弃牌堆的收拢弧线绘制双面同色半透明光带。 */
    public static void drawClearRibbon(TabletopLayout layout, TabletopScene.ClearRibbon ribbon, boolean decorate, PoseStack pose,
                                       MultiBufferSource buffers, int light, int overlay) {
        var from = layout.hand(ribbon.chair()).offset(0, 0.06, 0.20);
        var to = layout.discard().anchor().offset(0, 0, 0.14);
        drawSweepingArc(from, to, 0.24, 0.032, clearTintRgb(ribbon.color()), ribbon.progress(),
                pose, buffers, light, overlay);
        if (!decorate) return;
        var out = buffers.getBuffer(RenderType.entityTranslucent(WHITE));
        for (int i = 0; i < 4; i++) {
            float u = clamp01(ribbon.progress() * 1.45f - .15f * i);
            if (u <= 0 || u >= 1) continue;
            double angle = 5 * u + i * 1.57;
            var point = ringPoint(arcPoint(from, to, .24, u), .115 * Math.sin(Math.PI * u), angle);
            OrchardDecor.leaf(pose.last(), out, light, overlay, point, angle, .063, clearTintRgb(ribbon.color()));
        }
    }

    public static int clearTintRgb(CardColor color) {
        return switch (color) {
            case RED -> 0xFFFF8C8C;
            case YELLOW -> 0xFFFFE47A;
            case BLUE -> 0xFF86C5FF;
            case GREEN -> 0xFF8AEBA0;
            case NONE -> 0xFFFFE69A;
        };
    }

    /** 万能牌待选色期间围绕中央弃牌堆缓转的四色环（红/黄/蓝/绿），暂停时冻结，选色或终局即熄灭。 */
    public static void drawWildColorRing(TabletopLayout layout, boolean paused, long nowMillis,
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
                horizontalSector(frame, out, light, overlay, center, innerR, outerR, a0, a1, color);
            }
        }
    }

    /** 万能选色确认后在顶牌内框范围内用 0.4 秒从中心向外平滑扩散选定颜色，结束后不残留光环。 */
    public static void drawColorSpread(TabletopLayout layout, int discardSize, TabletopScene.ColorSpread spread,
                                       PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        if (discardSize < 1) return;
        float t = smoothstep(clamp01(spread.progress()));
        if (t <= 0.01f) return;
        float maxW = (float) TabletopLayout.CARD_WIDTH / 2f - 0.012f;
        float maxH = (float) TabletopLayout.CARD_HEIGHT / 2f - 0.012f;
        float hw = maxW * t;
        float hh = maxH * t;
        int fillAlpha = Math.round(85 * (float) Math.sin(Math.PI * t));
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
}
