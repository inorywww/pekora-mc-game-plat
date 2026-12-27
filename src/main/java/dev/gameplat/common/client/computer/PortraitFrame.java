package dev.gameplat.common.client.computer;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.lwjgl.opengl.GL11;

/** 房间和结算面板有自己的缩放和位移，裁剪框则使用屏幕 GUI 坐标。 */
public final class PortraitFrame {
    private PortraitFrame() {}

    record Clip(int left, int top, int right, int bottom) {}

    static Clip clip(Matrix4f matrix, int x, int y, int size) {
        var start = matrix.transformPosition(new Vector3f(x, y, 0));
        var end = matrix.transformPosition(new Vector3f(x + size, y + size, 0));
        return new Clip(Math.round(start.x), Math.round(start.y), Math.round(end.x), Math.round(end.y));
    }

    static void position(PoseStack pose, int x, int y, int size) {
        // 常规头部宽高各半格，原点在下缘。留出上方发饰空间，朝向 -Z 的正面靠近镜头。
        pose.translate(x + size * 0.5f, y + size * 0.90f, size);
        float scale = size * 1.5f;
        pose.mulPoseMatrix(new Matrix4f().scaling(scale, scale, -scale));
        // 面板只放大屏幕平面，头像的受光方向和亮度不随窗口尺寸变化。
        pose.last().normal().identity().scale(1, 1, -1);
    }

    public static void draw(GuiGraphics g, int x, int y, int size, Runnable render) {
        var pose = g.pose();
        var clip = clip(pose.last().pose(), x, y, size);
        g.fill(x, y, x + size, y + size, 0xFF80485E);
        g.flush();
        g.enableScissor(clip.left(), clip.top(), clip.right(), clip.bottom());
        pose.pushPose();
        try {
            position(pose, x, y, size);
            render.run();
            g.flush();
            // 必须在头像裁剪仍生效时仅清框内深度，否则突出的发饰会挡住后绘的余牌角标与跳过印记。
            RenderSystem.clear(GL11.GL_DEPTH_BUFFER_BIT, Minecraft.ON_OSX);
        } finally {
            pose.popPose();
            g.disableScissor();
        }
    }
}
