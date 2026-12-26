package dev.gameplat.common.client.computer;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.gameplat.common.world.table.TableBlockEntity;
import dev.gameplat.common.world.table.TableSeats;
import dev.gameplat.engine.control.ComputerAppearance;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;

import java.util.EnumMap;

/** 与桌面共用方块实体渲染周期。资源重载时重新烘焙，模型不持有世界或实体。 */
public final class ComputerRenderer {
    private final EnumMap<ComputerAppearance, ComputerModel> models = new EnumMap<>(ComputerAppearance.class);

    public ComputerRenderer(BlockEntityRendererProvider.Context context) {
        for (var appearance : ComputerAppearance.values()) {
            models.put(appearance, ComputerModel.bake(appearance, context::bakeLayer));
        }
    }

    public void render(TableBlockEntity table, float partialTick, PoseStack pose, MultiBufferSource buffers) {
        var level = table.getLevel();
        var chairs = table.computerChairs();
        if (level == null || table.isRemoved() || chairs.isEmpty()) return;
        var center = table.getBlockPos();
        // 按实椅求世界朝向。拆椅或相邻区块还未载入时，不把外观悬在空中。
        for (var seat : TableSeats.at(level, center)) {
            var model = models.get(chairs.get(seat.index()));
            if (model == null) continue;
            int light = LevelRenderer.getLightColor(level, seat.chair().above());
            pose.pushPose();
            model.place(pose, center, seat, level.getGameTime(), partialTick);
            for (var texture : model.textures()) {
                var vertices = buffers.getBuffer(RenderType.entityCutoutNoCull(texture));
                model.root().render(pose, vertices, light, OverlayTexture.NO_OVERLAY);
            }
            pose.popPose();
        }
    }
}
