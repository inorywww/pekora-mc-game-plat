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

    Vec3 right() { return right; }
    Vec3 near() { return near; }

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
        var side = normal(a, b);
        var arc = new Arc(a, b, side.scale(width), side.scale(tip), rgb, alpha);
        arc.core(this);
        arc.halo(this);
    }

    Vec3 normal(Vec3 a, Vec3 b) {
        var side = b.subtract(a).cross(near).normalize();
        return side.lengthSqr() < .01 ? right : side;
    }

    // 分叉与主雷交会时共用同一组端点，先绘制所有亮芯，再统一叠加光晕。
    record Arc(Vec3 a, Vec3 b, Vec3 base, Vec3 end, int rgb, double alpha) {
        void core(StormMesh mesh) {
            var u = base.scale(.31);
            var v = end.scale(.31);
            mesh.face(a.add(u), a.subtract(u), b.subtract(v), b.add(v), rgb, alpha);
        }

        void halo(StormMesh mesh) {
            for (int sign = -1; sign <= 1; sign += 2) {
                var x = a.add(base.scale(sign * .58));
                var y = b.add(end.scale(sign * .58));
                mesh.gradient(a.add(base.scale(sign * .31)), b.add(end.scale(sign * .31)), y, x,
                        0xB8EEFF, 0x8078FF, alpha * .94, alpha * .78);
                mesh.gradient(x, y, b.add(end.scale(sign)), a.add(base.scale(sign)),
                        0x8078FF, 0x803FFF, alpha * .78, 0);
            }
        }
    }

    /** AB 是亮边，CD 是外缘，由顶点插值产生连续的颜色与透明度变化。 */
    void gradient(Vec3 a, Vec3 b, Vec3 c, Vec3 d, int inner, int outer, double innerAlpha, double outerAlpha) {
        if (Math.max(innerAlpha, outerAlpha) < .005) return;
        int start = argb(inner, innerAlpha);
        int end = argb(outer, outerAlpha);
        vertex(a, start, LightTexture.FULL_BRIGHT);
        vertex(b, start, LightTexture.FULL_BRIGHT);
        vertex(c, end, LightTexture.FULL_BRIGHT);
        vertex(d, end, LightTexture.FULL_BRIGHT);
    }

    private static int argb(int rgb, double alpha) {
        return ((int) (255 * Math.max(0, Math.min(1, alpha))) << 24) | rgb;
    }

    void shadow(Vec3 a, Vec3 b, Vec3 c, Vec3 d, double alpha) {
        quad(a, b, c, d, 0x21183C, alpha, light);
    }

    void face(Vec3 a, Vec3 b, Vec3 c, Vec3 d, int rgb, double alpha) {
        quad(a, b, c, d, rgb, alpha, LightTexture.FULL_BRIGHT);
    }

    private void quad(Vec3 a, Vec3 b, Vec3 c, Vec3 d, int rgb, double alpha, int uv) {
        if (alpha < .005) return;
        int argb = argb(rgb, alpha);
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
