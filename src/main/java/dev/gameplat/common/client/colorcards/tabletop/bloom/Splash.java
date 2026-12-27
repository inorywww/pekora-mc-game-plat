package dev.gameplat.common.client.colorcards.tabletop.bloom;

import net.minecraft.world.phys.Vec3;

import static dev.gameplat.common.client.colorcards.tabletop.bloom.BloomCanvas.*;

/** 凝聚的水滴在第 320 毫秒碰到顶牌。水冠外翻后回落，第二圈波纹从落点再起。 */
final class Splash {
    private static final double IMPACT = .40;

    private Splash() {}

    static void draw(BloomCanvas canvas, float t, double top) {
        if (t < IMPACT) {
            double fall = ramp(.12, IMPACT, t);
            double size = .34 * ease(0, .16, t) * (1 - .64 * ease(.31, IMPACT, t));
            var drop = new Vec3(0, .62 - (.56 - top) * fall * fall, 0);
            for (int side = 0; side < 2; side++) {
                canvas.icon(Icon.DROP, drop, side * Math.PI / 2, 0, size, (float) fall);
            }
            canvas.glow(new Vec3(0, top, 0), .14 + .18 * fall, 0xAF42DEFF);
            return;
        }
        double u = ramp(IMPACT, .92, t);
        double lift = ease(0, .23, u) * (1 - ease(.25, 1, u));
        double r = .22 + .56 * ease(0, .86, u);
        canvas.glow(new Vec3(0, .016, 0), .32 + .72 * ease(0, .46, u), 0xA12BAAFF);
        if (lift > .01) crown(canvas, r, lift);
        for (int i = 0; i < 16; i++) {
            double flight = ramp(.42 + .015 * (i % 4), .90 + .026 * (i % 3), t);
            if (flight <= 0 || flight >= 1) continue;
            double angle = (i + .5) * TURN / 16;
            double height = (.44 + .065 * (i % 4)) * 4 * flight * (1 - flight);
            var at = polar(.30 + (.76 + .06 * (i % 3)) * flight, .084 + height, angle);
            canvas.icon(Icon.DROP, at, angle + .64, 2.3 * (flight - .5),
                    .083 + .018 * (i % 3), (float) flight);
        }
        for (int i = 0; i < 2; i++) {
            double wave = ramp(IMPACT + i * .17, .94 + i * .06, t);
            if (wave <= 0) continue;
            double radius = .24 + (1.08 - .26 * i) * (1 - Math.pow(1 - wave, 2));
            var at = new Vec3(0, .022, 0);
            canvas.ring(at, radius, .058 - .035 * wave, 0xCB1C96F5);
            canvas.ring(at, radius + .016, .016, 0xEFE0FFFF);
        }
    }

    private static void crown(BloomCanvas canvas, double r, double lift) {
        var foot = polar(r * .66, .023, 0);
        var lip = crest(r, lift, 0);
        for (int i = 1; i <= 60; i++) {
            double angle = TURN * i / 60;
            var next = polar(r * .66, .023, angle);
            var crest = crest(r, lift, angle);
            canvas.face(foot, lip, crest, next, 0xB81975DA, 0xC45AE5FF);
            canvas.face(lip, lip.add(0, .021, 0), crest.add(0, .021, 0), crest, 0xFA82F9FF, 0xFAFFFFFF);
            foot = next;
            lip = crest;
        }
    }

    private static Vec3 crest(double r, double lift, double a) {
        double peak = Math.pow(.5 + .5 * Math.cos(12 * a), 2);
        return polar(r + .135 * lift * peak, .023 + lift * (.14 + .27 * peak), a);
    }
}
