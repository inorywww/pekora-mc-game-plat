package dev.gameplat.common.client.colorcards.tabletop.weather;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.renderer.GameRenderer;
import org.joml.Matrix4f;

/** 原版天空之后、地形之前绘制。不写深度，玩家、手牌和桌面不经全屏滤镜。 */
public final class StormDome {
    private StormDome() {}

    public static void draw(PoseStack pose, StormSky sky) {
        if (sky.intensity() <= 0) return;
        var previous = RenderSystem.getShader();
        RenderSystem.setShader(GameRenderer::getPositionColorShader);
        RenderSystem.depthMask(false);
        RenderSystem.disableCull();
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        try {
            var tess = Tesselator.getInstance();
            var data = tess.getBuilder();
            data.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
            build(data, pose.last().pose(), sky);
            tess.end();
        } finally {
            RenderSystem.disableBlend();
            RenderSystem.enableCull();
            RenderSystem.depthMask(true);
            RenderSystem.setShader(() -> previous);
        }
    }

    static void build(VertexConsumer out, Matrix4f pose, StormSky sky) {
        float k = sky.intensity();
        // 渐变延伸到地平线下，低视距时也留在远裁剪面内。远云与视线同心，转头时固定在世界方位。
        int haze = color(k, 91, 106, 149, .87f);
        int high = color(k, 54, 45, 99, .94f);
        for (int i = 0; i < 4; i++) {
            int x = (i == 0 || i == 3) ? 19 : -19;
            int z = i < 2 ? 19 : -19;
            point(out, pose, x, -14, z, haze);
            point(out, pose, -z, -14, x, haze);
            point(out, pose, -z, 16, x, high);
            point(out, pose, x, 16, z, high);
        }
        tile(out, pose, 0, 16, 0, 19, 19, high);
        // 两圈阶梯状低云从远处向天顶收拢，俯角与颜色随公开蓄电进度变化。
        for (int i = 0; i < 28; i++) {
            double a = i * Math.PI / 14;
            float radius = 15 - (i % 2 == 0 ? 8 : 4) * sky.gather();
            float x = (float) Math.cos(a) * radius;
            float z = (float) Math.sin(a) * radius;
            float y = 1.2f + (i * 7 % 5) * .59f;
            int body = color(k, 42 + i % 3 * 8, 37, 71, .50f);
            tile(out, pose, x, y, z, 2.9f, 1.6f, body);
            tile(out, pose, x + .7f, y + .23f, z, 1.4f, 2.6f, body);
            tile(out, pose, x, y - .08f, z, 1.8f, .9f, color(k, 125, 116, 169, .16f));
        }
    }

    private static int color(float k, int red, int green, int blue, float alpha) {
        return Math.round(k * alpha * 255) << 24 | (red - Math.round(k * 22)) << 16
                | (green - Math.round(k * 30)) << 8 | (blue - Math.round(k * 37));
    }

    private static void tile(VertexConsumer out, Matrix4f pose, float x, float y, float z,
                             float w, float d, int color) {
        point(out, pose, x - w, y, z - d, color);
        point(out, pose, x + w, y, z - d, color);
        point(out, pose, x + w, y, z + d, color);
        point(out, pose, x - w, y, z + d, color);
    }

    private static void point(VertexConsumer out, Matrix4f pose, float x, float y, float z, int color) {
        out.vertex(pose, x, y, z).color(color).endVertex();
    }
}
