package dev.gameplat.common.client.colorcards.tabletop.effects;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import dev.gameplat.common.client.colorcards.tabletop.layout.PileProfile;
import dev.gameplat.common.client.colorcards.tabletop.layout.TabletopLayout;
import dev.gameplat.common.client.colorcards.tabletop.scene.TabletopScene;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.world.phys.Vec3;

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

    /** 皇冠先落下，再弹起一次。平局只在桌心收束，不给任何席位胜利标记。 */
    static double crownHeight(float t) {
        if (t < .36f) return .39 + .20 * (1 - Math.pow(t / .36, 2));
        float u = clamp01((t - .36f) / .24f);
        return .39 + .055 * 4 * u * (1 - u);
    }

    public static void drawRoundEnd(TabletopLayout layout, TabletopScene.RoundEndEffect end,
                                    boolean decorate, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        float t = clamp01(end.progress());
        int alpha = Math.round(245 * Math.min(1, Math.min(t / .12f, (1 - t) / .22f)));
        if (alpha <= 4) return;
        var out = buffers.getBuffer(RenderType.entityTranslucent(WHITE));
        if (end.winnerChair().isEmpty()) {
            var center = layout.discard().anchor().offset(0, 0, .21);
            double radius = .48 * (1 - smoothstep(t));
            drawHorizontalRing(pose.last(), out, light, overlay, center, radius, radius + .033, 32,
                    (alpha << 24) | 0xEBF8FF);
            return;
        }
        var anchor = layout.hand(end.winnerChair().getAsInt());
        var point = anchor.offset(0, .30, crownHeight(t));
        pose.pushPose();
        pose.translate(point.x, point.y, point.z);
        pose.mulPose(Minecraft.getInstance().getEntityRenderDispatcher().cameraOrientation());
        var f = pose.last();
        int gold = (alpha << 24) | 0xFFB624;
        int edge = (alpha << 24) | 0xFFF190;
        billboardQuad(f, out, light, overlay, -.135f, -.07f, .135f, -.07f, .15f, .012f, -.15f, .012f, gold);
        billboardQuad(f, out, light, overlay, -.13f, -.082f, .13f, -.082f, .13f, -.056f, -.13f, -.056f, edge);
        for (int i = -1; i <= 1; i++) {
            float x = i * .10f, peak = i * .15f;
            float h = i == 0 ? .14f : .10f;
            billboardQuad(f, out, light, overlay, x - .05f, .012f, x + .05f, .012f, peak, h, peak, h, gold);
            billboardQuad(f, out, light, overlay, peak - .018f, h - .018f, peak + .018f, h - .018f,
                    peak + .018f, h + .018f, peak - .018f, h + .018f, edge);
        }
        billboardQuad(f, out, light, overlay, 0, -.05f, .03f, -.015f, 0, .02f, -.03f, -.015f, (alpha << 24) | 0xD83827);
        pose.popPose();
        if (decorate) celebrate(anchor, pose, out, t, alpha, light, overlay);
    }

    private static void celebrate(TabletopLayout.Anchor anchor, PoseStack pose, VertexConsumer out,
                                  float t, int alpha, int light, int overlay) {
        for (int i = 0; i < 14; i++) {
            double u = clamp01(t * 1.25f - (i % 4) * .08f);
            if (u <= 0 || u >= 1) continue;
            double side = (i % 2 == 0 ? -1 : 1) * (.22 + .36 * u) + .06 * Math.cos(6 * u + i);
            double height = .13 + (.39 + .05 * (i % 3)) * 4 * u * (1 - u);
            Vec3 p = anchor.offset(side, .30 + .16 * Math.sin(i * 2.4), height);
            int opacity = Math.round(alpha * (float) Math.min(1, 5 * (1 - u))) << 24;
            if (i % 3 == 0) {
                OrchardDecor.leaf(pose.last(), out, light, overlay, p, 7 * u + i, .064, opacity | 0xA4D854);
                continue;
            }
            pose.pushPose();
            pose.translate(p.x, p.y, p.z);
            pose.mulPose(Minecraft.getInstance().getEntityRenderDispatcher().cameraOrientation());
            pose.mulPose(Axis.ZP.rotation((float) (i + 5 * u)));
            var frame = pose.last();
            if (i % 5 == 0) {
                int petal = opacity | 0xFFF4DA;
                billboardQuad(frame, out, light, overlay, -.016f,-.049f,.016f,-.049f,.016f,.049f,-.016f,.049f,petal);
                billboardQuad(frame, out, light, overlay, -.049f,-.016f,.049f,-.016f,.049f,.016f,-.049f,.016f,petal);
                pose.translate(0, 0, .001);
                drawDisc(pose.last(), out, light, overlay, .018f, 8, opacity | 0xFFAF25);
            } else {
                billboardQuad(frame, out, light, overlay, -.02f,-.036f,.02f,-.036f,.02f,.036f,-.02f,.036f,
                        opacity | (i % 2 == 0 ? 0xF6614A : 0xFFD246));
            }
            pose.popPose();
        }
    }
}
