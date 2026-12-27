package dev.gameplat.common.client.colorcards.tabletop.lightning;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** 白底无剔除材质，每个面只提交一次。电弧的宽度朝向镜头，侧看也不会变成一条线。 */
final class StormMesh {
    private final PoseStack.Pose pose;
    private final Matrix4f transform;
    private final VertexConsumer out;
    private final int overlay;
    private final Vec3 right, near;

    StormMesh(PoseStack.Pose pose, VertexConsumer out, Quaternionf camera, int overlay) {
        this.pose = pose;
        transform = pose.pose();
        this.out = out;
        this.overlay = overlay;
        right = rotate(camera, -1, 0, 0);
        near = rotate(camera, 0, 0, -1);
    }

    private StormMesh(StormMesh parent, Matrix4f transform) {
        this.transform = transform;
        pose = parent.pose;
        out = parent.out;
        overlay = parent.overlay;
        right = parent.right;
        near = parent.near;
    }

    /** 给预计算的表面单独变换，不修改共享栈。俯视时正转角从 X 转向 Z。 */
    StormMesh local(Vec3 center, double yaw, double width, double height, Vec3 tail) {
        var matrix = new Matrix4f().translate((float) center.x, (float) center.y, (float) center.z)
                .rotateY(-(float) yaw).scale((float) width, (float) height, (float) width);
        matrix.m10((float) tail.x).m12((float) tail.z);
        return new StormMesh(this, matrix.mulLocal(transform));
    }

    private static Vec3 rotate(Quaternionf camera, int x, int y, int z) {
        var v = camera.transform(new Vector3f(x, y, z));
        return new Vec3(v.x, v.y, v.z);
    }

    Vec3 right() { return right; }
    Vec3 near() { return near; }

    void arc(Vec3 a, Vec3 b, double width, int rgb, double alpha) {
        if (width < .001 || alpha < .005) return;
        var side = normal(a, b);
        var arc = new Arc(a, b, side.scale(width), side.scale(width), rgb, alpha);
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
                        0xEBF2FF, 0xBCD0ED, alpha * .54, alpha * .22);
                mesh.gradient(x, y, b.add(end.scale(sign)), a.add(base.scale(sign)),
                        0xBCD0ED, 0x97B4CE, alpha * .22, 0);
            }
        }
    }

    /** AB 是亮边，CD 是外缘，由顶点插值产生连续的颜色与透明度变化。 */
    void gradient(Vec3 a, Vec3 b, Vec3 c, Vec3 d, int inner, int outer, double innerAlpha, double outerAlpha) {
        if (Math.max(innerAlpha, outerAlpha) < .005) return;
        int start = argb(inner, innerAlpha);
        int end = argb(outer, outerAlpha);
        vertex(a, start);
        vertex(b, start);
        vertex(c, end);
        vertex(d, end);
    }

    private static int argb(int rgb, double alpha) {
        return ((int) (255 * Math.max(0, Math.min(1, alpha))) << 24) | rgb;
    }

    void face(Vec3 a, Vec3 b, Vec3 c, Vec3 d, int rgb, double alpha) {
        if (alpha < .005) return;
        int argb = argb(rgb, alpha);
        vertex(a, argb);
        vertex(b, argb);
        vertex(c, argb);
        vertex(d, argb);
    }

    private void vertex(Vec3 v, int argb) {
        out.vertex(transform, (float) v.x, (float) v.y, (float) v.z).color(argb)
                .uv(.5f, .5f).overlayCoords(overlay).uv2(LightTexture.FULL_BRIGHT).normal(pose.normal(), 0, 1, 0).endVertex();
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
