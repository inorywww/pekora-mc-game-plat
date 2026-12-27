package dev.gameplat.common.client.colorcards.tabletop.render;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.gameplat.common.client.colorcards.tabletop.animation.ClearAnimation;
import dev.gameplat.common.client.colorcards.tabletop.effects.ColorEffects;
import dev.gameplat.common.client.colorcards.tabletop.layout.TabletopLayout;
import dev.gameplat.common.client.colorcards.tabletop.playback.TurnNotices;
import dev.gameplat.common.client.colorcards.tabletop.scene.TabletopScene;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.network.chat.Component;
import net.minecraft.world.phys.Vec3;

import java.util.UUID;

/** 绘制公开动作的短时文字提示。 */
final class NoticeRenderer {
    private final Font font;

    NoticeRenderer(Font font) {
        this.font = font;
    }

    void draw(TabletopLayout layout, TabletopScene scene, boolean showDrawLabel, PoseStack pose, MultiBufferSource buffers, int light) {
        if (showDrawLabel) scene.drawNotice().ifPresent(notice -> drawNotice(layout, notice, pose, buffers, light));
        scene.bonusNotice().ifPresent(notice -> drawBonusNotice(layout, notice, pose, buffers, light));
        // 自己已有折角和头像双响提示，近景再挂一行「报单」会压在组合文字上。
        var player = Minecraft.getInstance().player;
        scene.announceNotice().filter(n -> player == null || showAnnouncement(scene, n.chair(), player.getUUID()))
                .ifPresent(notice -> drawAnnounceNotice(layout, notice, pose, buffers, light));
        scene.comboNotice().ifPresent(notice -> drawComboNotice(layout, notice, pose, buffers, light));
        scene.clearNotice().ifPresent(notice -> drawClearNotice(layout, notice, pose, buffers, light));
    }

    void drawTurn(TabletopLayout layout, TurnNotices.Notice notice, PoseStack pose,
                  MultiBufferSource buffers, int light) {
        var point = layout.hand(notice.chair()).offset(0, 0.12, 0.55);
        var label = switch (notice.kind()) {
            case DRAW -> Component.literal("+1");
            case PASS -> Component.translatable("gui.pekora_game_plat.color_cards.btn_pass_empty");
            case DECLINE_BONUS -> Component.translatable("gui.pekora_game_plat.color_cards.btn_pass_bonus");
        };
        drawLabel(point, label, 0xFFFFDB8D, 0.022f, pose, buffers, light);
    }

    private void drawNotice(TabletopLayout layout, TabletopScene.DrawNotice notice, PoseStack pose,
                            MultiBufferSource buffers, int light) {
        var point = layout.hand(notice.chair()).offset(0, 0.12, 0.55);
        Component label = Component.literal("+" + notice.count());
        drawLabel(point, label, 0xFFFFDB8D, 0.022f, pose, buffers, light);
    }

    private void drawComboNotice(TabletopLayout layout, TabletopScene.ComboNotice notice, PoseStack pose,
                                 MultiBufferSource buffers, int light) {
        int alpha = Math.round(notice.alpha() * 255);
        // 原版 Font 对 alpha <= 4 的颜色会回退为不透明，跳过尾帧避免闪烁。
        if (alpha <= 4) return;
        var point = layout.discard().anchor().offset(0, 0, 0.52);
        Component label = comboLabel(notice);
        int color = (alpha << 24) | 0xFFE69A;
        drawLabel(point, label, color, 0.020f, pose, buffers, light);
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
        // 减牌数在风带上沿，整段保持同一高度，避免牌背飞过数字或收风时文字下跳。
        var point = layout.discard().anchor().offset(0, 0, clearHeight(notice.totalRemoved()));
        Component label = clearLabel(notice);
        int color = (alpha << 24) | (ColorEffects.clearTintRgb(notice.color()) & 0x00FFFFFF);
        drawLabel(point, label, color, 0.016f, pose, buffers, light);
    }

    static double clearHeight(int totalRemoved) {
        return switch (ClearAnimation.wind(totalRemoved - 1)) {
            case NONE -> .52;
            case GUST -> .63;
            case SPIRAL -> .69;
            case TORNADO -> .72;
        };
    }

    private void drawBonusNotice(TabletopLayout layout, TabletopScene.BonusNotice notice, PoseStack pose,
                                 MultiBufferSource buffers, int light) {
        int alpha = Math.round(notice.alpha() * 255);
        if (alpha <= 4) return;
        var point = layout.hand(notice.chair()).offset(0, 0.12, 0.56);
        Component label = bonusLabel();
        int color = (alpha << 24) | 0xFFE69A;
        drawLabel(point, label, color, 0.020f, pose, buffers, light);
    }

    static boolean showAnnouncement(TabletopScene scene, int chair, UUID viewer) {
        return scene.hands().stream().noneMatch(h -> h.chairIndex() == chair && h.operator().filter(viewer::equals).isPresent());
    }

    private void drawAnnounceNotice(TabletopLayout layout, TabletopScene.AnnounceNotice notice, PoseStack pose,
                                    MultiBufferSource buffers, int light) {
        int alpha = Math.round(notice.alpha() * 255);
        if (alpha <= 4) return;
        var point = layout.hand(notice.chair()).offset(-.12, .12, .675);
        Component label = announceWorldLabel();
        int color = (alpha << 24) | 0xFFE174;
        drawLabel(point, label, color, 0.013f, pose, buffers, light);
    }

    void drawLabel(Vec3 point, Component label, int color, float scale, PoseStack pose,
                           MultiBufferSource buffers, int light) {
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
