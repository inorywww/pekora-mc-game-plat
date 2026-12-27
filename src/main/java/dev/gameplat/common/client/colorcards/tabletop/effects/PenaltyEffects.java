package dev.gameplat.common.client.colorcards.tabletop.effects;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.gameplat.common.client.colorcards.tabletop.penalty.PenaltyModel;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;

/** 牌摞、弹力带和数字共用白底材质。每张薄片只提交一面，由双面材质保证反面可见。 */
public final class PenaltyEffects {
    private PenaltyEffects() {}

    public static PenaltyModel model(PoseStack pose, MultiBufferSource buffers, int light, int overlay, boolean decorate) {
        var camera = Minecraft.getInstance().getEntityRenderDispatcher().cameraOrientation();
        return new PenaltyModel(pose, buffers.getBuffer(RenderType.entityTranslucent(EffectGeometry.WHITE)),
                light, overlay, camera, decorate);
    }
}
