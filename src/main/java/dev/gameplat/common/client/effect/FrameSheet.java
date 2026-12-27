package dev.gameplat.common.client.effect;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.resources.ResourceLocation;

/** 一行一段动作、每格一帧。直接采样调用者的进度，多个实例共用贴图但不共用播放时钟。 */
public record FrameSheet(ResourceLocation texture, int columns, int rows, int cellSize) {
    public FrameSheet {
        if (texture == null || columns < 1 || rows < 1 || cellSize < 2) {
            throw new IllegalArgumentException("Invalid sprite sheet");
        }
    }

    public static FrameSheet grid(ResourceLocation texture, int columns, int rows, int width, int height) {
        if (columns < 1 || rows < 1 || width % columns != 0 || height % rows != 0
                || width / columns != height / rows) throw new IllegalArgumentException("Expected square cells");
        return new FrameSheet(texture, columns, rows, width / columns);
    }

    public int column(float progress) {
        return Math.min(columns - 1, Math.max(0, (int) (progress * columns)));
    }

    /** 以局部原点为中心绘制 XY 平面，调用者使用双面材质。向内收半个像素，避免边缘串帧。 */
    public void draw(PoseStack.Pose pose, VertexConsumer out, int overlay, int row, float progress,
                     float width, float height, int argb) {
        if (row < 0 || row >= rows) throw new IllegalArgumentException("Row outside sprite sheet");
        if (width <= 0 || height <= 0 || (argb >>> 24) == 0) return;
        int column = column(progress);
        float margin = .5f / cellSize;
        float left = (column + margin) / columns, right = (column + 1 - margin) / columns;
        float top = (row + margin) / rows, bottom = (row + 1 - margin) / rows;
        float x = width * .5f, y = height * .5f;
        point(pose, out, overlay, argb, -x, -y, left, bottom);
        point(pose, out, overlay, argb, x, -y, right, bottom);
        point(pose, out, overlay, argb, x, y, right, top);
        point(pose, out, overlay, argb, -x, y, left, top);
    }

    private static void point(PoseStack.Pose pose, VertexConsumer out, int overlay, int color,
                              float x, float y, float u, float v) {
        out.vertex(pose.pose(), x, y, 0).color(color).uv(u, v).overlayCoords(overlay)
                .uv2(LightTexture.FULL_BRIGHT).normal(0, 1, 0).endVertex();
    }
}
