package dev.gameplat.common.client.colorcards.tabletop.effects;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;

/** 共用半透明几何与原版白底材质。保持顶点在桌心方块 1.75 格上界内，不改变光照。 */
final class EffectGeometry {
    static final ResourceLocation WHITE = ResourceLocation.tryParse("minecraft:textures/block/white_concrete.png");

    private EffectGeometry() {}

    static void drawDisc(PoseStack.Pose frame, VertexConsumer out, int light, int overlay,
                         float radius, int segments, int color) {
        for (int i = 0; i < segments; i++) {
            double a0 = (Math.PI * 2.0 * i) / segments;
            double a1 = (Math.PI * 2.0 * (i + 1)) / segments;
            billboardQuad(frame, out, light, overlay,
                    0, 0,
                    (float) (Math.cos(a0) * radius), (float) (Math.sin(a0) * radius),
                    (float) (Math.cos(a1) * radius), (float) (Math.sin(a1) * radius),
                    0, 0, color);
        }
    }

    static void drawBillboardSegment(PoseStack.Pose frame, VertexConsumer out, int light, int overlay,
                                     float x0, float y0, float x1, float y1, float halfThick, int color) {
        float dx = x1 - x0;
        float dy = y1 - y0;
        float len = (float) Math.hypot(dx, dy);
        if (len < 1e-5f) return;
        float nx = -dy / len * halfThick;
        float ny = dx / len * halfThick;
        billboardQuad(frame, out, light, overlay,
                x0 - nx, y0 - ny,
                x0 + nx, y0 + ny,
                x1 + nx, y1 + ny,
                x1 - nx, y1 - ny,
                color);
    }

    static void drawHorizontalRing(PoseStack.Pose frame, VertexConsumer out, int light, int overlay,
                                   Vec3 center, double innerR, double outerR, int segments, int color) {
        for (int i = 0; i < segments; i++) {
            double a0 = (Math.PI * 2.0 * i) / segments;
            double a1 = (Math.PI * 2.0 * (i + 1)) / segments;
            horizontalSector(frame, out, light, overlay, center, innerR, outerR, a0, a1, color);
        }
    }

    static void drawSolidRing(PoseStack.Pose frame, VertexConsumer out, int light, int overlay,
                              float innerR, float outerR, int segments, int color) {
        for (int i = 0; i < segments; i++) {
            double a0 = (Math.PI * 2.0 * i) / segments;
            double a1 = (Math.PI * 2.0 * (i + 1)) / segments;
            billboardSector(frame, out, light, overlay, innerR, outerR, a0, a1, color);
        }
    }

    static void horizontalSector(PoseStack.Pose frame, VertexConsumer out, int light, int overlay,
                                 Vec3 center, double innerR, double outerR,
                                 double a0, double a1, int color) {
        flatQuad(frame, out, light, overlay,
                center.x + Math.cos(a0) * innerR, center.y, center.z + Math.sin(a0) * innerR,
                center.x + Math.cos(a0) * outerR, center.y, center.z + Math.sin(a0) * outerR,
                center.x + Math.cos(a1) * outerR, center.y, center.z + Math.sin(a1) * outerR,
                center.x + Math.cos(a1) * innerR, center.y, center.z + Math.sin(a1) * innerR,
                color, color);
    }

    private static void billboardSector(PoseStack.Pose frame, VertexConsumer out, int light, int overlay,
                                 float innerR, float outerR,
                                 double a0, double a1, int color) {
        billboardQuad(frame, out, light, overlay,
                (float) (Math.cos(a0) * innerR), (float) (Math.sin(a0) * innerR),
                (float) (Math.cos(a0) * outerR), (float) (Math.sin(a0) * outerR),
                (float) (Math.cos(a1) * outerR), (float) (Math.sin(a1) * outerR),
                (float) (Math.cos(a1) * innerR), (float) (Math.sin(a1) * innerR),
                color);
    }

