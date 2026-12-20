package dev.gameplat.common.client.colorcards.tabletop.render;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.gameplat.common.client.colorcards.tabletop.effects.ColorEffects;
import dev.gameplat.common.client.colorcards.tabletop.layout.TabletopLayout;
import dev.gameplat.common.client.colorcards.tabletop.scene.TabletopScene;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.network.chat.Component;

/** 绘制公开动作的短时文字提示。 */
final class NoticeRenderer {
    private final Font font;

    NoticeRenderer(Font font) {
        this.font = font;
    }

    void draw(TabletopLayout layout, TabletopScene scene, PoseStack pose, MultiBufferSource buffers, int light) {
        scene.drawNotice().ifPresent(notice -> drawNotice(layout, notice, pose, buffers, light));
        scene.bonusNotice().ifPresent(notice -> drawBonusNotice(layout, notice, pose, buffers, light));
        scene.announceNotice().ifPresent(notice -> drawAnnounceNotice(layout, notice, pose, buffers, light));
        scene.comboNotice().ifPresent(notice -> drawComboNotice(layout, notice, pose, buffers, light));
        scene.clearNotice().ifPresent(notice -> drawClearNotice(layout, notice, pose, buffers, light));
    }

    private void drawNotice(TabletopLayout layout, TabletopScene.DrawNotice notice, PoseStack pose,
                            MultiBufferSource buffers, int light) {
        var point = layout.hand(notice.chair()).offset(0, 0.12, 0.55);
        String label = "+" + notice.count();
        pose.pushPose();
        try {
            pose.translate(point.x, point.y, point.z);
            pose.mulPose(Minecraft.getInstance().getEntityRenderDispatcher().cameraOrientation());
            pose.scale(-0.022f, -0.022f, 0.022f);
            font.drawInBatch(label, -font.width(label) / 2f, -font.lineHeight / 2f, 0xFFFFDB8D, true,
                    pose.last().pose(), buffers, Font.DisplayMode.NORMAL, 0, light);
        } finally {
            pose.popPose();
        }
    }

    private void drawComboNotice(TabletopLayout layout, TabletopScene.ComboNotice notice, PoseStack pose,
                                 MultiBufferSource buffers, int light) {
        int alpha = Math.round(notice.alpha() * 255);
        // 原版 Font 对 alpha <= 4 的颜色会回退为不透明，跳过尾帧避免闪烁。
        if (alpha <= 4) return;
        var point = layout.discard().anchor().offset(0, 0, 0.52);
        Component label = comboLabel(notice);
        int color = (alpha << 24) | 0xFFE69A;
        pose.pushPose();
        try {
            pose.translate(point.x, point.y, point.z);
            pose.mulPose(Minecraft.getInstance().getEntityRenderDispatcher().cameraOrientation());
            pose.scale(-0.020f, -0.020f, 0.020f);
            font.drawInBatch(label, -font.width(label) / 2f, -font.lineHeight / 2f, color, true,
                    pose.last().pose(), buffers, Font.DisplayMode.NORMAL, 0, light);
        } finally {
            pose.popPose();
        }
    }

    static Component comboLabel(TabletopScene.ComboNotice notice) {
        return switch (notice.kind()) {
            case SAME_NUMBER -> Component.translatable("gui.pekora_game_plat.color_cards.combo_same_number",
                    notice.firstNumber(), notice.count());
            case STRAIGHT -> Component.translatable("gui.pekora_game_plat.color_cards.combo_straight",
                    notice.firstNumber(), notice.lastNumber(), notice.count());
        };
    }

    private void drawClearNotice(TabletopLayout layout, TabletopScene.ClearNotice notice, PoseStack pose,
                                 MultiBufferSource buffers, int light) {
        int alpha = Math.round(notice.alpha() * 255);
        if (alpha <= 4) return;
        var point = layout.discard().anchor().offset(0, 0, 0.52);
        Component label = clearLabel(notice);
        int color = (alpha << 24) | (ColorEffects.clearTintRgb(notice.color()) & 0x00FFFFFF);
        pose.pushPose();
        try {
            pose.translate(point.x, point.y, point.z);
            pose.mulPose(Minecraft.getInstance().getEntityRenderDispatcher().cameraOrientation());
            pose.scale(-0.020f, -0.020f, 0.020f);
            font.drawInBatch(label, -font.width(label) / 2f, -font.lineHeight / 2f, color, true,
                    pose.last().pose(), buffers, Font.DisplayMode.NORMAL, 0, light);
        } finally {
            pose.popPose();
        }
    }

    private void drawBonusNotice(TabletopLayout layout, TabletopScene.BonusNotice notice, PoseStack pose,
                                 MultiBufferSource buffers, int light) {
        int alpha = Math.round(notice.alpha() * 255);
        if (alpha <= 4) return;
        var point = layout.hand(notice.chair()).offset(0, 0.12, 0.56);
        Component label = bonusLabel();
        int color = (alpha << 24) | 0xFFE69A;
        pose.pushPose();
        try {
            pose.translate(point.x, point.y, point.z);
            pose.mulPose(Minecraft.getInstance().getEntityRenderDispatcher().cameraOrientation());
            pose.scale(-0.020f, -0.020f, 0.020f);
            font.drawInBatch(label, -font.width(label) / 2f, -font.lineHeight / 2f, color, true,
                    pose.last().pose(), buffers, Font.DisplayMode.NORMAL, 0, light);
        } finally {
            pose.popPose();
        }
    }

    private void drawAnnounceNotice(TabletopLayout layout, TabletopScene.AnnounceNotice notice, PoseStack pose,
                                    MultiBufferSource buffers, int light) {
        int alpha = Math.round(notice.alpha() * 255);
        if (alpha <= 4) return;
        var point = layout.hand(notice.chair()).offset(0, 0.14, 0.62);
        Component label = announceWorldLabel();
        int color = (alpha << 24) | 0xFFE174;
        pose.pushPose();
        try {
            pose.translate(point.x, point.y, point.z);
            pose.mulPose(Minecraft.getInstance().getEntityRenderDispatcher().cameraOrientation());
            pose.scale(-0.022f, -0.022f, 0.022f);
            font.drawInBatch(label, -font.width(label) / 2f, -font.lineHeight / 2f, color, true,
                    pose.last().pose(), buffers, Font.DisplayMode.NORMAL, 0, light);
        } finally {
            pose.popPose();
        }
    }

    static Component announceWorldLabel() {
        return Component.translatable("gui.pekora_game_plat.color_cards.announce_one_world");
    }

    static Component bonusLabel() {
        return Component.translatable("gui.pekora_game_plat.color_cards.reverse_bonus_notice");
    }

    static Component clearLabel(TabletopScene.ClearNotice notice) {
        Component colorName = Component.translatable(switch (notice.color()) {
            case RED -> "gui.pekora_game_plat.color_cards.color_red";
            case YELLOW -> "gui.pekora_game_plat.color_cards.color_yellow";
            case BLUE -> "gui.pekora_game_plat.color_cards.color_blue";
            case GREEN -> "gui.pekora_game_plat.color_cards.color_green";
            case NONE -> "gui.pekora_game_plat.color_cards.color_any";
        });
        return Component.translatable("gui.pekora_game_plat.color_cards.clear_color_notice",
                colorName, notice.totalRemoved());
    }
}
