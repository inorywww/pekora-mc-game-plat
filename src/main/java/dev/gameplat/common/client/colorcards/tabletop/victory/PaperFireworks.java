package dev.gameplat.common.client.colorcards.tabletop.victory;

import dev.gameplat.common.client.colorcards.tabletop.layout.TabletopLayout.Anchor;
import net.minecraft.world.phys.Vec3;

import static dev.gameplat.common.client.colorcards.tabletop.animation.VictoryTiming.LAND;
import static dev.gameplat.common.client.colorcards.tabletop.victory.PaperMesh.*;

/** 同一落冠瞬间起爆。轨迹只取决于实椅和进度，迟到帧无需追赶粒子。 */
final class PaperFireworks {
    private PaperFireworks() {}

    static void draw(PaperMesh mesh, Anchor seat, double t, boolean decorate) {
        if (t < LAND) return;
        double age = (t - LAND) / (1 - LAND);
        double spread = 1 - Math.pow(1 - age, 4);
        double fade = 1 - smooth(.4, .91, age);
        for (int strip = 0; strip < 4; strip++) {
            int sign = strip < 2 ? -1 : 1;
            boolean high = strip == 1 || strip == 2;
            double x = sign * (high ? .24 : .53);
            double y = (high ? .634 : .459) - .135 * age * age;
            double z = high ? .59 : .30;
            var center = seat.offset(x, z, y);
            pixel(mesh, center, .043 * (1 - spread), CREAM, fade);
            if (spread < .09) continue;
            for (int i = 0; i < 8; i++) {
                // 两侧的星芒沿相反的斜面展开，侧看也能看见间距。
                double angle = i * Math.PI / 4;
                double radius = (i % 2 == 0 ? .176 : .136) * spread;
                double du = Math.cos(angle) * radius;
                var ray = seat.offset(.8 * du, sign * .6 * du, Math.sin(angle) * radius).subtract(seat.base());
                pixel(mesh, center.add(ray), .024 - .013 * age, color(strip), fade);
                if (decorate && spread > .34) {
                    pixel(mesh, center.add(ray.scale(.61)), .011, CREAM, fade * (1 - age));
                }
            }
            if (decorate) {
                for (int i = 0; i < 3; i++) confetti(mesh, seat, strip, i, age);
            }
        }
    }

    // 十字交叠的两片方形亮点，绕桌观看时不会像单片一样侧向消失。
    private static void pixel(PaperMesh mesh, Vec3 p, double r, int color, double fade) {
        if (r < .002 || fade < .01) return;
        mesh.face(p.add(-r, -r, 0), p.add(r, -r, 0), p.add(r, r, 0), p.add(-r, r, 0), color, fade);
        mesh.face(p.add(0, -r, -r), p.add(0, -r, r), p.add(0, r, r), p.add(0, r, -r), color, fade);
    }

    private static void confetti(PaperMesh mesh, Anchor seat, int strip, int i, double age) {
        double phase = (strip * 3 + i) * Math.PI / 6;
        double radius = .13 + (.49 + .09 * i) * age;
        double lift = .35 + (.97 + .20 * i) * age - 1.24 * age * age;
        var p = seat.offset(Math.sin(phase) * radius, .31 + Math.cos(phase) * radius * .55, lift);
        double turn = phase + 10 * age;
        var u = new Vec3(Math.cos(turn), 0, Math.sin(turn)).scale(.022);
        var v = new Vec3(-Math.sin(turn) * Math.sin(turn * 2), Math.cos(turn * 2),
                Math.cos(turn) * Math.sin(turn * 2)).scale(.022);
        mesh.face(p.add(u).add(v), p.subtract(u).add(v), p.subtract(u).subtract(v),
                p.add(u).subtract(v), color(strip), 1 - smooth(.74, 1, age));
    }
}
