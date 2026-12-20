package dev.gameplat.common.client.colorcards.tabletop.effects;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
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

    /** 报单席位常驻金色菱形标识，持续显示直至补牌或终局，暂停时冻结脉动。 */
    public static void drawLastCardMarker(TabletopLayout layout, int chair, boolean paused, long nowMillis,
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
    public static void drawRoundEnd(TabletopLayout layout, TabletopScene.RoundEndEffect end,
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
}
