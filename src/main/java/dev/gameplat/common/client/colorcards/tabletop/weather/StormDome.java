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
        // 地平线有一条冷色雾带，向上逐渐过渡到蓝紫云顶。相邻侧面的端点颜色共用。
        int low = color(k, 72, 84, 136, .86f);
        int horizon = color(k, 95, 107, 162, .87f);
        int middle = color(k, 66, 71, 132, .93f);
        int top = color(k, 48, 45, 92, .96f);
        for (int i = 0; i < 4; i++) {
            int x = (i == 0 || i == 3) ? 19 : -19;
            int z = i < 2 ? 19 : -19;
            band(out, pose, x, z, -14, -.8f, low, horizon);
            band(out, pose, x, z, -.8f, 4, horizon, middle);
            band(out, pose, x, z, 4, 16, middle, top);
        }
        tile(out, pose, 0, 16, 0, 19, 19, top);
        for (int i = 1; i < 28; i += 2) bank(out, pose, sky, i);
        for (int i = 0; i < 28; i += 2) bank(out, pose, sky, i);
    }

    private static void band(VertexConsumer out, Matrix4f pose, int x, int z, float y, float h, int low, int high) {
        point(out, pose, x, y, z, low);
        point(out, pose, -z, y, x, low);
        point(out, pose, -z, h, x, high);
        point(out, pose, x, h, z, high);
    }

    private static void bank(VertexConsumer out, Matrix4f pose, StormSky sky, int i) {
        // 两层云有不同的收拢速度。只使用本桌公开蓄电量，暂停和退席不残留旋转角。
        boolean near = i % 2 == 0;
        float k = sky.intensity(), gather = sky.gather();
        double a = i * Math.PI / 14 + gather * (near ? .26 : .09);
        float radius = near ? 14 - 7 * gather : 16 - 3 * gather;
        float x = (float) Math.cos(a) * radius;
        float z = (float) Math.sin(a) * radius;
        float y = (near ? 3.1f : 1.45f) + (i * 7 % 5) * .39f;
        float w = 2.25f + (i % 3) * .41f;
        float d = 1.45f + (i % 4) * .32f;
        float shift = (i % 3 - 1) * .65f;
        // 远层偏蓝，近层的云腹压暗，仅在接近揭晓时露出一线银边。
        int body = near ? color(k, 43, 43, 81, .62f) : color(k, 65, 66, 107, .52f);
        int belly = color(k, 40, 38, 69, .50f);
        int rim = color(k, 159, 171, 235, .07f + gather * .19f);
        tile(out, pose, x + shift, y + .60f, z, .66f * w, 1.26f * d, body);
        tile(out, pose, x, y, z, w, d, body);
        tile(out, pose, x - shift, y - .16f, z, .76f * w, .68f * d, belly);
        float lip = (i < 14 ? -.65f : .65f) * d;
        tile(out, pose, x - shift, y - .17f, z + lip, .69f * w, .075f, rim);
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