    static void quad3d(PoseStack.Pose frame, VertexConsumer out, int light, int overlay,
                       Vec3 p0, Vec3 p1, Vec3 p2, Vec3 p3, int c0, int c1) {
        out.vertex(frame.pose(), (float) p0.x, (float) p0.y, (float) p0.z).color(c0)
                .uv(0, 0).overlayCoords(overlay).uv2(light).normal(frame.normal(), 0, 1, 0).endVertex();
        out.vertex(frame.pose(), (float) p1.x, (float) p1.y, (float) p1.z).color(c1)
                .uv(1, 0).overlayCoords(overlay).uv2(light).normal(frame.normal(), 0, 1, 0).endVertex();
        out.vertex(frame.pose(), (float) p2.x, (float) p2.y, (float) p2.z).color(c1)
                .uv(1, 1).overlayCoords(overlay).uv2(light).normal(frame.normal(), 0, 1, 0).endVertex();
        out.vertex(frame.pose(), (float) p3.x, (float) p3.y, (float) p3.z).color(c0)
                .uv(0, 1).overlayCoords(overlay).uv2(light).normal(frame.normal(), 0, 1, 0).endVertex();

        out.vertex(frame.pose(), (float) p3.x, (float) p3.y, (float) p3.z).color(c0)
                .uv(0, 1).overlayCoords(overlay).uv2(light).normal(frame.normal(), 0, -1, 0).endVertex();
        out.vertex(frame.pose(), (float) p2.x, (float) p2.y, (float) p2.z).color(c1)
                .uv(1, 1).overlayCoords(overlay).uv2(light).normal(frame.normal(), 0, -1, 0).endVertex();
        out.vertex(frame.pose(), (float) p1.x, (float) p1.y, (float) p1.z).color(c1)
                .uv(1, 0).overlayCoords(overlay).uv2(light).normal(frame.normal(), 0, -1, 0).endVertex();
        out.vertex(frame.pose(), (float) p0.x, (float) p0.y, (float) p0.z).color(c0)
                .uv(0, 0).overlayCoords(overlay).uv2(light).normal(frame.normal(), 0, -1, 0).endVertex();
    }

    static void drawSegmentedRing(PoseStack.Pose frame, VertexConsumer out, int light, int overlay,
                                  float innerR, float outerR, double angleOffset, int arcs, int color) {
        double arcSpan = (Math.PI * 2.0 / arcs) * 0.65;
        int sub = 5;
        for (int a = 0; a < arcs; a++) {
            double start = angleOffset + (Math.PI * 2.0 * a) / arcs;
            for (int i = 0; i < sub; i++) {
                double a0 = start + arcSpan * i / sub;
                double a1 = start + arcSpan * (i + 1) / sub;
                billboardSector(frame, out, light, overlay, innerR, outerR, a0, a1, color);
            }
        }
    }

    static void drawSweepingArc(Vec3 from, Vec3 to, double arcHeight, double maxHalfWidth, int rgb,
                                float progress, PoseStack pose, MultiBufferSource buffers,
                                int light, int overlay) {
        float clamped = clamp01(progress);
        float head = Math.min(1f, clamped * 1.35f);
        float tail = Math.max(0f, (clamped - 0.25f) / 0.75f);
        if (head - tail <= 0.01f) return;
        float fade = Math.min(1f, Math.min(clamped / 0.15f, (1f - clamped) / 0.20f));
        int baseAlpha = Math.round(fade * 175);
        if (baseAlpha <= 4) return;

        var delta = to.subtract(from);
        double horizLen = Math.hypot(delta.x, delta.z);
        double sideX = horizLen > 1e-5 ? -delta.z / horizLen : 1.0;
        double sideZ = horizLen > 1e-5 ? delta.x / horizLen : 0.0;
        int pureRgb = rgb & 0x00FFFFFF;

        VertexConsumer out = buffers.getBuffer(RenderType.entityTranslucent(WHITE));
        PoseStack.Pose frame = pose.last();
        int segments = 10;
        for (int i = 0; i < segments; i++) {
            float u0 = i / (float) segments;
            float u1 = (i + 1) / (float) segments;
            float t0 = tail + (head - tail) * u0;
            float t1 = tail + (head - tail) * u1;
            Vec3 p0 = arcPoint(from, to, arcHeight, t0);
            Vec3 p1 = arcPoint(from, to, arcHeight, t1);
            double w0 = maxHalfWidth * Math.sin(Math.PI * u0);
            double w1 = maxHalfWidth * Math.sin(Math.PI * u1);
            int a0 = Math.max(8, Math.round(baseAlpha * (float) Math.sin(Math.PI * u0)));
            int a1 = Math.max(8, Math.round(baseAlpha * (float) Math.sin(Math.PI * u1)));
            int c0 = (a0 << 24) | pureRgb;
            int c1 = (a1 << 24) | pureRgb;
            flatQuad(frame, out, light, overlay,
                    p0.x - sideX * w0, p0.y, p0.z - sideZ * w0,
                    p0.x + sideX * w0, p0.y, p0.z + sideZ * w0,
                    p1.x + sideX * w1, p1.y, p1.z + sideZ * w1,
                    p1.x - sideX * w1, p1.y, p1.z - sideZ * w1,
                    c0, c1);
        }
    }

