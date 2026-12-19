package dev.gameplat.common.client.colorcards.tabletop;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.gameplat.common.client.ClientTabletops;
import dev.gameplat.common.client.colorcards.CardFaceRenderer;
import dev.gameplat.common.client.colorcards.CardTextures;
import dev.gameplat.common.world.table.TableBlock;
import dev.gameplat.common.world.table.TableBlockEntity;
import dev.gameplat.engine.games.colorcards.PublicPiles;
import dev.gameplat.engine.games.colorcards.card.Card;
import dev.gameplat.engine.games.colorcards.card.CardColor;
import net.minecraft.ChatFormatting;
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
        var cached = ClientTabletops.at(level.dimension().location(), table.getBlockPos());
        if (cached.isEmpty()) return;

        var layout = TabletopLayout.forFacing(table.getBlockState().getValue(TableBlock.FACING));
        var piles = cached.get().piles();
        if (piles.stockSize() > 0) {
            draw(layout.stock(), piles.stockSize(), null, pose, buffers, light, overlay);
        }
        if (piles.discardSize() > 0) {
            draw(layout.discard(), piles.discardSize(), textureCard(piles), pose, buffers, light, overlay);
        }
    }

    // 副本号仅满足共用贴图接口，不能从公共视图推断真实副本。无色特殊牌仍按原牌种查图。
    static Card textureCard(PublicPiles piles) {
        var color = switch (piles.kind()) {
            case WILD, WILD_DRAW_FOUR, SHIELD, LIGHTNING -> CardColor.NONE;
            default -> piles.faceColor();
        };
        return new Card(color, piles.kind(), piles.number(), 1);
    }

    private void draw(TabletopLayout.Anchor anchor, int count, @Nullable Card face,
                      PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        var profile = PileProfile.of(count);
        var texture = face == null ? CardTextures.resolveBack() : CardTextures.resolveFace(face);
        var base = anchor.base();
        pose.pushPose();
        try {
            pose.translate(base.x, base.y, base.z);
            // 模型局部 +Y 为牌头，+Z 为牌面法线。先平放，再绕桌面竖轴转向正面座位。
            pose.mulPose(Axis.YP.rotationDegrees(-anchor.outward().toYRot()));
            pose.mulPose(Axis.XP.rotationDegrees(-90));
            int fill = face == null ? 0xFF2A2430 : CardFaceRenderer.fillColor(face.color());
            ThinCardModel.draw(pose, image -> buffers.getBuffer(RenderType.entityCutout(image)),
                    light, overlay, profile, fill, texture);
            if (texture.isEmpty()) {
                var label = face == null ? CardFaceRenderer.backMark() : CardFaceRenderer.centerLabel(face);
                // 旋转后 6 和 9 的字形容易混淆，标出每个方向的数字底边。
                if (face != null && (face.number() == 6 || face.number() == 9)) {
                    label = label.copy().withStyle(ChatFormatting.UNDERLINE);
                }
                pose.translate(0, 0, profile.height());
                ThinCardModel.labels(pose, buffers, light, font, label, face == null ? 0xFFFFDB8D : 0xFFFFFFFF);
            }
        } finally {
            pose.popPose();
        }
    }
}
