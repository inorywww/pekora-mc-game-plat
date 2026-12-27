package dev.gameplat.common.client.colorcards.tabletop.bloom;

import net.minecraft.world.phys.Vec3;

import static dev.gameplat.common.client.colorcards.tabletop.bloom.BloomCanvas.*;

/** 双侧同一阵横风，麦浪按桌面局部 X 坐标扫过，全桌共用一条波前。 */
final class Harvest {
    private Harvest() {}

    static void draw(BloomCanvas canvas, float t, double top) {
        double rise = ease(.0, .23, t);
        var sun = new Vec3(0, top + .32 * rise, 0);
        double size = .44 * rise * (1 - ease(.67, .97, t));
        for (int i = 0; i < 2; i++) canvas.icon(Icon.SUN, sun, i * Math.PI / 2, 0, size, t);
        canvas.glow(new Vec3(0, .01, 0), .3 + .9 * rise, 0x88FFBC12);
        double open = ease(.11, .43, t);
        for (int i = 0; i < 14; i++) {
            double a = TURN * i / 14 + t * .36;
            var stem = polar(.14, .039, a);
            double r = (.92 + (i % 2) * .33) * open;
            if (r < .14) continue;
            var end = polar(r, .039, a);
            var w = polar(.09 * open, 0, a + Math.PI / 2);
            canvas.face(stem, end.subtract(w), end.add(w), stem, 0xEDFFF590, 0x14FFBE16);
            if (i % 2 == 1) canvas.spark(end, .035 * open, 0xFAFFFFBB);
        }
        for (int i = 0; i < 5; i++) {
            double x = (i - 2) * .44;
            double u = ramp(.18 + .071 * i, .53 + .071 * i, t);
            if (u == 0) continue;
            double h = (.35 + .055 * (i % 2)) * ease(0, .72, u);
            double bend = -.55 * Math.sin(u * Math.PI) + .17 * Math.sin(13 * t - i);
            for (int sign = -1; sign <= 1; sign += 2) {
                // 在牌堆两侧铺出弧形麦田，留出中央落牌区。
                var root = new Vec3(x, .044, sign * (.77 + .09 * Math.cos(i * 2.8)));
                canvas.wheat(root, sign * Math.PI / 2 + .22 * Math.sin(i * 5), bend * sign, h);
                if (u > .48 && u < .88) canvas.spark(root.add(-Math.sin(bend) * h, h + .046, 0), .044, 0xFFFFF6AF);
            }
        }
    }
}
