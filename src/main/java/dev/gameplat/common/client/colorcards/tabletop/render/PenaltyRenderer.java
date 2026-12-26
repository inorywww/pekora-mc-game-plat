package dev.gameplat.common.client.colorcards.tabletop.render;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.gameplat.common.client.colorcards.tabletop.effects.LightningEffects;
import dev.gameplat.common.client.colorcards.tabletop.effects.PenaltyEffects;
import dev.gameplat.common.client.colorcards.tabletop.layout.TabletopLayout;
import dev.gameplat.common.client.colorcards.tabletop.scene.TabletopScene;
import dev.gameplat.common.client.colorcards.tabletop.style.LightningStyle;
import dev.gameplat.common.client.colorcards.tabletop.style.PenaltyStyle;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.network.chat.Component;
import net.minecraft.world.phys.Vec3;

import java.util.Optional;

/** 普通惩罚与汽水的数值、传递和叠加反馈。 */
final class PenaltyRenderer {
    private final NoticeRenderer notices;

    PenaltyRenderer(NoticeRenderer notices) {
        this.notices = notices;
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

    void drawLightningState(TabletopLayout layout, TabletopScene.LightningState state,
                            Optional<TabletopScene.LightningCheck> check, boolean paused, boolean showLabel,
                            long nowMillis, PoseStack pose, MultiBufferSource buffers,
                            int light, int overlay) {
        LightningEffects.drawLightning(layout, state, check, paused, nowMillis, pose, buffers, light, overlay);
        if (!showLabel) return;
        var style = state.style();
        Vec3 point = LightningEffects.lightningPoint(layout, state).add(0, 0.245, 0);
        Component label = lightningLabel(style);
        int color = 0xFF000000 | (style.capped() ? 0xFFB635 : 0xFFF0BC);
        float scale = style.capped() ? .0125f : .015f;
        notices.drawLabel(point, label, color, scale, pose, buffers, light);
    }

    /** 双重惩罚并存时，汽水命中、等待响应、击盾或喷发期间普通惩罚先调暗，轮到普通惩罚处理时恢复满亮。 */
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
        var point = layout.hand(chair).offset(-.27 + style.shake(nowMillis, paused), .18, .46 + style.bounce(nowMillis, paused));
        float alpha = dimmed ? 0.40f : 1.0f;
        PenaltyEffects.drawDrops(point, style, 1, alpha, pose, buffers, light, overlay);
        drawPenaltyBadge(point, style, 1, alpha, pose, buffers, light);
    }

    void drawPenaltyEffect(TabletopLayout layout, TabletopScene.PenaltyEffect effect,
                           PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        var style = effect.style();
        float p = Math.max(0f, Math.min(1f, effect.progress()));
        var from = layout.hand(effect.sourceChair()).offset(-.27, .18, .46);
        Vec3 point;
        float scale;
        float alpha = 1.0f;
        if (effect.phase() == TabletopScene.PenaltyPhase.ACCEPT) {
            var stock = layout.stock().anchor().offset(0, 0, 0.25);
            float eased = p * p * (3f - 2f * p);
            point = PenaltyEffects.penaltyPoint(from, stock, .15, eased);
            scale = 1.0f - 0.55f * eased;
            alpha = p <= 0.70f ? 1.0f : Math.max(0f, 1f - (p - 0.70f) / 0.30f);
        } else {
            var to = layout.hand(effect.targetChair()).offset(-.27, .18, .46);
            if (effect.stacked()) {
                if (p < 0.35f) {
                    point = from;
                    scale = 1.0f + 0.25f * (float) Math.sin((p / 0.35f) * Math.PI);
                } else {
                    float u = (p - 0.35f) / 0.65f;
                    float eased = u * u * (3f - 2f * u);
                    point = PenaltyEffects.penaltyPoint(from, to, .15, eased);
                    scale = 1.0f;
                }
            } else {
                float u = p < 0.20f ? 0f : (p - 0.20f) / 0.80f;
                float eased = u * u * (3f - 2f * u);
                point = PenaltyEffects.penaltyPoint(from, to, .15, eased);
                scale = p < 0.20f ? 0.80f + 0.25f * (p / 0.20f) : 1.05f - 0.05f * eased;
            }
        }
        if (effect.phase() == TabletopScene.PenaltyPhase.SEND && effect.amount() > effect.previousAmount()) {
            // 预告牌背靠近摸牌堆，累计数字沿较高的弧线传递，避免叠到牌背上。
            point = point.add(0, .125 * Math.max(0, 1 - p / .65), 0);
        }
        PenaltyEffects.drawDrops(point, style, scale, alpha, pose, buffers, light, overlay);
        drawPenaltyBadge(point, style, scale, alpha, pose, buffers, light);
    }

    private void drawPenaltyBadge(Vec3 point, PenaltyStyle style, float scale, float alphaFactor,
                                  PoseStack pose, MultiBufferSource buffers, int light) {
        int alpha = Math.round(Math.max(0f, Math.min(1f, alphaFactor)) * 255);
        if (alpha <= 4) return;
        Component label = penaltyLabel(style);
        if (style.exclamations() > 0) label = label.copy().append(" " + "!".repeat(style.exclamations()));
        int color = (alpha << 24) | (style.rgb() & 0x00FFFFFF);
        notices.drawLabel(point, label, color, (style.capped() ? .014f : .020f) * scale, pose, buffers, light);
    }
}
