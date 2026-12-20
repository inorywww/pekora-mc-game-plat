package dev.gameplat.common.client.colorcards.tabletop;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.gameplat.common.client.ClientTabletops;
import dev.gameplat.common.client.colorcards.CardFaceRenderer;
import dev.gameplat.common.client.colorcards.CardTextures;
import dev.gameplat.common.world.table.TableBlock;
import dev.gameplat.common.world.table.TableBlockEntity;
import dev.gameplat.engine.games.colorcards.PublicPiles;
import dev.gameplat.engine.games.colorcards.card.Card;
import dev.gameplat.engine.games.colorcards.card.CardColor;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;

import javax.annotation.Nullable;

/** 只从公共桌面读取顶牌，摸牌堆永远只走牌背绘制。 */
public final class TabletopRenderer implements BlockEntityRenderer<TableBlockEntity> {
    private final Font font;

    public TabletopRenderer(BlockEntityRendererProvider.Context context) {
        font = context.getFont();
    }

    @Override
    public void render(TableBlockEntity table, float partialTick, PoseStack pose, MultiBufferSource buffers,
                       int light, int overlay) {
        var level = table.getLevel();
        if (level == null || table.isRemoved()) return;
        var cached = ClientTabletops.sceneAt(level.dimension().location(), table.getBlockPos());
        if (cached.isEmpty()) return;

        var layout = TabletopLayout.forFacing(table.getBlockState().getValue(TableBlock.FACING));
        var scene = cached.get();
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
        drawHands(layout, scene, pose, buffers, light, overlay);
        scene.drawNotice().ifPresent(notice -> drawNotice(layout, notice, pose, buffers, light));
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

    private void drawHands(TabletopLayout layout, TabletopScene scene, PoseStack pose,
                           MultiBufferSource buffers, int light, int overlay) {
        var player = Minecraft.getInstance().player;
        if (player == null) return;
        var viewer = player.getUUID();
        var back = CardTextures.resolveBack();
        for (var hand : scene.hands()) {
            var anchor = layout.hand(hand.chairIndex());
            for (var placement : scene.stationary(hand, viewer)) {
                pose.pushPose();
                try {
                    placement.apply(pose, anchor);
                    ThinCardModel.drawHandBack(pose, image -> buffers.getBuffer(RenderType.entityCutout(image)),
                            light, overlay, back);
                } finally {
                    pose.popPose();
                }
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
