package dev.gameplat.common.client.colorcards.tabletop.effects;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import dev.gameplat.common.client.colorcards.tabletop.layout.PileProfile;
import dev.gameplat.common.client.colorcards.tabletop.layout.TabletopLayout;
import dev.gameplat.common.client.colorcards.tabletop.scene.TabletopScene;
import dev.gameplat.common.client.colorcards.tabletop.victory.VictoryModel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;

import static dev.gameplat.common.client.colorcards.tabletop.effects.EffectGeometry.*;

/** 最后一张牌提示和终局庆祝。 */
public final class RoundEffects {
    private RoundEffects() {}

    /** 为最后一张手牌背叠加柔和脉动的金色外框光晕（在单牌局部坐标系下绘制，暂停时冻结）。 */
    public static void drawLastCardGlow(boolean paused, long nowMillis, PoseStack pose,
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

    /** 两面各画一次折尖，数字对各自视角正向。除公开的一张标记外只绘制牌背。 */
    public static void drawFold(float amount, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        var out = buffers.getBuffer(RenderType.entityTranslucent(WHITE));
        for (int side : new int[]{1, -1}) {
            pose.pushPose();
            pose.translate(0, 0, side == 1 ? PileProfile.of(1).height() + .003 : -.003);
            if (side < 0) pose.mulPose(Axis.YP.rotationDegrees(180));
            pose.translate(TabletopLayout.CARD_WIDTH / 2, TabletopLayout.CARD_HEIGHT / 2, 0);
            pose.scale(amount, amount, 1);
            billboardQuad(pose.last(), out, light, overlay, -.128f, 0, 0, -.128f, 0, 0, 0, 0, 0xFF864414);
            pose.translate(0, 0, .001);
            billboardQuad(pose.last(), out, light, overlay, -.114f, 0, 0, -.114f, 0, 0, 0, 0, 0xFFFFDD57);
            pose.translate(0, 0, .001);
            final int ink = 0xFF783510;
            var f = pose.last();
            billboardQuad(f, out, light, overlay, -.04f, -.054f, -.027f, -.054f, -.027f, -.012f, -.04f, -.012f, ink);
            billboardQuad(f, out, light, overlay, -.051f, -.033f, -.04f, -.033f, -.04f, -.018f, -.051f, -.018f, ink);
            billboardQuad(f, out, light, overlay, -.05f, -.064f, -.017f, -.064f, -.017f, -.054f, -.05f, -.054f, ink);
            pose.popPose();
        }
    }

    public static void drawRoundEnd(TabletopLayout layout, TabletopScene.RoundEndEffect end, int discardSize,
                                    boolean decorate, boolean localWinner, PoseStack pose,
                                    MultiBufferSource buffers, int light, int overlay) {
        float t = clamp01(end.progress());
        var out = buffers.getBuffer(RenderType.entityTranslucent(WHITE));
        if (end.winnerChair().isPresent()) {
            VictoryModel.draw(layout, end.winnerChair().getAsInt(), discardSize, t,
                    decorate, localWinner, pose.last(), out, overlay);
            return;
        }
        // 平局仍只在桌心收束银白环。
        int alpha = Math.round(245 * Math.min(1, Math.min(t / .12f, (1 - t) / .22f)));
        if (alpha <= 4) return;
        var center = layout.discard().anchor().offset(0, 0, .21);
        double radius = .48 * (1 - smoothstep(t));
        drawHorizontalRing(pose.last(), out, light, overlay, center, radius, radius + .033, 32,
                (alpha << 24) | 0xEBF8FF);
    }
}
