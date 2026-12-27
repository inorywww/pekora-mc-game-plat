package dev.gameplat.common.client.colorcards.tabletop.effects;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import dev.gameplat.common.client.colorcards.tabletop.layout.TabletopLayout;
import dev.gameplat.engine.games.colorcards.card.CardColor;
import net.minecraft.world.phys.Vec3;

import static dev.gameplat.common.client.colorcards.tabletop.effects.EffectGeometry.*;

/** 只对已公开的颜色采样。所有波峰、飞溅和发芽均从同一个进度推导，跳帧或暂停不留下粒子。 */
final class ColorBloom {
    private static final int SIDE = 28;
    static final int STEPS = 4 * SIDE;
    private static final double TAU = Math.PI * 2;
    private static final Vec3 CLOTH = new Vec3(0, .009, 0);
    private final PoseStack pose;
    private final PoseStack.Pose frame;
    private final VertexConsumer out;
    private final int light;
    private final int overlay;
    private final float t;
    private final float intensity;

    private ColorBloom(PoseStack pose, VertexConsumer out, int light, int overlay, float t) {
        this.pose = pose;
        this.frame = pose.last();
        this.out = new OrchardDecor.Glow(out);
        this.light = light;
        this.overlay = overlay;
        this.t = t;
        intensity = smoothstep(clamp01(t / .22f)) * smoothstep(clamp01((1 - t) / .28f));
    }

    static void draw(TabletopLayout layout, CardColor color, float t, PoseStack pose,
                     VertexConsumer out, int light, int overlay) {
        if (color == CardColor.NONE || t <= 0 || t >= 1) return;
        var anchor = layout.discard().anchor();
        var origin = anchor.base();
        pose.pushPose();
        try {
            pose.translate(origin.x, origin.y, origin.z);
            pose.mulPose(Axis.YP.rotationDegrees(-anchor.outward().toYRot()));
            var bloom = new ColorBloom(pose, out, light, overlay, t);
            if (bloom.intensity < .02f) return;
            bloom.spread(color);
            bloom.sweep(color);
        } finally {
            pose.popPose();
        }
    }

    private void spread(CardColor color) {
        int body = switch (color) {
            case RED -> 0xFF3416;
            case YELLOW -> 0xFFAA12;
            case BLUE -> 0x127CFF;
            case GREEN -> 0x18B94F;
            default -> throw new IllegalArgumentException("Expected confirmed color");
        };
        float grow = smoothstep(clamp01(t / .68f));
        double front = .19 + 1.10 * grow;
        OrchardDecor.glow(frame, out, light, overlay, CLOTH, front + .04, ink(body, 120));
        var at = CLOTH.add(0, .005, 0);
        drawHorizontalRing(frame, out, light, overlay, at, front - .055, front, 48, ink(body, 196));
        drawHorizontalRing(frame, out, light, overlay, at, front, front + .014, 48, ink(0xFFFEEA, 230));
        double radius = .22 + .54 * smoothstep(clamp01(t / .59f)) + .21 * t;
        switch (color) {
            case RED, BLUE -> crest(color == CardColor.RED, radius, body);
            case YELLOW -> sunlight(radius);
            case GREEN -> vines(radius);
        }
        // 朝向四个对角，给牌堆和座位中线让开视野，也避免邻座只能看见竖直的细线。
        for (int i = 0; i < 4; i++) {
            double angle = (i + .5) * TAU / 4;
            emblem(color, angle, radius);
        }
    }

