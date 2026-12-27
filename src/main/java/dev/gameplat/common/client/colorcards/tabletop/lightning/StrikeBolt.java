package dev.gameplat.common.client.colorcards.tabletop.lightning;

import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

import static dev.gameplat.common.client.colorcards.tabletop.lightning.StormFrame.ray;
import static dev.gameplat.common.client.colorcards.tabletop.lightning.StormFrame.smooth;

/** 雷道由云底贯穿到席前。各段共用拐角处的横截面，折角处不再贴方块补缝。 */
final class StrikeBolt {
    // 侧向与径向同时折转，从桌旁和受击席看都能读出锯齿。
    private static final double[] SIDE = {0, .09, -.055, -.021, -.148, .068, .011, .199, .082, .116, -.029, .056, 0};
    private static final double[] DEPTH = {0, -.055, .08, -.075, -.035, .047, -.081, -.038, .067, -.091, .04, -.034, 0};
    private static final int[] FORKS = {2, 7, 4, 8};

    private StrikeBolt() {}

    static void draw(StormMesh mesh, StormFrame frame, Vec3 target, double t, boolean decorate,
                     Supplier<StormMesh> haloLayer) {
        double fade = 1 - smooth(.23, .78, t);
        if (fade < .005) return;
        var style = frame.style();
        var radial = ray(frame.angle());
        var across = ray(frame.angle() + Math.PI / 2);
        var base = frame.cloud().add(0, .04, 0);
        int last = SIDE.length - 1;
        var path = new Vec3[SIDE.length];
        path[0] = base;
        path[last] = target;
        for (int i = 1; i < last; i++) {
            double drift = .018 * Math.sin(12 * t + i * 2.7) * fade;
            path[i] = base.lerp(target, (double) i / last)
                    .add(across.scale(SIDE[i] + drift)).add(radial.scale(DEPTH[i] - .6 * drift));
        }
        // 同威力始终使用相同粗细的主雷。转盘 +8 只影响落点的第二圈。
        double width = (style.capped() ? .051 : .013 + style.power() * .003) * (.32 + .68 * fade);
        var axis = target.subtract(base).cross(mesh.near()).normalize();
        if (axis.lengthSqr() < .01) axis = mesh.right();
        var edges = new Vec3[path.length];
        for (int i = 0; i <= last; i++) {
            // 取前后两点的切线，在近乎沿着雷道看的角度也保持两侧顶点的顺序。
            var tangent = path[Math.min(last, i + 1)].subtract(path[Math.max(0, i - 1)]);
            var side = tangent.cross(mesh.near()).normalize();
            if (side.dot(axis) < 0) side = side.scale(-1);
            double taper = i == last ? .14 : 1.13 - .49 * i / last + .14 * Math.sin(i * 3.7 + t * 9);
            // 整条外晕是白芯半径的五倍。即使相机侧转到极端角度，尖端也要收在桌布上。
            double radius = Math.min(width * taper, (path[i].y - target.y + .036) / 5);
            edges[i] = side.add(axis.scale(.48)).normalize().scale(radius);
        }
        for (int i = 1; i <= last; i++) {
            mesh.face(path[i - 1].add(edges[i - 1]), path[i].add(edges[i]), path[i].subtract(edges[i]),
                    path[i - 1].subtract(edges[i - 1]), 0xFFFFDC, fade);
        }
        int count = decorate ? style.branches() : 0;
        List<StormMesh.Arc> arcs = count == 0 ? List.of() : new ArrayList<>(count * 6);
        for (int i = 0; i < count; i++) {
            fork(mesh, arcs, path[FORKS[i]], across, radial, i, style.power(), width, t);
        }
        for (var arc : arcs) arc.core(mesh);

        // 远云需要被亮芯挡住。半透明外缘不参与深度写入，主雷和侧枝才不会互相截断。
        var glow = haloLayer.get();
        for (int i = 1; i <= last; i++) {
            halo(glow, path[i - 1], path[i], edges[i - 1], edges[i], fade, decorate);
        }
        for (var arc : arcs) arc.halo(glow);
    }

