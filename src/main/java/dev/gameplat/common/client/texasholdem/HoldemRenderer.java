package dev.gameplat.common.client.texasholdem;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.gameplat.common.world.table.TableBlock;
import dev.gameplat.common.world.table.TableBlockEntity;
import dev.gameplat.common.world.table.layout.TableLayouts;
import dev.gameplat.engine.games.texasholdem.TexasHoldem;
import dev.gameplat.forge.GamePlat;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;

/** 世界桌面只取附近的公开快照。背面没有任何按真实底牌选取材质的路径。 */
public final class HoldemRenderer implements BlockEntityRenderer<TableBlockEntity> {
    public HoldemRenderer(BlockEntityRendererProvider.Context context) {}

    static ResourceLocation texture(String card) {
        return ResourceLocation.tryBuild(GamePlat.MOD_ID, "textures/gui/doudizhu/cards/" + card + ".png");
    }

    @Override
    public void render(TableBlockEntity table, float partialTick, PoseStack pose, MultiBufferSource buffers,
                       int light, int overlay) {
        var level = table.getLevel();
        if (level == null || table.isRemoved() || !TexasHoldem.GAME.equals(table.game())) return;
        var state = HoldemClient.publicAt(level.dimension().location(), table.getBlockPos()).orElse(null);
        if (state == null) return;
        var slots = TableLayouts.forGame(TexasHoldem.GAME);
        var front = table.getBlockState().getValue(TableBlock.FACING);
        pose.pushPose();
        pose.translate(.5, 1.005, .5);
        pose.mulPose(Axis.YP.rotationDegrees(180 - front.toYRot()));
        var board = state.view().board();
        for (int i = 0; i < board.size(); i++) {
            card(pose, buffers, light, overlay, board.get(i).id(), (i - 2) * .32, .28f);
        }
        for (var row : state.view().seats()) {
            if (row.folded()) continue;
            var pos = slots.slot(Direction.NORTH, row.chairIndex()).offset();
            int x = pos.getX(), z = pos.getZ();
            pose.pushPose();
            pose.translate(Integer.signum(x) * (z == 0 ? 1.96 : 1.26), 0,
                    Integer.signum(z) * (x == 0 ? 1.06 : .76));
            pose.mulPose(Axis.YP.rotation((float) Math.atan2(x, z)));
            card(pose, buffers, light, overlay, "back", -.115, .21f);
            card(pose, buffers, light, overlay, "back", .115, .21f);
            pose.popPose();
        }
        pose.popPose();
    }

    private static void card(PoseStack pose, MultiBufferSource buffers, int light, int overlay, String id,
                             double offset, float width) {
        pose.pushPose();
        pose.translate(offset, 0, 0);
        pose.mulPose(Axis.XP.rotationDegrees(-90));
        var frame = pose.last();
        var out = buffers.getBuffer(RenderType.entityCutout(texture(id)));
        for (int i = 0; i < 4; i++) {
            boolean right = i == 1 || i == 2, top = i >= 2;
            out.vertex(frame.pose(), width * (right ? .5f : -.5f), width * (top ? .75f : -.75f), 0)
                    .color(0xFFFFFFFF).uv(right ? 1 : 0, top ? 0 : 1).overlayCoords(overlay).uv2(light)
                    .normal(frame.normal(), 0, 0, 1).endVertex();
        }
        pose.popPose();
    }
}
