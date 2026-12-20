package dev.gameplat.common.client.colorcards.tabletop.render;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.gameplat.common.client.colorcards.tabletop.effects.LightningEffects;
import dev.gameplat.common.client.colorcards.tabletop.effects.PenaltyEffects;
import dev.gameplat.common.client.colorcards.tabletop.layout.TabletopLayout;
import dev.gameplat.common.client.colorcards.tabletop.scene.TabletopScene;
import dev.gameplat.common.client.colorcards.tabletop.style.LightningStyle;
import dev.gameplat.common.client.colorcards.tabletop.style.PenaltyStyle;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.network.chat.Component;
import net.minecraft.world.phys.Vec3;

/** 普通惩罚与雷球的数值、传递和叠加反馈。 */
final class PenaltyRenderer {
    private final Font font;

    PenaltyRenderer(Font font) {
        this.font = font;
    }

    static Component penaltyLabel(PenaltyStyle style) {
        return style.capped()
                ? Component.translatable("gui.pekora_game_plat.color_cards.penalty_capped", style.amount())
                : Component.literal("+" + style.amount());
    }

    static Component lightningLabel(LightningStyle style) {
        return style.capped()
                ? Component.translatable("gui.pekora_game_plat.color_cards.lightning_capped", style.power())
                : Component.translatable("gui.pekora_game_plat.color_cards.lightning_power", style.power());
    }

    void drawLightningState(TabletopLayout layout, TabletopScene.LightningState state, boolean paused,
                            long nowMillis, PoseStack pose, MultiBufferSource buffers,
                            int light, int overlay) {
        LightningEffects.drawLightning(layout, state, paused, nowMillis, pose, buffers, light, overlay);
        var style = state.style();
        Vec3 point = LightningEffects.lightningPoint(layout, state).add(0, 0.14, 0);
        Component label = lightningLabel(style);
        int color = 0xFF000000 | (style.capped() ? 0xF5D9FF : 0xE6C6FF);
        float scale = 0.018f * (style.capped() ? 1.08f : 1.0f);
        pose.pushPose();
        try {
            pose.translate(point.x, point.y, point.z);
            pose.mulPose(Minecraft.getInstance().getEntityRenderDispatcher().cameraOrientation());
            pose.scale(-scale, -scale, scale);
            font.drawInBatch(label, -font.width(label) / 2f, -font.lineHeight / 2f, color, true,
                    pose.last().pose(), buffers, Font.DisplayMode.NORMAL, 0, light);
        } finally {
            pose.popPose();
        }
    }

    /** 双重惩罚并存时，雷击判定命中、等待响应、击盾或落雷期间普通惩罚先调暗，轮到普通惩罚处理时恢复满亮。 */
    static boolean isOrdinaryPenaltyDimmed(TabletopScene scene) {
        if (scene.lightningStrike().isPresent()) return true;
        if (scene.lightningCheck().isPresent()) {
            var check = scene.lightningCheck().get();
            return check.hit() && check.progress() >= 0.5f;
        }
        if (scene.lightning().isPresent()) {
            return scene.lightning().get().hit();
        }
        return false;
    }

    void drawSteadyPenalty(TabletopLayout layout, int chair, int amount, boolean paused, boolean dimmed,
                           long nowMillis, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        var style = PenaltyStyle.of(amount);
        var point = layout.hand(chair).offset(0, 0.14, 0.56);
        float scale = style.pulseScale(nowMillis, paused);
        float alpha = dimmed ? 0.40f : 1.0f;
        PenaltyEffects.drawPenaltyEnergyRing(point, style, scale, alpha, paused, nowMillis,
                pose, buffers, light, overlay);
        drawPenaltyBadge(point, style, scale, alpha, pose, buffers, light);
    }

    void drawPenaltyEffect(TabletopLayout layout, TabletopScene.PenaltyEffect effect, long nowMillis,
                           PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        var style = effect.style();
        float p = Math.max(0f, Math.min(1f, effect.progress()));
        var from = layout.hand(effect.sourceChair()).offset(0, 0.14, 0.56);
        Vec3 point;
        float scale;
        float alpha = 1.0f;
        if (effect.phase() == TabletopScene.PenaltyPhase.ACCEPT) {
            var stock = layout.stock().anchor().offset(0, 0, 0.25);
            float eased = p * p * (3f - 2f * p);
            point = PenaltyEffects.penaltyPoint(from, stock, 0.22, eased);
            scale = 1.0f - 0.55f * eased;
            alpha = p <= 0.70f ? 1.0f : Math.max(0f, 1f - (p - 0.70f) / 0.30f);
        } else {
            var to = layout.hand(effect.targetChair()).offset(0, 0.14, 0.56);
            if (effect.stacked()) {
                if (p < 0.35f) {
                    point = from;
                    scale = 1.0f + 0.45f * (float) Math.sin((p / 0.35f) * Math.PI);
                } else {
                    float u = (p - 0.35f) / 0.65f;
                    float eased = u * u * (3f - 2f * u);
                    point = PenaltyEffects.penaltyPoint(from, to, 0.24, eased);
                    scale = 1.15f - 0.15f * eased;
                }
            } else {
                float u = p < 0.20f ? 0f : (p - 0.20f) / 0.80f;
                float eased = u * u * (3f - 2f * u);
                point = PenaltyEffects.penaltyPoint(from, to, 0.24, eased);
                scale = p < 0.20f ? 0.80f + 0.25f * (p / 0.20f) : 1.05f - 0.05f * eased;
            }
        }
        PenaltyEffects.drawPenaltyEnergyRing(point, style, scale, alpha, false, nowMillis,
                pose, buffers, light, overlay);
        drawPenaltyBadge(point, style, scale, alpha, pose, buffers, light);
    }

    private void drawPenaltyBadge(Vec3 point, PenaltyStyle style, float scale, float alphaFactor,
                                  PoseStack pose, MultiBufferSource buffers, int light) {
        int alpha = Math.round(Math.max(0f, Math.min(1f, alphaFactor)) * 255);
        if (alpha <= 4) return;
        Component label = penaltyLabel(style);
        int color = (alpha << 24) | (style.rgb() & 0x00FFFFFF);
        pose.pushPose();
        try {
            pose.translate(point.x, point.y, point.z);
            pose.mulPose(Minecraft.getInstance().getEntityRenderDispatcher().cameraOrientation());
            float s = 0.022f * scale;
            pose.scale(-s, -s, s);
            font.drawInBatch(label, -font.width(label) / 2f, -font.lineHeight / 2f, color, true,
                    pose.last().pose(), buffers, Font.DisplayMode.NORMAL, 0, light);
        } finally {
            pose.popPose();
        }
    }
}
