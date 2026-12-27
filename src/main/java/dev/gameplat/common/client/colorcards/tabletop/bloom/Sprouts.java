package dev.gameplat.common.client.colorcards.tabletop.bloom;

import net.minecraft.world.phys.Vec3;

import static dev.gameplat.common.client.colorcards.tabletop.bloom.BloomCanvas.*;

/** 四根藤蔓先贴着桌布生长，末梢抬起后才开花。叶片在各自的生长点展开。 */
final class Sprouts {
    private Sprouts() {}

    static void draw(BloomCanvas canvas, float t, double top) {
        canvas.glow(new Vec3(0, .012, 0), .20 + .94 * ease(.09, .62, t), 0x9929C754);
        for (int i = 0; i < 4; i++) {
            double a = TURN * (i + .5) / 4;
            double phase = t - .034 * i;
            double seed = ease(0, .16, t) * (1 - ease(.25, .51, t));
            if (seed > .01) canvas.leaf(polar(.10 * seed, top + .03, a), a, .12 * seed, 0xFFA7ED52);
            double reach = ease(.05, .49, phase);
            if (reach == 0) continue;
            var p = stem(a, 0);
            for (int j = 1; j <= 20; j++) {
                double node = j / 20.0;
                double u = Math.min(reach, node);
                var next = stem(a, u);
                var side = polar(.037 - .024 * u, 0, a + Math.PI / 2);
                canvas.face(p.subtract(side), next.subtract(side), next.add(side), p.add(side),
                        0xFF238A37, 0xFF81DA38);
                // 末段尚在伸长时不能把叶柄挂在移动的端点上。最后一个节点留给花朵。
                if (j % 4 == 0 && j < 20 && reach > node) {
                    double length = .142 * ease(node, node + .18, reach);
                    double yaw = a + (j % 8 == 0 ? .96 : -.96);
                    if (length > .001) canvas.leaf(next.add(polar(length, .006, yaw)), yaw, length,
                            j % 8 == 0 ? 0xFFB3F44F : 0xFF4EDA65);
                }
                p = next;
                if (u == reach) break;
            }
            double open = ease(.43, .65, phase);
            if (open <= 0) continue;
            canvas.icon(Icon.FLOWER, p, a, .23 * Math.cos(t * 11 + i), .38 * open, (float) open);
            for (int j = 0; j < 3; j++) {
                double drift = ramp(.54 + j * .044, .94, phase);
                if (drift == 0) continue;
                var at = p.add(polar(.21 * drift, .16 * Math.sin(Math.PI * drift), a + j * TURN / 3));
                canvas.spark(at, .035 * Math.sin(Math.PI * drift), 0xF5FFFC8C);
            }
        }
    }

    private static Vec3 stem(double a, double u) {
        return polar(.135 + .84 * u, .034 + .38 * Math.pow(u, 4), a + .23 * Math.sin(TURN * u));
    }
}
