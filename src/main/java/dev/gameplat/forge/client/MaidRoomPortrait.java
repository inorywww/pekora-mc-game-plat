package dev.gameplat.forge.client;

import com.github.tartaricacid.simplebedrockmodel.client.bedrock.model.BedrockPart;
import com.github.tartaricacid.touhoulittlemaid.client.resource.models.MaidModels;
import com.github.tartaricacid.touhoulittlemaid.entity.passive.EntityMaid;
import dev.gameplat.common.client.computer.MaidPortrait;
import dev.gameplat.common.client.computer.PortraitFrame;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.texture.MissingTextureAtlasSprite;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.client.ForgeRenderTypes;

import java.util.UUID;

/** 只从客户端已经加载的桌旁实体取外观，不按显示名猜测皮肤。 */
final class MaidRoomPortrait {
    private MaidRoomPortrait() {}

    static void install() {
        MaidPortrait.install(MaidRoomPortrait::draw);
    }

    private static boolean draw(GuiGraphics g, BlockPos center, UUID id, int x, int y, int size) {
        var client = Minecraft.getInstance();
        var level = client.level;
        if (level == null) return false;
        var nearby = level.getEntitiesOfClass(EntityMaid.class, new AABB(center).inflate(3),
                maid -> id.equals(maid.getUUID()));
        if (nearby.isEmpty() || nearby.get(0).isYsmModel()) return false;

        String modelId = nearby.get(0).getModelId();
        var models = MaidModels.getInstance();
        var info = models.getInfo(modelId).orElse(null);
        var model = models.getModel(modelId).orElse(null);
        if (info == null || info.isGeckoModel() || info.getTexture() == null
                || model == null || !model.hasHead()) return false;
        if (client.getTextureManager().getTexture(info.getTexture(), null) == MissingTextureAtlasSprite.getTexture()) {
            return false;
        }
        var portrait = copyHead(model.getHead());
        if (portrait.cubes.isEmpty() && portrait.children.isEmpty()) return false;
        // 小头像沿用贴图原色，避免世界模型的侧向光把深色头发和眼睛压成一片。
        var layer = ForgeRenderTypes.getUnlitTranslucent(info.getTexture());
        PortraitFrame.draw(g, x, y, size, () -> portrait.render(g.pose(), g.bufferSource().getBuffer(layer),
                LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY));
        return true;
    }

    private static BedrockPart copyHead(BedrockPart head) {
        // 模型由同皮肤实体共享。只复制头部的几何引用，不改共享根节点的朝向、位置和动画。
        var portrait = new BedrockPart();
        portrait.cubes.addAll(head.cubes);
        portrait.children.addAll(head.children);
        return portrait;
    }
}
