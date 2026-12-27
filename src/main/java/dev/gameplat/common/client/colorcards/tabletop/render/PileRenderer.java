package dev.gameplat.common.client.colorcards.tabletop.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.gameplat.common.client.colorcards.card.CardFaceRenderer;
import dev.gameplat.common.client.colorcards.card.CardTextures;
import dev.gameplat.common.client.colorcards.hand.LocalThrow;
import dev.gameplat.common.client.colorcards.tabletop.animation.CardFlight;
import dev.gameplat.common.client.colorcards.tabletop.animation.CardMotion;
import dev.gameplat.common.client.colorcards.tabletop.animation.PileImpact;
import dev.gameplat.common.client.colorcards.tabletop.effects.FlightEffects;
import net.minecraft.core.BlockPos;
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

    void drawPiles(TabletopLayout layout, TabletopScene scene, PileImpact impact, PoseStack pose,
                   MultiBufferSource buffers, int light, int overlay) {
        var piles = scene.piles();
        if (piles.stockSize() > 0) {
            pose.pushPose();
            layout.stock().apply(pose);
            if (!scene.flights().isEmpty()) {
                var flight = scene.flights().get(0);
                if (flight.kind() == CardFlight.FlightKind.DRAW) {
                    float t = flight.progress();
                    if (piles.discardSize() == 0 && flight.slot() == 0 && t < .6f) {
                        pose.translate(0, 0, .04 * Math.sin(t * Math.PI / .6f));
                    } else if (flight.total() >= 5) {
                        pose.translate(.013 * Math.sin(Math.PI * (t * 5 + flight.index())), 0, 0);
                    }
                }
            }
            drawBody(piles.stockSize(), null, false, pose, buffers, light, overlay);
            pose.popPose();
        }
        if (piles.discardSize() > 0) {
            pose.pushPose();
            layout.discard().apply(pose);
            scene.recycleStack().ifPresent(stack -> {
                float t = Math.max(0, Math.min(1, (stack.progress() - .21f) / .18f));
                pose.translate(0, 0, (PileProfile.of(stack.count()).height() + .001) * (1 - t * t * (3 - 2 * t)));
            });
            float press = impact.press();
            pose.scale(1, 1, 1 - press * .09f);
            drawBody(piles.discardSize(), piles, false, pose, buffers, light, overlay);
            if (press != 0) {
                for (int i = 1; i <= Math.min(2, piles.discardSize() - 1); i++) {
                    pose.pushPose();
                    pose.translate(press * (i == 1 ? .027 : -.021), -.018 * press,
                            PileProfile.of(piles.discardSize()).height() - i * .005);
                    pose.scale(1, 1, .31f);
                    drawBody(1, null, false, pose, buffers, light, overlay);
                    pose.popPose();
                }
            }
            pose.popPose();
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
                // 只用封闭的牌背小叠表现散开，不采样或推断回收后的牌序。
                int parts = Math.min(5, stack.count());
                float slice = PileProfile.of(stack.count()).height() / parts;
                double fan = Math.sin(Math.PI * Math.max(0, stack.progress() - .27) / .73);
                for (int i = 0; i < parts; i++) {
                    double offset = (i - (parts - 1) * .5) * fan;
                    pose.pushPose();
                    pose.translate(offset * .061, offset * offset * .009, i * slice + offset * .028);
                    pose.mulPose(Axis.ZP.rotationDegrees((float) (offset * 9)));
                    pose.scale(1, 1, slice / PileProfile.of(1).height());
                    drawBody(1, null, false, pose, buffers, light, overlay);
                    pose.popPose();
                }
            } finally {
                pose.popPose();
            }
        });
    }

    void drawFlights(TabletopLayout layout, TabletopScene scene, boolean wheelVisible,
                     @Nullable LocalThrow local, BlockPos center, boolean decorate, PoseStack pose,
                     MultiBufferSource buffers, int light, int overlay) {
        for (var flight : scene.flights()) {
            if (local != null && local.inOverlay(flight)) continue;
            var origin = local == null ? null : local.origin(flight);
            var release = origin == null ? null : local.release(origin, center);
            if (flight.face().isPresent()) {
                if (decorate) FlightEffects.trail(layout, flight, release, pose, buffers, light, overlay);
                shadow(layout, flight.pileSize() - 1, flight.progress(), pose, buffers, light, overlay);
            }
            pose.pushPose();
            try {
                flight.apply(layout, pose, wheelVisible, release);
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
        float strength = t < .8f ? (t - .54f) / .26f : 1 - CardMotion.bounce(t) * 40;
        pose.pushPose();
        layout.discard().apply(pose);
        pose.translate(.006, -.008, PileProfile.of(below).height() + .001);
        float spread = 1 + (1 - strength) * .24f;
        pose.scale(spread, spread, 1);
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
