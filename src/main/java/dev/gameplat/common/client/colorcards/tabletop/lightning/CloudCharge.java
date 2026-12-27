package dev.gameplat.common.client.colorcards.tabletop.lightning;

import net.minecraft.world.phys.Vec3;

import static dev.gameplat.common.client.colorcards.tabletop.lightning.StormFrame.ray;
import static dev.gameplat.common.client.colorcards.tabletop.lightning.StormMesh.mix;

/** 从座位仰视能看见的云腹。光从云隙透出，电弧在云边消失，不提前连接到桌面。 */
final class CloudCharge {
    private CloudCharge() {}

    static void draw(StormMesh mesh, StormFrame f, double opacity, double form, double scale,
                     boolean vortex, double turn, boolean decorate) {
        double width = f.style().width() * scale;
        double energy = f.charge() * (1 - f.release());
        if (decorate) {
            light(mesh, f, opacity, width, energy);
            if (vortex) spiral(mesh, f.cloud(), opacity, width, turn);
        }
        double reach = form * (1 - f.release() * .94) * (1 - f.disperse());
        if (reach < .08) return;
        int count = decorate ? f.style().arcs() : Math.min(3, f.style().arcs());
        for (int i = 0; i < count; i++) {
            double a = i * (Math.PI * 2 / count) + Math.sin(f.wave()) * .18 + turn;
            double pulse = .5 + .5 * Math.sin(f.wave() * 3 + 4 * i);
            double length = f.style().width() * reach;
            var outward = ray(a).scale(length);
            var tangent = ray(a + Math.PI / 2).scale(length);
            var p = f.cloud().add(outward.scale(.067)).add(0, -.074, 0);
            var q = f.cloud().add(outward.scale(.204)).add(tangent.scale(.067)).add(0, -.106, 0);
            var r = f.cloud().add(outward.scale(.257)).add(tangent.scale(-.012)).add(0, -.082, 0);
            var s = f.cloud().add(outward.scale(.357)).add(tangent.scale(.039)).add(0, -.116, 0);
            var tip = f.cloud().add(outward.scale(.417 + .045 * pulse)).add(0, (.087 - .212 * energy) * reach, 0);
            double w = .019 + .024 * energy;
            double alpha = opacity * (.30 + .33 * pulse + .37 * energy);
            mesh.arc(p, q, w, 0xBEDAFF, alpha);
            mesh.arc(q, r, w, 0xF4F9FF, alpha);
            mesh.arc(r, s, w, w * .7, 0xDAE7FF, alpha);
            mesh.arc(s, tip, w * .7, .003, 0xBDADFF, alpha);
            if (decorate && f.style().power() >= 5 && (i & 1) == 0) {
                var side = r.add(tangent.scale(-.071)).add(0, -.032, 0);
                var fork = side.add(outward.scale(.057)).add(tangent.scale(-.055)).add(0, -.045, 0);
                mesh.arc(r, side, w * .62, 0xC3CFFF, alpha);
                mesh.arc(side, fork, w * .48, .002, 0xACAAFF, alpha);
            }
            if (decorate) {
                double flicker = .014 + energy * .021 * pulse;
                mesh.pixel(q, 0, 0, .003, flicker * 2.5, flicker, 0xB6D8FF, alpha);
                mesh.pixel(q, 0, 0, .004, flicker, flicker * 2.5, 0xF5FCFF, alpha);
            }
        }
    }

    private static void light(StormMesh mesh, StormFrame f, double opacity, double width, double energy) {
        // 由蓝白中心渐变到两翼的紫色云隙，保留阶梯状的暗部轮廓。
        int core = mix(0x6590EF, 0xEBFAFF, energy);
        int edge = mix(0x6352B2, 0x8676F8, energy);
        var center = f.cloud().add(0, -.035, 0);
        double inner = width * (.037 + energy * .053);
        double alpha = opacity * (.50 + energy * .48);
        for (int i = 0; i < 16; i++) {
            var a = ray(i * Math.PI / 8);
            var b = ray((i + 1) * Math.PI / 8);
            var u = center.add(a.scale(inner));
            var v = center.add(b.scale(inner));
            var p = center.add(a.scale(width * .203)).add(0, .009, 0);
            var q = center.add(b.scale(width * .203)).add(0, .009, 0);
            double radius = width * (.395 + .046 * Math.sin(i * 2.1 + f.wave()));
            mesh.face(center, u, v, center, core, alpha);
            mesh.gradient(u, v, q, p, core, edge, alpha, alpha * .72);
            mesh.gradient(p, q, center.add(b.scale(radius)), center.add(a.scale(radius)),
                    edge, 0x5952B3, alpha * .72, 0);
        }
    }

    private static void spiral(StormMesh mesh, Vec3 center, double opacity, double width, double turn) {
        // 三条云带向雷芯卷入。外端抬高融进云块，内缘透出细亮边，与落点的冲击波分开。
        for (int arm = 0; arm < 3; arm++) {
            double start = arm * Math.PI * 2 / 3 - turn;
            var prev = ray(start);
            var a = center.add(prev.scale(width * .048)).add(0, -.192, 0);
            var b = a.add(prev.scale(width * .025));
            for (int i = 1; i <= 18; i++) {
                double t = i / 18.;
                var dir = ray(start + 3.76 * t);
                var c = center.add(dir.scale(width * (.048 + .389 * t))).add(0, -.192 + .145 * t, 0);
                var d = c.add(dir.scale(width * (.025 + .048 * Math.sin(Math.PI * t))));
                double alpha = opacity * (1 - t * t);
                mesh.gradient(a, c, d, b, 0x9588FF, 0x352678, alpha, alpha * .42);
                mesh.arc(a, c, .034 - .024 * t, 0xCAF9FF, alpha);
                a = c;
                b = d;
            }
        }
    }
}
