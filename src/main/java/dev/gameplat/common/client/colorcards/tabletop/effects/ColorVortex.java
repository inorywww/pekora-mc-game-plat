package dev.gameplat.common.client.colorcards.tabletop.effects;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.gameplat.common.client.colorcards.tabletop.animation.ClearAnimation;
import dev.gameplat.common.client.colorcards.tabletop.scene.TabletopScene;
import net.minecraft.world.phys.Vec3;

import static dev.gameplat.common.client.colorcards.tabletop.effects.EffectGeometry.*;

/** 清空牌的风带从席位方向卷向弃牌堆，外圈先抬高，末段与牌背一起收拢。 */
record ColorVortex(int streams, int fragments, double turns, double radius, double height) {
    private static final ColorVortex NONE = new ColorVortex(0, 0, 0, 0, 0);
    private static final ColorVortex GUST = new ColorVortex(1, 3, .56, .245, .24);
    private static final ColorVortex SPIRAL = new ColorVortex(2, 6, .92, .37, .36);
    private static final ColorVortex TORNADO = new ColorVortex(3, 10, 1.28, .54, .49);
    private static final double TAU = 2 * Math.PI;

    static ColorVortex of(int extra) {
        return switch (ClearAnimation.wind(extra)) {
            case NONE -> NONE;
            case GUST -> GUST;
            case SPIRAL -> SPIRAL;
            case TORNADO -> TORNADO;
        };
    }

    void draw(Vec3 from, Vec3 to, TabletopScene.ClearRibbon ribbon, float t, PoseStack pose,
              VertexConsumer out, int light, int overlay) {
        float open = smoothstep(clamp01(t / .3f)) * smoothstep(clamp01((1 - t) / .32f));
        if (streams == 0 || open < .02f) return;
        double yaw = Math.atan2(from.z - to.z, from.x - to.x);
        double spin = yaw + TAU * t * (.45 + turns * .58);
        // 小风卷以席位为起点。牌背开始落地时，旋转轴已移到牌堆中心。
        var axis = from.lerp(to, smoothstep(clamp01(.28f + 1.38f * t)));
        int rgb = ColorEffects.clearTintRgb(ribbon.color()) & 0xFFFFFF;
        var frame = pose.last();
        for (int j = 0; j < streams; j++) {
            double start = spin + TAU * j / streams;
            int count = 12 + streams * 6;
            var a = point(axis, start, 0, open);
            for (int i = 1; i <= count; i++) {
                double u = (double) i / count;
                var b = point(axis, start, u, open);
                double edge = Math.sin(Math.PI * (u - .5 / count));
                double width = (.02 + .009 * streams) * edge * open;
                int alpha = (int) (175 * edge * open);
                // 上沿留一行高光。下方半透明色带向下淡出，避免形成挡住飞牌的实心漏斗。
                band(frame, out, light, overlay, a, b, -width, width * .28, alpha, rgb);
                band(frame, out, light, overlay, a, b, width * .28, width * .55, alpha, 0xFFFCE2);
                a = b;
            }
        }
        var motif = ColorMotif.fragment(ribbon.color());
        for (int i = 0; i < fragments; i++) {
            double u = .25 + .68 * (i + .5) / fragments;
            double angle = spin + i * 2.4 - TAU * u * turns;
            var center = ringPoint(point(axis, spin + i * 2.4, u, open), .065 * open, angle);
            float pixel = (.01f + .002f * streams) * open;
            motif.draw(pose, out, light, overlay, center, angle, .65 * Math.sin(angle + 2 * t),
                    pixel, (int) (238 * open));
        }
    }

    Vec3 point(Vec3 axis, double angle, double u, float open) {
        double r = (.085 + (radius - .085) * u) * open;
        return ringPoint(axis.add(0, height * open * u, 0), r, angle - TAU * turns * u);
    }

    private static void band(PoseStack.Pose frame, VertexConsumer out, int light, int overlay, Vec3 a, Vec3 b,
                             double bottom, double top, int alpha, int rgb) {
        int low = ((bottom < 0 ? alpha / 5 : alpha) << 24) | rgb;
        int high = (alpha << 24) | rgb;
        flatQuad(frame, out, light, overlay, a.x, a.y + bottom, a.z, b.x, b.y + bottom, b.z,
                b.x, b.y + top, b.z, a.x, a.y + top, a.z, low, high);
    }
}