    private static void halo(StormMesh mesh, Vec3 a, Vec3 b, Vec3 u, Vec3 v, double fade, boolean decorate) {
        for (int sign = -1; sign <= 1; sign += 2) {
            var x = a.add(u.scale(sign));
            var y = b.add(v.scale(sign));
            var midA = a.add(u.scale(1.75 * sign));
            var midB = b.add(v.scale(1.75 * sign));
            var rimA = a.add(u.scale(3.3 * sign));
            var rimB = b.add(v.scale(3.3 * sign));
            if (!decorate) {
                mesh.gradient(x, y, rimB, rimA, 0xBCEEFF, 0x6952F3, .87 * fade, 0);
                continue;
            }
            // 连续的白蓝、高饱和蓝紫、余辉三层从内向外衰减，不在主雷上叠加透明面。
            mesh.gradient(x, y, midB, midA, 0xEDFFFF, 0x8BC9FF, fade, .89 * fade);
            mesh.gradient(midA, midB, rimB, rimA, 0x8BC9FF, 0x6550F9, .89 * fade, .36 * fade);
            mesh.gradient(rimA, rimB, b.add(v.scale(5 * sign)), a.add(u.scale(5 * sign)),
                    0x6550F9, 0x7230FD, .36 * fade, 0);
        }
    }

    private static void fork(StormMesh mesh, List<StormMesh.Arc> arcs, Vec3 from, Vec3 across, Vec3 radial,
                             int index, int power, double width, double t) {
        double alpha = 1 - smooth(.16, .62 + .04 * index, t);
        if (alpha < .005) return;
        // 向威力标记一侧分出的细枝只在高处出现，较低的一枝提前收尖。
        int sign = index % 2 == 0 ? -1 : 1;
        double reach = (.32 + .067 * (power - 5)) * (index < 2 ? 1 : .7);
        var side = across.scale(sign * reach);
        var out = radial.scale((index < 2 ? -.37 : .34) * reach);
        var a = from.add(side.scale(.54)).add(out.scale(.26)).add(0, -.16 * reach, 0);
        var b = a.add(side.scale(-.11)).add(out.scale(.39)).add(0, -.17 * reach, 0);
        var c = b.add(side.scale(.42)).add(out.scale(-.22)).add(0, -.09 * reach, 0);
        var tip = from.add(side).add(out).add(0, -.74 * reach, 0);
        // 共用折点截面，防止分叉在转折处露出深色三角缺口。
        var start = mesh.normal(from, a).scale(width * .96);
        var first = mesh.normal(from, b).scale(width * .78);
        var second = mesh.normal(a, c).scale(width * .62);
        var third = mesh.normal(b, tip).scale(width * .40);
        arcs.add(new StormMesh.Arc(from, a, start, first, 0xDBF6FF, alpha));
        arcs.add(new StormMesh.Arc(a, b, first, second, 0xD6ECFF, alpha));
        arcs.add(new StormMesh.Arc(b, c, second, third, 0xCBCEFF, alpha));
        arcs.add(new StormMesh.Arc(c, tip, third, Vec3.ZERO, 0xBFACFF, alpha));
        if (power >= 6 + index) {
            var joint = b.add(out.scale(.35)).add(0, -.18 * reach, 0);
            var end = joint.add(side.scale(.3)).add(0, -.12 * reach, 0);
            var bend = mesh.normal(b, end).scale(width * .27);
            arcs.add(new StormMesh.Arc(b, joint, mesh.normal(b, joint).scale(width * .40), bend, 0xCACDFF, alpha));
            arcs.add(new StormMesh.Arc(joint, end, bend, Vec3.ZERO, 0xCDC0FF, alpha));
        }
    }
}
