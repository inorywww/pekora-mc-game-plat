package dev.gameplat.common.client.colorcards.tabletop.effects;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.world.phys.Vec3;

import static dev.gameplat.common.client.colorcards.tabletop.effects.EffectGeometry.*;

/** 只在桌边绘制短命装饰，不生成实体或向粒子系统注册。 */
final class OrchardDecor {
    private OrchardDecor() {}

    /** 发光的风带、光环和星芒使用平光。仅替换这批顶点的法线和光照，木纹与实体牌仍按原材质受光。 */
    record Glow(VertexConsumer out) implements VertexConsumer {
        @Override public VertexConsumer vertex(double x, double y, double z) { out.vertex(x, y, z); return this; }
        @Override public VertexConsumer color(int r, int g, int b, int a) { out.color(r, g, b, a); return this; }
        @Override public VertexConsumer uv(float u, float v) { out.uv(u, v); return this; }
        @Override public VertexConsumer overlayCoords(int u, int v) { out.overlayCoords(u, v); return this; }
        @Override public VertexConsumer uv2(int u, int v) { out.uv2(LightTexture.FULL_BRIGHT); return this; }
        @Override public VertexConsumer normal(float x, float y, float z) { out.normal(0, 1, 0); return this; }
        @Override public void endVertex() { out.endVertex(); }
        @Override public void defaultColor(int r, int g, int b, int a) { out.defaultColor(r, g, b, a); }
        @Override public void unsetDefaultColor() { out.unsetDefaultColor(); }
    }

    /** 仅叠在桌布上。圆心向外连续衰减，外围透明，避免多层实心圆的硬边。 */
    static void glow(PoseStack.Pose frame, VertexConsumer out, int light, int overlay,
                     Vec3 center, double radius, int argb) {
        if (radius <= 0 || (argb >>> 24) < 4) return;
        int edge = argb & 0xFFFFFF;
        var a = ringPoint(center, radius, 0);
        for (int i = 1; i <= 24; ++i) {
            var b = ringPoint(center, radius, i * Math.PI / 12);
            quad3d(frame, out, light, overlay, center, b, a, center, argb, edge);
            a = b;
        }
    }

    /** 两片交叉的四芒星从四个席位都能看到，端点随透明度收尖。 */
    static void spark(PoseStack.Pose frame, VertexConsumer out, int light, int overlay,
                      Vec3 at, double radius, int argb) {
        if (radius <= 0 || (argb >>> 24) < 4) return;
        var high = at.add(0, radius, 0);
        var low = at.add(0, -radius, 0);
        int tip = (argb & 0xFFFFFF) | (argb >>> 25) << 24;
        for (int i = 0; i < 2; i++) {
            var axis = i == 0 ? new Vec3(radius, 0, 0) : new Vec3(0, 0, radius);
            var half = axis.scale(.15);
            quad3d(frame, out, light, overlay, at.add(half), high, at.subtract(half), low, argb, tip);
            quad3d(frame, out, light, overlay, at.add(0, radius * .15, 0), at.add(axis.scale(.72)),
                    at.add(0, -radius * .15, 0), at.subtract(axis.scale(.72)), argb, tip);
        }
    }

    /** 发光像素的明暗来自图案本身。沿用双面剔除材质，翻转时背面不再变暗。 */
    static void litSprite(PoseStack.Pose frame, VertexConsumer out, int overlay,
                          float x, float y, float right, float top, int argb) {
        for (int side = 0; side < 2; side++) {
            float bottomY = side == 0 ? y : top;
            float topY = side == 0 ? top : y;
            pixel(frame, out, overlay, x, bottomY, argb);
            pixel(frame, out, overlay, right, bottomY, argb);
            pixel(frame, out, overlay, right, topY, argb);
            pixel(frame, out, overlay, x, topY, argb);
        }
    }

    private static void pixel(PoseStack.Pose frame, VertexConsumer out, int overlay, float x, float y, int argb) {
        out.vertex(frame.pose(), x, y, 0).color(argb).uv(.5f, .5f).overlayCoords(overlay)
                .uv2(LightTexture.FULL_BRIGHT).normal(0, 1, 0).endVertex();
    }

    static void leaf(PoseStack.Pose frame, VertexConsumer out, int light, int overlay,
                     Vec3 at, double angle, double size, int color) {
        double x = Math.cos(angle) * size, z = Math.sin(angle) * size;
        var stem = at.add(-x, 0, -z);
        var tip = at.add(x, .025, z);
        var vein = at.add(0, .016, 0);
        var left = at.add(-z * .54, .003, x * .54);
        var right = at.add(z * .54, .003, -x * .54);
        int shade = (color & 0xFF000000) | ((color & 0x00FCFCFC) >>> 2) * 3;
        quad3d(frame, out, light, overlay, stem, left, tip, vein, color, color);
        quad3d(frame, out, light, overlay, stem, vein, tip, right, shade, shade);
    }
}