    static Vec3 ringPoint(Vec3 center, double radius, double angle) {
        return new Vec3(center.x + Math.cos(angle) * radius, center.y, center.z + Math.sin(angle) * radius);
    }

    static Vec3 arcPoint(Vec3 from, Vec3 to, double arcHeight, float t) {
        double lift = 4.0 * arcHeight * t * (1.0 - t);
        return new Vec3(
                from.x + (to.x - from.x) * t,
                from.y + (to.y - from.y) * t + lift,
                from.z + (to.z - from.z) * t);
    }

    static void flatQuad(PoseStack.Pose frame, VertexConsumer out, int light, int overlay,
                         double x0, double y0, double z0, double x1, double y1, double z1,
                         double x2, double y2, double z2, double x3, double y3, double z3,
                         int c0, int c1) {
        out.vertex(frame.pose(), (float) x0, (float) y0, (float) z0).color(c0)
                .uv(0, 0).overlayCoords(overlay).uv2(light).normal(frame.normal(), 0, 1, 0).endVertex();
        out.vertex(frame.pose(), (float) x1, (float) y1, (float) z1).color(c0)
                .uv(1, 0).overlayCoords(overlay).uv2(light).normal(frame.normal(), 0, 1, 0).endVertex();
        out.vertex(frame.pose(), (float) x2, (float) y2, (float) z2).color(c1)
                .uv(1, 1).overlayCoords(overlay).uv2(light).normal(frame.normal(), 0, 1, 0).endVertex();
        out.vertex(frame.pose(), (float) x3, (float) y3, (float) z3).color(c1)
                .uv(0, 1).overlayCoords(overlay).uv2(light).normal(frame.normal(), 0, 1, 0).endVertex();

        out.vertex(frame.pose(), (float) x3, (float) y3, (float) z3).color(c1)
                .uv(0, 1).overlayCoords(overlay).uv2(light).normal(frame.normal(), 0, -1, 0).endVertex();
        out.vertex(frame.pose(), (float) x2, (float) y2, (float) z2).color(c1)
                .uv(1, 1).overlayCoords(overlay).uv2(light).normal(frame.normal(), 0, -1, 0).endVertex();
        out.vertex(frame.pose(), (float) x1, (float) y1, (float) z1).color(c0)
                .uv(1, 0).overlayCoords(overlay).uv2(light).normal(frame.normal(), 0, -1, 0).endVertex();
        out.vertex(frame.pose(), (float) x0, (float) y0, (float) z0).color(c0)
                .uv(0, 0).overlayCoords(overlay).uv2(light).normal(frame.normal(), 0, -1, 0).endVertex();
    }

    static void billboardQuad(PoseStack.Pose frame, VertexConsumer out, int light, int overlay,
                              float x0, float y0, float x1, float y1,
                              float x2, float y2, float x3, float y3, int color) {
        out.vertex(frame.pose(), x0, y0, 0).color(color)
                .uv(0, 0).overlayCoords(overlay).uv2(light).normal(frame.normal(), 0, 0, 1).endVertex();
        out.vertex(frame.pose(), x1, y1, 0).color(color)
                .uv(1, 0).overlayCoords(overlay).uv2(light).normal(frame.normal(), 0, 0, 1).endVertex();
        out.vertex(frame.pose(), x2, y2, 0).color(color)
                .uv(1, 1).overlayCoords(overlay).uv2(light).normal(frame.normal(), 0, 0, 1).endVertex();
        out.vertex(frame.pose(), x3, y3, 0).color(color)
                .uv(0, 1).overlayCoords(overlay).uv2(light).normal(frame.normal(), 0, 0, 1).endVertex();

        out.vertex(frame.pose(), x3, y3, 0).color(color)
                .uv(0, 1).overlayCoords(overlay).uv2(light).normal(frame.normal(), 0, 0, -1).endVertex();
        out.vertex(frame.pose(), x2, y2, 0).color(color)
                .uv(1, 1).overlayCoords(overlay).uv2(light).normal(frame.normal(), 0, 0, -1).endVertex();
        out.vertex(frame.pose(), x1, y1, 0).color(color)
                .uv(1, 0).overlayCoords(overlay).uv2(light).normal(frame.normal(), 0, 0, -1).endVertex();
        out.vertex(frame.pose(), x0, y0, 0).color(color)
                .uv(0, 0).overlayCoords(overlay).uv2(light).normal(frame.normal(), 0, 0, -1).endVertex();
    }

    static float clamp01(float value) {
        return Math.max(0f, Math.min(1f, value));
    }

    static float smoothstep(float t) {
        return t * t * (3f - 2f * t);
    }
}
