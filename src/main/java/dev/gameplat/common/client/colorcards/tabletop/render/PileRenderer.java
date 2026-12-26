package dev.gameplat.common.client.colorcards.tabletop.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.gameplat.common.client.colorcards.card.CardFaceRenderer;
import dev.gameplat.common.client.colorcards.card.CardTextures;
import dev.gameplat.common.client.colorcards.tabletop.animation.CardMotion;
import dev.gameplat.common.client.colorcards.tabletop.layout.PileProfile;
import dev.gameplat.common.client.colorcards.tabletop.layout.TabletopLayout;
import dev.gameplat.common.client.colorcards.tabletop.scene.TabletopScene;
import dev.gameplat.engine.games.colorcards.card.Card;
import dev.gameplat.engine.games.colorcards.card.CardColor;
import dev.gameplat.engine.games.colorcards.view.PublicPiles;
import javax.annotation.Nullable;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;

/** 绘制牌堆与移动中的牌，背面不查询真实牌面。 */
final class PileRenderer {
    private final Font font;

    PileRenderer(Font font) {
        this.font = font;
    }

    void drawPiles(TabletopLayout layout, TabletopScene scene, PoseStack pose,
                   MultiBufferSource buffers, int light, int overlay) {
        var piles = scene.piles();
        if (piles.stockSize() > 0) {
            draw(layout.stock(), piles.stockSize(), null, pose, buffers, light, overlay);
        }
        scene.penaltyEffect().ifPresent(effect -> preview(layout, piles.stockSize(), effect, pose, buffers, light, overlay));
        if (piles.discardSize() > 0) {
            draw(layout.discard(), piles.discardSize(), piles, pose, buffers, light, overlay);
        }
        // 用指定色的同一张图从中心向外揭开，万能符号和角标不会被纯色遮住。
        scene.colorSpread().ifPresent(spread -> {
            if (piles.discardSize() == 0) return;
            var texture = CardTextures.tabletopLocation(textureCard(piles), spread.color());
            CardTextures.resolve(Minecraft.getInstance().getResourceManager(), texture).ifPresent(image -> {
                pose.pushPose();
                layout.discard().apply(pose);
                pose.translate(0, 0, PileProfile.of(piles.discardSize()).height() + .001);
                ThinCardModel.reveal(pose, buffers.getBuffer(RenderType.entityCutout(image)), light, overlay, spread.progress());
                pose.popPose();
            });
        });
        if (scene.openingProgress().isPresent()) {
            shadow(layout, 0, scene.openingProgress().get(), pose, buffers, light, overlay);
            pose.pushPose();
            try {
                CardMotion.opening(layout, piles.stockSize() + 1).apply(pose, scene.openingProgress().get());
                drawBody(1, piles, true, pose, buffers, light, overlay);
            } finally {
                pose.popPose();
            }
        }
        scene.recycleStack().ifPresent(stack -> {
            pose.pushPose();
            try {
                CardMotion.recycle(layout, stack.count()).apply(pose, stack.progress());
                drawBody(stack.count(), null, false, pose, buffers, light, overlay);
            } finally {
                pose.popPose();
            }
        });
    }

    static int previewCount(TabletopScene.PenaltyEffect effect) {
        int added = effect.amount() - effect.previousAmount();
        return effect.phase() == TabletopScene.PenaltyPhase.SEND && (added == 2 || added == 4) ? added : 0;
    }

    // 只预告本次增加的张数，牌背弹回原位。接受之后再由 DrawAnimation 处理实际摸牌。
    private static void preview(TabletopLayout layout, int stock, TabletopScene.PenaltyEffect effect,
                                PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        int count = previewCount(effect);
        for (int i = 0; i < count; i++) {
            float t = effect.progress() * 2.1f - i * .09f;
            if (t <= 0 || t >= 1) continue;
            double up = 4 * t * (1 - t);
            double slot = i - (count - 1) * .5;
            pose.pushPose();
            layout.stock().apply(pose);
            pose.translate((.15 * slot - .20) * up, 0, PileProfile.of(stock).height() + (.14 + i * .018) * up);
            pose.scale(.70f, .70f, 1);
            pose.mulPose(Axis.XP.rotationDegrees((float) (60 * up)));
            pose.mulPose(Axis.ZP.rotationDegrees((float) (-12 * slot * up)));
            ThinCardModel.drawHidden(pose, image -> buffers.getBuffer(RenderType.entityCutout(image)),
                    light, overlay, CardTextures.resolveHidden(), CardTextures.resolveBack(), true);
            pose.popPose();
        }
    }

