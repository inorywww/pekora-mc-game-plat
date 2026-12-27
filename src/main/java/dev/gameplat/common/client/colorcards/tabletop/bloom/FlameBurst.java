package dev.gameplat.common.client.colorcards.tabletop.bloom;

import net.minecraft.world.phys.Vec3;

import static dev.gameplat.common.client.colorcards.tabletop.bloom.BloomCanvas.*;

/** 牌面裂纹先向中心聚亮，再向上爆燃。喷出的余烬落桌后只反弹一次。 */
final class FlameBurst {
    private FlameBurst() {}

    static void draw(BloomCanvas canvas, float t, double top) {
        double burst = ease(.16, .39, t);
        canvas.glow(new Vec3(0, .012, 0), .31 + .72 * burst, 0x92FF4511);
        if (t < .32) {
            for (int i = 0; i < 7; i++) {
                double a = TURN * i / 7;
                var edge = polar(.17, top, a);
                var tip = polar(.17 * (1 - ease(0, .18, t)), top, a + .57);
                var w = polar(.013, 0, a + Math.PI / 2);
                canvas.face(edge.subtract(w), tip, tip, edge.add(w), 0xA8FF3910, 0xFFFFFF95);
            }
        }
        if (t <= .16f) return;
        for (int i = 0; i < 8; i++) {
            double a = (i + .5) * TURN / 8;
            double height = (.38 + .12 * Math.sin(i * 13 + t * 11)) * burst * (1 - ease(.58, .90, t));
            double flare = .24 + .38 * ease(.32, .83, t);
            // 交替的高低火舌沿径向向外翻，底部不沉进桌布。
            var base = polar(.22, .024, a);
            var side = polar(.112 * burst, 0, a + Math.PI / 2);
            var tip = polar(flare, .024 + height, a + .15);
            canvas.face(base.subtract(side), tip, tip, base.add(side), 0xFFFFBF25, 0xB0FA2014);
            if ((i & 1) == 0) {
                double size = Math.min(height * 1.36, .585);
                canvas.icon(Icon.FIRE, polar(flare * .77, .07 + size * .55, a),
                        a, .15 * Math.sin(i + 15 * t), size, (float) ramp(.16, .85, t));
            }
        }
        for (int i = 0; i < 24; i++) {
            double u = ramp(.18 + .027 * (i % 6), .97, t);
            if (u <= 0 || u >= 1) continue;
            double arc = u < .74 ? u / .74 : (u - .74) / .26;
            double height = 4 * arc * (1 - arc) * (u < .74 ? .31 + .075 * (i % 6) : .065);
            var p = polar(.21 + u * (.69 + .086 * (i % 5)), .06 + height, i * 2.4);
            canvas.spark(p, .022 + .016 * (i % 3), i % 2 == 0 ? 0xFFFF7631 : 0xFFFFEA69);
        }
    }
}
