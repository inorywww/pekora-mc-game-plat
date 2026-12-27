package dev.gameplat.common.client.colorcards.tabletop.effects;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.gameplat.common.client.colorcards.tabletop.animation.ClearAnimation;
import dev.gameplat.common.client.colorcards.tabletop.scene.TabletopScene;
import dev.gameplat.engine.games.colorcards.card.CardColor;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.world.phys.Vec3;

import static dev.gameplat.common.client.colorcards.tabletop.effects.EffectGeometry.*;

/** 清空牌的风带从席位方向卷向弃牌堆，外圈先抬高，末段与牌背一起收拢。 */
record ColorVortex(int streams, int fragments, double turns, double radius, double height) {
    private static final ColorVortex NONE = new ColorVortex(0, 0, 0, 0, 0);
    private static final ColorVortex GUST = new ColorVortex(1, 4, .72, .30, .24);
    private static final ColorVortex SPIRAL = new ColorVortex(2, 7, 1, .45, .36);
    private static final ColorVortex TORNADO = new ColorVortex(3, 10, 1.13, .62, .49);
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
        out = new OrchardDecor.Glow(out);
        double yaw = Math.atan2(from.z - to.z, from.x - to.x);
        double spin = yaw + TAU * t * (.45 + turns * .58);
        // 小风卷以席位为起点。牌背开始落地时，旋转轴已移到牌堆中心。
        var axis = from.lerp(to, smoothstep(clamp01(.28f + 1.38f * t)));
        int rgb = body(ribbon.color());
        int rim = ColorEffects.clearTintRgb(ribbon.color()) & 0xFFFFFF;
        var frame = pose.last();
        var foot = new Vec3(axis.x, to.y - .134, axis.z);
        OrchardDecor.glow(frame, out, light, overlay, foot, (.32 + radius) * open,
                Math.round(open * 158) << 24 | rgb);
        // 旋风在桌面上抽入两道断续的细线，与上方的飘带同向旋转。
        for (int j = 0; j <= streams; j++) {
            double angle = spin + TAU * j / (streams + 1);
            for (int i = 0; i < 9; i++) {
                double r = (.22 + radius * (1 - i / 13.)) * open;
                horizontalSector(frame, out, light, overlay, foot.add(0, .009, 0), r - .018 * open, r,
                        angle + .11 * i, angle + .11 * (i + 1), Math.round(21 * (i + 1) * open) << 24 | rim);
            }
        }
        for (int j = 0; j < streams; j++) {
            double start = spin + TAU * j / streams;
            int count = 18 + streams * 6;
            var a = point(axis, start, 0, open);
            for (int i = 1; i <= count; i++) {
                double u = (double) i / count;
                var b = point(axis, start, u, open);
                double edge = Math.sin(Math.PI * (u - .5 / count));
                double width = (.043 + .009 * streams) * edge * open;
                int alpha = (int) (214 * edge * open);
                // 高光沿风带往下滑，分层颜色保留中间的空隙，能透过旋风看见牌背。
                double flash = Math.pow(.5 + .5 * Math.cos(TAU * (u * 2 + t * 2.5 + j * .23)), 4);
                band(frame, out, light, overlay, a, b, -width, 0, alpha, rgb);
                band(frame, out, light, overlay, a, b, 0, width * .24, alpha, rim);
                if (flash > .08) band(frame, out, light, overlay, a, b, width * .24, width * (.3 + .2 * flash),
                        (int) (alpha * flash), 0xFFFFEE);
                a = b;
            }
        }
        var motif = ColorMotif.fragment(ribbon.color());
        for (int i = 0; i < fragments; i++) {
            // 碎片随牌背从宽口向内下降，错开高度。朝向对角，四边看都不会只剩一条细线。
            double u = (.32 + .65 * (i + .5) / fragments) * (1 - .77 * smoothstep(clamp01((t - .4f) / .6f)));
            double angle = spin + i * 2.4 - TAU * u * turns;
            var center = ringPoint(point(axis, spin + i * 2.4, u, open), .065 * open, angle);
            float pixel = (.013f + .0015f * streams) * open;
            double diagonal = Math.PI * (.25 + .5 * i) + .15 * Math.sin(angle);
            motif.draw(pose, out, light, overlay, center, diagonal, .65 * Math.sin(angle + 2 * t),
                    pixel, (int) (238 * open));
            double flare = .5 + .5 * Math.sin(21 * t + i * 2.4);
            var spark = ringPoint(center, .105 * open, angle - 1.3);
            OrchardDecor.spark(frame, out, light, overlay, spark, (.02 + .036 * flare) * open,
                    (int) (240 * open * flare) << 24 | 0xFFFFC4);
        }
    }

    private static int body(CardColor color) {
        return switch (color) {
            case RED -> 0xFF4019;
            case YELLOW -> 0xFFA312;
            case BLUE -> 0x1689FA;
            case GREEN -> 0x23C054;
            case NONE -> throw new IllegalArgumentException("Clear requires a color");
        };
    }

    /** 同色冲击波与原落点共用寿命，不再额外排队。 */
    static void wave(PoseStack.Pose frame, VertexConsumer out, int overlay, Vec3 center, CardColor color, float t) {
        if (color == CardColor.NONE || t < 0 || t >= 1) return;
        out = new OrchardDecor.Glow(out);
        double radius = .24 + .54 * t * (2 - t);
        double width = .073 * (1 - t);
        int alpha = Math.round(235 * (1 - t));
        int light = LightTexture.FULL_BRIGHT;
        for (int i = 0; i < 28; i++) {
            double a = TAU * i / 28;
            double r = radius + (i % 3) * .018;
            horizontalSector(frame, out, light, overlay, center, r - width, r, a, a + .20, alpha << 24 | body(color));
            horizontalSector(frame, out, light, overlay, center, r, r + width * .31, a, a + .20, alpha << 24 | 0xFFF8C3);
            if (i % 4 == 0) {
                var at = ringPoint(center, r, a).add(0, .37 * t * (1 - t) + .04, 0);
                OrchardDecor.spark(frame, out, light, overlay, at, .053 * (1 - t), alpha << 24 | 0xFFF8C3);
            }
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
