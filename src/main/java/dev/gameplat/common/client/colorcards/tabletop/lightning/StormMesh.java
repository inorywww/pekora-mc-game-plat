package dev.gameplat.common.client.colorcards.tabletop.lightning;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** 白底无剔除材质，每个面只提交一次。电弧的宽度朝向镜头，侧看也不会变成一条线。 */
final class StormMesh {
    private final PoseStack.Pose pose;
    private final VertexConsumer out;
    private final int light;
    private final int overlay;
    private final Vec3 right, down, near;

    StormMesh(PoseStack.Pose pose, VertexConsumer out, Quaternionf camera, int light, int overlay) {
        this.pose = pose;
        this.out = out;
        this.light = light;
        this.overlay = overlay;
        right = rotate(camera, -1, 0, 0);
        down = rotate(camera, 0, -1, 0);
        near = rotate(camera, 0, 0, -1);
    }

    private static Vec3 rotate(Quaternionf camera, int x, int y, int z) {
        var v = camera.transform(new Vector3f(x, y, z));
        return new Vec3(v.x, v.y, v.z);
    }

    void block(Vec3 base, double w, double h, double d, int rgb, double alpha) {
        // 固定明暗面与高亮云沿，夜晚保留紫黑层次。底面最暗，顶面最亮。
        var a = base.add(-w / 2, 0, -d / 2);
        var b = a.add(w, 0, 0);
        var c = b.add(0, 0, d);
        var e = a.add(0, 0, d);
        var u = a.add(0, h, 0);
        var v = b.add(0, h, 0);
        var s = c.add(0, h, 0);
        var t = e.add(0, h, 0);
        int dark = mix(rgb, 0x120B27, .24);
        face(a, b, c, e, mix(rgb, 0x110D27, .43), alpha);
        face(a, b, v, u, rgb, alpha);
        face(b, c, s, v, dark, alpha);
        face(c, e, t, s, rgb, alpha);
        face(e, a, u, t, dark, alpha);
        face(u, v, s, t, mix(rgb, 0xB3ACD7, .21), alpha);
    }

    void pixel(Vec3 center, double x, double y, double z, double w, double h, int rgb, double alpha) {
        var a = center.add(right.scale(x - w / 2)).add(down.scale(y - h / 2)).add(near.scale(z));
        var b = a.add(right.scale(w));
        var dy = down.scale(h);
        face(a, b, b.add(dy), a.add(dy), rgb, alpha);
    }

    void arc(Vec3 a, Vec3 b, double width, int rgb, double alpha) {
        arc(a, b, width, width, rgb, alpha);
    }

    void arc(Vec3 a, Vec3 b, double width, double tip, int rgb, double alpha) {
        if (width < .001 || alpha < .005) return;
        var side = b.subtract(a).cross(near).normalize();
        if (side.lengthSqr() < .01) side = right;
        var edge = side.scale(width);
        var end = side.scale(tip);
        face(a.add(edge), a.subtract(edge), b.subtract(end), b.add(end), 0x906AFF, alpha * .42);
        var offset = near.scale(.002);
        edge = edge.scale(.43);
        end = end.scale(.43);
        face(a.add(edge).add(offset), a.subtract(edge).add(offset),
                b.subtract(end).add(offset), b.add(end).add(offset), rgb, alpha);
    }

    void shadow(Vec3 a, Vec3 b, Vec3 c, Vec3 d, double alpha) {
        quad(a, b, c, d, 0x21183C, alpha, light);
    }

    void face(Vec3 a, Vec3 b, Vec3 c, Vec3 d, int rgb, double alpha) {
        quad(a, b, c, d, rgb, alpha, LightTexture.FULL_BRIGHT);
    }

    private void quad(Vec3 a, Vec3 b, Vec3 c, Vec3 d, int rgb, double alpha, int uv) {
        if (alpha < .005) return;
        int argb = ((int) (255 * Math.min(1, alpha)) << 24) | rgb;
        vertex(a, argb, uv);
        vertex(b, argb, uv);
        vertex(c, argb, uv);
        vertex(d, argb, uv);
    }

    private void vertex(Vec3 v, int argb, int uv) {
        out.vertex(pose.pose(), (float) v.x, (float) v.y, (float) v.z).color(argb)
                .uv(.5f, .5f).overlayCoords(overlay).uv2(uv).normal(pose.normal(), 0, 1, 0).endVertex();
    }

    static int mix(int a, int b, double t) {
        int result = 0;
        for (int shift = 0; shift <= 16; shift += 8) {
            int lo = (a >> shift) & 255;
            int hi = (b >> shift) & 255;
            result |= (lo + (int) ((hi - lo) * t)) << shift;
        }
        return result;
    }
}
