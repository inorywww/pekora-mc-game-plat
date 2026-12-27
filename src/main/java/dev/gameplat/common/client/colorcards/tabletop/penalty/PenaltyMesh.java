package dev.gameplat.common.client.colorcards.tabletop.penalty;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.gameplat.engine.games.colorcards.card.CardColor;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix3f;

import javax.annotation.Nullable;

/** 普通惩罚模型的单层面片。所有尺寸均按格，层间错开深度，整件模型统一淡出。 */
record PenaltyMesh(PoseStack pose, VertexConsumer out, int light, int overlay, float opacity,
                   @Nullable Matrix3f labelNormal) {
    static final int INK = 0x402332;
    static final int CREAM = 0xFFF1CF;
    static final int HONEY = 0xFFCA4B;

    static int edge(CardColor color) {
        return switch (color) {
            case RED -> 0xE93638;
            case YELLOW -> 0xFFBE21;
            case GREEN -> 0x48C452;
            case BLUE -> 0x299EFF;
            case NONE -> 0x91747C;
        };
    }

    PenaltyMesh fade(double alpha) {
        return new PenaltyMesh(pose, out, light, overlay, opacity * (float) Math.max(0, Math.min(1, alpha)), labelNormal);
    }

    PenaltyMesh facingCamera() {
        // 文字朝向镜头时会倒置局部 Y。沿用旋转前的向上法线，防止背光时数字和搭扣一起发黑。
        return new PenaltyMesh(pose, out, LightTexture.FULL_BRIGHT, overlay, opacity, pose.last().normal());
    }

    void xy(double x, double y, double z, double w, double h, int rgb) {
        double l = x - w / 2, r = x + w / 2, t = y - h / 2, b = y + h / 2;
        face(l, t, z, r, t, z, r, b, z, l, b, z, rgb);
    }

    void xz(double x, double y, double z, double w, double d, int rgb) {
        double l = x - w / 2, r = x + w / 2, f = z - d / 2, b = z + d / 2;
        face(l, y, f, r, y, f, r, y, b, l, y, b, rgb);
    }

    void box(double x, double y, double z, double w, double h, double d, int top, int side) {
        double l = x - w / 2, r = x + w / 2, t = y + h / 2, b = y - h / 2;
        double f = z - d / 2, k = z + d / 2;
        xz(x, t, z, w, d, top);
        xz(x, b, z, w, d, side);
        xy(x, y, f, w, h, side);
        xy(x, y, k, w, h, side);
        face(l, t, f, l, b, f, l, b, k, l, t, k, side);
        face(r, t, f, r, b, f, r, b, k, r, t, k, side);
    }

    void quad(Vec3 a, Vec3 b, Vec3 c, Vec3 d, int rgb) {
        face(a.x, a.y, a.z, b.x, b.y, b.z, c.x, c.y, c.z, d.x, d.y, d.z, rgb);
    }

    void face(double ax, double ay, double az, double bx, double by, double bz,
              double cx, double cy, double cz, double dx, double dy, double dz, int rgb) {
        int a = Math.round(opacity * 255);
        if (a <= 4) return;
        int argb = (a << 24) | rgb;
        var frame = pose.last();
        vertex(frame, ax, ay, az, argb);
        vertex(frame, bx, by, bz, argb);
        vertex(frame, cx, cy, cz, argb);
        vertex(frame, dx, dy, dz, argb);
    }

    private void vertex(PoseStack.Pose frame, double x, double y, double z, int color) {
        out.vertex(frame.pose(), (float) x, (float) y, (float) z).color(color)
                .uv(.5f, .5f).overlayCoords(overlay).uv2(light)
                .normal(labelNormal == null ? frame.normal() : labelNormal, 0, 1, 0).endVertex();
    }
}
