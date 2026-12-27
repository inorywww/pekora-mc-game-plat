package dev.gameplat.common.client.effect;

import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.renderer.ShaderInstance;
import org.joml.Matrix4f;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL13;
import org.lwjgl.opengl.GL14;

/** 光影合成结束后复用主目标的场景深度。只在确实要补画效果时保存状态。 */
public final class WorldEffectState implements AutoCloseable {
    private final Matrix4f projection = new Matrix4f(RenderSystem.getProjectionMatrix());
    private final ShaderInstance shader = RenderSystem.getShader();
    private final int texture = RenderSystem.getShaderTexture(0);
    private final int activeUnit = GL11.glGetInteger(GL13.GL_ACTIVE_TEXTURE);
    private final int boundTexture;
    private final float[] tint = RenderSystem.getShaderColor().clone();
    private final boolean blend = GL11.glIsEnabled(GL11.GL_BLEND);
    private final int src = GL11.glGetInteger(GL14.GL_BLEND_SRC_RGB);
    private final int dst = GL11.glGetInteger(GL14.GL_BLEND_DST_RGB);
    private final int srcAlpha = GL11.glGetInteger(GL14.GL_BLEND_SRC_ALPHA);
    private final int dstAlpha = GL11.glGetInteger(GL14.GL_BLEND_DST_ALPHA);
    private final boolean cull = GL11.glIsEnabled(GL11.GL_CULL_FACE);
    private final boolean depth = GL11.glIsEnabled(GL11.GL_DEPTH_TEST);
    private final boolean write = GL11.glGetBoolean(GL11.GL_DEPTH_WRITEMASK);
    private final int function = GL11.glGetInteger(GL11.GL_DEPTH_FUNC);
    private final double[] range = new double[2];

    public WorldEffectState(Matrix4f sceneProjection) {
        // 光影管线结束时，采样器记录的贴图不一定仍绑定在纹理单元上。
        RenderSystem.activeTexture(GL13.GL_TEXTURE0);
        boundTexture = GL11.glGetInteger(GL11.GL_TEXTURE_BINDING_2D);
        RenderSystem.setProjectionMatrix(sceneProjection, RenderSystem.getVertexSorting());
        var model = RenderSystem.getModelViewStack();
        model.pushPose();
        model.setIdentity();
        RenderSystem.applyModelViewMatrix();
        GL11.glGetDoublev(GL11.GL_DEPTH_RANGE, range);
        RenderSystem.setShaderColor(1, 1, 1, 1);
        RenderSystem.enableDepthTest();
        RenderSystem.depthFunc(GL11.GL_LEQUAL);
        RenderSystem.depthMask(false);
        RenderSystem.disableCull();
        RenderSystem.enableBlend();
        // 光影的雨雪合成会单独修改颜色附件的混合因子。先同步缓存，防止默认混合被跳过。
        RenderSystem.blendFuncSeparate(src, dst, srcAlpha, dstAlpha);
        RenderSystem.defaultBlendFunc();
    }

    /** 远云只覆盖未写入地形深度的像素，避免把近处的方块和角色一起盖住。 */
    public void sky() {
        GL11.glDepthRange(range[1], range[1]);
    }

    public void world() {
        GL11.glDepthRange(range[0], range[1]);
    }

    @Override
    public void close() {
        RenderSystem.getModelViewStack().popPose();
        RenderSystem.applyModelViewMatrix();
        RenderSystem.setProjectionMatrix(projection, RenderSystem.getVertexSorting());
        world();
        RenderSystem.depthFunc(function);
        RenderSystem.depthMask(write);
        if (!depth) RenderSystem.disableDepthTest();
        if (cull) RenderSystem.enableCull();
        RenderSystem.blendFuncSeparate(src, dst, srcAlpha, dstAlpha);
        if (!blend) RenderSystem.disableBlend();
        RenderSystem.setShaderColor(tint[0], tint[1], tint[2], tint[3]);
        RenderSystem.setShaderTexture(0, texture);
        RenderSystem.setShader(() -> shader);
        RenderSystem.activeTexture(GL13.GL_TEXTURE0);
        // Oculus 的采样器回调会直接绑定贴图，先让原版绑定缓存与它一致。
        RenderSystem.bindTexture(texture);
        RenderSystem.bindTexture(boundTexture);
        RenderSystem.activeTexture(activeUnit);
    }
}
