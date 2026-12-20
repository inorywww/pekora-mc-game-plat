package dev.gameplat.common.client.colorcards.tabletop.render;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.gameplat.common.client.colorcards.card.CardFaceRenderer;
import dev.gameplat.common.client.colorcards.card.CardTextures;
import dev.gameplat.common.client.colorcards.tabletop.animation.CardMotion;
import dev.gameplat.common.client.colorcards.tabletop.layout.PileProfile;
import dev.gameplat.common.client.colorcards.tabletop.layout.TabletopLayout;
import dev.gameplat.common.client.colorcards.tabletop.scene.TabletopScene;
import dev.gameplat.engine.games.colorcards.card.Card;
import dev.gameplat.engine.games.colorcards.card.CardColor;
import dev.gameplat.engine.games.colorcards.view.PublicPiles;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;

import javax.annotation.Nullable;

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
        if (piles.discardSize() > 0) {
            draw(layout.discard(), piles.discardSize(), piles, pose, buffers, light, overlay);
        }
        if (scene.openingProgress().isPresent()) {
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

    void drawFlights(TabletopLayout layout, TabletopScene scene, PoseStack pose,
                     MultiBufferSource buffers, int light, int overlay) {
        for (var flight : scene.flights()) {
            pose.pushPose();
            try {
                flight.motion(layout).apply(pose, flight.progress());
                if (flight.face().isEmpty()) {
                    ThinCardModel.drawHandBack(pose, image -> buffers.getBuffer(RenderType.entityCutout(image)),
                            light, overlay, CardTextures.resolveBack());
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

    // 副本号仅满足共用贴图接口，不能从公共视图推断真实副本。牌型和符号保留原始身份，展示色单独传给贴图和底色。
    static Card textureCard(PublicPiles piles) {
        var color = switch (piles.kind()) {
            case WILD, WILD_DRAW_FOUR, SHIELD, LIGHTNING -> CardColor.NONE;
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