    void drawFlights(TabletopLayout layout, TabletopScene scene, boolean wheelVisible, PoseStack pose,
                     MultiBufferSource buffers, int light, int overlay) {
        for (var flight : scene.flights()) {
            if (flight.face().isPresent()) {
                shadow(layout, flight.pileSize() - 1, flight.progress(), pose, buffers, light, overlay);
            }
            pose.pushPose();
            try {
                flight.apply(layout, pose, wheelVisible);
                if (flight.face().isEmpty()) {
                    ThinCardModel.drawHidden(pose, image -> buffers.getBuffer(RenderType.entityCutout(image)),
                            light, overlay, CardTextures.resolveHidden(), CardTextures.resolveBack(), true);
                } else {
                    var card = flight.face().get();
                    var face = new PublicPiles(0, 1, card.kind(), card.number(), card.color(), false);
                    drawBody(1, face, true, pose, buffers, light, overlay);
                }
            } finally {
                pose.popPose();
            }
        }
    }

    // 阴影贴在原顶牌上方，接触时最深，弹起时变淡，飞行结束即移除。
    private static void shadow(TabletopLayout layout, int below, float t, PoseStack pose,
                               MultiBufferSource buffers, int light, int overlay) {
        if (t <= .54f) return;
        float strength = t < .8f ? (t - .54f) / .26f : Math.abs(t - .9f) * 10;
        pose.pushPose();
        layout.discard().apply(pose);
        pose.translate(.006, -.008, PileProfile.of(below).height() + .001);
        ThinCardModel.shadow(pose, buffers, light, overlay, Math.round(32 + 70 * strength));
        pose.popPose();
    }

    // 副本号仅满足共用贴图接口，不能从公共视图推断真实副本。牌型和符号保留原始身份，展示色单独传给贴图和底色。
    static Card textureCard(PublicPiles piles) {
        var color = switch (piles.kind()) {
            case WILD, WILD_DRAW_FOUR, SHIELD, LIGHTNING, WHEEL -> CardColor.NONE;
            default -> piles.faceColor();
        };
        return new Card(color, piles.kind(), piles.number(), 1);
    }

    static int fillColor(@Nullable PublicPiles piles) {
        return piles == null ? ThinCardModel.BACK_FILL : CardFaceRenderer.fillColor(piles.faceColor());
    }

    private void draw(TabletopLayout.Pile pile, int count, @Nullable PublicPiles piles,
                      PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        pose.pushPose();
        try {
            pile.apply(pose);
            drawBody(count, piles, false, pose, buffers, light, overlay);
        } finally {
            pose.popPose();
        }
    }

    private void drawBody(int count, @Nullable PublicPiles piles, boolean flying, PoseStack pose,
                          MultiBufferSource buffers, int light, int overlay) {
        var profile = PileProfile.of(count);
        var face = piles == null ? null : textureCard(piles);
        var texture = piles == null ? CardTextures.resolveBack() : CardTextures.resolve(
                Minecraft.getInstance().getResourceManager(), CardTextures.tabletopLocation(face, piles.faceColor()));
        int fill = fillColor(piles);
        if (flying) {
            ThinCardModel.drawFlying(pose, image -> buffers.getBuffer(RenderType.entityCutout(image)),
                    light, overlay, fill, texture, CardTextures.resolveBack());
        } else {
            ThinCardModel.draw(pose, image -> buffers.getBuffer(RenderType.entityCutout(image)),
                    light, overlay, profile, fill, texture);
        }
        if (texture.isEmpty()) {
            var label = face == null ? CardFaceRenderer.backMark() : CardFaceRenderer.centerLabel(face);
            // 旋转后 6 和 9 的字形容易混淆，标出每个方向的数字底边。
            if (face != null && (face.number() == 6 || face.number() == 9)) {
                label = label.copy().withStyle(ChatFormatting.UNDERLINE);
            }
            pose.translate(0, 0, profile.height());
            ThinCardModel.labels(pose, buffers, light, font, label, face == null ? 0xFFFFDB8D : 0xFFFFFFFF);
        }
    }
}