    private void emblem(CardColor color, double angle, double radius) {
        float open = smoothstep(clamp01((t - .08f) / .30f));
        float lift = (float) Math.sin(t * Math.PI);
        int alpha = Math.round(255 * open * intensity);
        if (alpha < 5) return;
        var base = ringPoint(CLOTH, radius, angle);
        // 退场时仍留出下方两穗麦子的高度，避免最后几帧钻入桌布。
        var at = base.add(0, .22 + lift * (color == CardColor.BLUE ? .19 : .155), 0);
        double roll = switch (color) {
            case RED -> .16 * Math.sin(t * 12 + angle);
            case YELLOW -> (1 - open) * .75;
            case BLUE -> .26 * Math.cos(t * Math.PI);
            case GREEN -> (1 - open) * 1.3 - .14;
            default -> 0;
        };
        float size = (.009f + .015f * open) * (.7f + .3f * lift);
        ColorMotif.bloom(color).draw(pose, out, light, overlay, at, angle, roll, size, alpha);
        if (color == CardColor.YELLOW) {
            for (int side = -1; side <= 1; side += 2) {
                double bend = .42 * open + .08 * Math.sin(11 * t + side);
                var wheat = ringPoint(at.add(0, -.117, 0), .155 * open, angle + side * TAU / 4);
                ColorMotif.WHEAT.draw(pose, out, light, overlay, wheat, angle,
                        side * bend, size * .93f, alpha);
            }
        }
        double twinkle = Math.pow(Math.sin(t * 11 + angle), 2);
        OrchardDecor.spark(frame, out, light, overlay, ringPoint(at.add(0, .121, 0), .134, angle + TAU / 4),
                .02 + .048 * twinkle, ink(0xFFFFDC, 246));
    }

    /** 火舌向上卷，水冠向外翻。低谷留在四席的中线，避免从正面遮住顶牌。 */
    private void crest(boolean fire, double radius, int body) {
        int segments = fire ? 64 : 48;
        int core = fire ? 0xFFFF70 : 0xDAFFFF;
        float lift = (float) Math.sin(Math.PI * t);
        var first = ringPoint(CLOTH.add(0, .012, 0), radius - .082, 0);
        var tip = crestTip(fire, radius, lift, 0);
        for (int i = 1; i <= segments; i++) {
            double a = TAU * i / segments;
            var next = ringPoint(CLOTH.add(0, .012, 0), radius - .082, a);
            var high = crestTip(fire, radius, lift, a);
            quad3d(frame, out, light, overlay, first, tip, high, next, ink(body, 200), ink(core, 145));
            quad3d(frame, out, light, overlay, tip, tip.add(0, .015, 0), high.add(0, .015, 0), high,
                    ink(core, 241), ink(0xFFFFED, 175));
            first = next;
            tip = high;
        }
        if (!fire) {
            for (int i = 1; i <= 2; i++) {
                double r = radius - i * .13 * lift;
                drawHorizontalRing(frame, out, light, overlay, CLOTH.add(0, .016, 0), r - .021, r, 32,
                        ink(i == 1 ? 0xA7FFFF : 0x40D9FF, 200));
            }
        }
        for (int i = 0; i < 16; i++) {
            float flight = clamp01((t - .12f - .055f * (i % 3)) / .74f);
            double a = (i + .5) * TAU / 16 + (fire ? flight * .58 : 0);
            double height = fire ? flight * .56 : .44 * 4 * flight * (1 - flight);
            var point = ringPoint(CLOTH, radius + .05 + flight * .26, a)
                    .add(0, .085 + height * (.72 + .28 * Math.sin(i * 7.3)), 0);
            int alpha = Math.round(245 * intensity * (float) Math.sin(flight * Math.PI));
            if (alpha < 5) continue;
            if (fire) {
                OrchardDecor.spark(frame, out, light, overlay, point, .024 + .012 * (i % 3),
                        alpha << 24 | (i % 2 == 0 ? 0xFF9234 : core));
            } else {
                double diagonal = (i + .5) * TAU / 4 + .16 * Math.sin(a);
                ColorMotif.DROP.draw(pose, out, light, overlay, point, diagonal, (flight - .5) * 2.4,
                        .008f + .002f * (i % 3), alpha);
            }
        }
    }

    private Vec3 crestTip(boolean fire, double radius, float lift, double a) {
        double crest = .5 + .5 * Math.cos((fire ? 16 : 12) * a + (fire ? 9 * t : 0));
        double height = (.08 + .18 * crest * crest) * (.72 - .28 * Math.cos(4 * a));
        double r = radius + (fire ? -.048 * crest : .11 * crest * lift);
        return ringPoint(CLOTH.add(0, .018 + lift * height, 0), r, fire ? a + .08 * lift : a);
    }

