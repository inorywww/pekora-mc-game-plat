package dev.gameplat.common.client.effect;

import com.mojang.blaze3d.shaders.Uniform;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.resources.ResourceLocation;
import org.lwjgl.opengl.GL20;
import org.lwjgl.opengl.GL31;

import javax.annotation.Nullable;

/** POSITION_TEX_COLOR 的可选流动材质。生命周期由渲染器管理，缺少程序时复用同一批顶点和贴图。 */
public final class FlowMaterial {
    @Nullable private static ShaderInstance active;

    private FlowMaterial() {}

    /** 仅在重载时比对资源包 JSON 分配的缓冲区和实际链接的 GLSL 变量，防止首次传参越界。 */
    public static boolean compatible(ShaderInstance shader) {
        int id = shader.getId();
        return matches(id, shader.getUniform("Flow"), Uniform.UT_FLOAT3, 3, GL20.GL_FLOAT_VEC3)
                && matches(id, shader.MODEL_VIEW_MATRIX, Uniform.UT_MAT4, 16, GL20.GL_FLOAT_MAT4)
                && matches(id, shader.PROJECTION_MATRIX, Uniform.UT_MAT4, 16, GL20.GL_FLOAT_MAT4)
                && matches(id, shader.COLOR_MODULATOR, Uniform.UT_FLOAT4, 4, GL20.GL_FLOAT_VEC4);
    }

    private static boolean matches(int id, @Nullable Uniform uniform, int type, int count, int glType) {
        if (uniform == null || uniform.getType() != type || uniform.getCount() != count) return false;
        int index = GL31.glGetUniformIndices(id, uniform.getName());
        return index != GL31.GL_INVALID_INDEX && GL31.glGetActiveUniformsi(id, index, GL31.GL_UNIFORM_TYPE) == glType;
    }

    public static void install(@Nullable ShaderInstance shader) {
        active = shader;
    }

    public static boolean available() {
        return active != null;
    }

    /** 动画相位由效果自己提供。扭曲以 UV 为单位，辉光只影响当前贴图的亮部。 */
    public static void bind(ResourceLocation texture, boolean enhanced, float phase, float warp, float glow) {
        var shader = active;
        if (enhanced && shader != null) {
            shader.safeGetUniform("Flow").set(phase, warp, glow);
            RenderSystem.setShader(() -> shader);
        } else {
            RenderSystem.setShader(GameRenderer::getPositionTexColorShader);
        }
        RenderSystem.setShaderTexture(0, texture);
    }
}