    private void sunlight(double radius) {
        for (int i = 0; i < 24; i++) {
            double a = TAU * i / 24 + .35 * t;
            var root = ringPoint(CLOTH, radius * .62, a).add(0, .022, 0);
            var tip = ringPoint(CLOTH, radius + (i % 2 == 0 ? .36 : .19), a).add(0, .057, 0);
            var edge = ringPoint(root, .045, a + TAU / 4).subtract(root);
            quad3d(frame, out, light, overlay, root.subtract(edge), tip, tip, root.add(edge),
                    ink(0xFFAB20, 190), ink(0xFFFFB6, 70));
            if (i % 3 == 0) OrchardDecor.spark(frame, out, light, overlay, tip, .049, ink(0xFFFBA2, 225));
        }
    }

    private void vines(double radius) {
        for (int i = 0; i < 4; i++) {
            double angle = TAU * (i + .5) / 4;
            var base = ringPoint(CLOTH.add(0, .021, 0), radius, angle);
            var previous = base;
            for (int j = 1; j <= 10; j++) {
                double u = j * .1;
                double lift = .27 * Math.sin(Math.PI * t) * u;
                var next = ringPoint(base.add(0, lift, 0), .07 * Math.sin(u * Math.PI), u * TAU + angle);
                var width = new Vec3(.012, 0, .012);
                quad3d(frame, out, light, overlay, previous.subtract(width), previous.add(width),
                        next.add(width), next.subtract(width), ink(0x26893A, 225), ink(0xCDFF67, 230));
                if (j == 3 || j == 6) OrchardDecor.leaf(frame, out, light, overlay, next,
                        u * TAU + angle, .082, ink(0x89EA38, 237));
                previous = next;
            }
        }
    }

    /** 每边 24 段直线、4 段折角。最外边缘内收 1/16 格，抬过四角的铜钉。 */
    static Vec3 rim(int index) {
        int step = index % SIDE;
        double x = step <= 24 ? (step - 12) * 17 / 192.0 : (step == 25 ? 17 : 19) / 16.0;
        double z = step <= 24 ? 21 / 16.0 : (step == 27 ? 17 : 19) / 16.0;
        return switch (index / SIDE % 4) {
            case 0 -> new Vec3(x, .054, z);
            case 1 -> new Vec3(z, .054, -x);
            case 2 -> new Vec3(-x, .054, -z);
            default -> new Vec3(-z, .054, x);
        };
    }

    private void sweep(CardColor color) {
        float head = clamp01((t - .29f) / .54f) * SIDE;
        int tint = ColorEffects.clearTintRgb(color) & 0xFFFFFF;
        for (int i = 0; i < head; i++) {
            float strength = clamp01(head - i);
            float trail = color == CardColor.GREEN ? 1 : clamp01(1 - (head - i) / 17);
            if (trail <= 0) continue;
            for (int side = 0; side < 4; side++) {
                var a = rim(i + side * SIDE);
                var b = a.lerp(rim(i + side * SIDE + 1), strength);
                strip(a, b, .935, .98, ink(color == CardColor.GREEN ? 0x2F992B : tint, 215 * trail));
                strip(a, b, .98, 1, ink(color == CardColor.GREEN ? tint : 0xFFFFDF, 230 * trail));
                if (color == CardColor.GREEN && i % 4 == 1) {
                    double yaw = Math.atan2(-a.z, -a.x) + (i % 8 == 1 ? .62 : -.62);
                    var leaf = ringPoint(a, .085, yaw).add(0, .009, 0);
                    OrchardDecor.leaf(frame, out, light, overlay, leaf, yaw, .11 * strength, ink(0x90F046, 248));
                }
            }
        }
    }

    private void strip(Vec3 a, Vec3 b, double inner, double outer, int color) {
        flatQuad(frame, out, light, overlay,
                a.x * inner, a.y, a.z * inner, a.x * outer, a.y, a.z * outer,
                b.x * outer, b.y, b.z * outer, b.x * inner, b.y, b.z * inner, color, color);
    }

    private int ink(int rgb, float alpha) {
        return Math.round(intensity * alpha) << 24 | rgb;
    }
}
