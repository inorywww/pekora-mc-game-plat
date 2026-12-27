package dev.gameplat.common.client.colorcards.tabletop.lightning;

import dev.gameplat.common.client.effect.RibbonSection;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

import static dev.gameplat.common.client.colorcards.tabletop.lightning.StormFrame.ray;
import static dev.gameplat.common.client.colorcards.tabletop.lightning.StormFrame.smooth;

/** 云底至席前的一条放电通道。细先导沿主雷路径下行，回击沿原路径增亮，复闪只改变宽度与颜色。 */
final class StrikeBolt {
    // 大折点决定主方向，短折点给雷芯留下不规则棱角。侧向和径向都弯曲，受击席也能看到轮廓。
    private static final double[] SIDE = {0, .09, -.055, -.021, -.148, .068, .011, .199, .082, .116, -.029, .056, 0};
    private static final double[] DEPTH = {0, -.055, .08, -.075, -.035, .047, -.081, -.038, .067, -.091, .04, -.034, 0};
    private static final int[] FORKS = {8, 26, 18};
    private static final int STEPS = (SIDE.length - 1) * 4;

    private StrikeBolt() {}

    static StormMesh draw(StormMesh mesh, StormFrame frame, Vec3 target, StrikePulse pulse, double t,
                          boolean decorate, boolean blocked, Supplier<StormMesh> haloLayer) {
        double light = pulse.light();
        double fade = .36 * (1 - smooth(.30, .69, t)) + .64 * light;
        if (fade < .005 || pulse.reach() <= 0) return haloLayer.get();
        var style = frame.style();
        var radial = ray(frame.angle());
        var across = ray(frame.angle() + Math.PI / 2);
        var path = channel(frame.cloud().add(0, .055, 0), target, radial, across, style.power());
        // 从普通电弧到满威力逐档加粗。满威力亮芯为旧版的 1.85 倍。
        double width = (.0038 + .0031 * style.level()) * (1.20 + .65 * style.level()) * (.38 + .62 * light);
        var strip = RibbonSection.facing(path, mesh.near(), mesh.right(), i -> {
            double taper = i == STEPS ? .57 : 1.08 - .47 * i / STEPS + .13 * Math.sin(i * 2.3);
            // 外晕最宽处为白芯半径的五倍。侧转镜头时尖端也要留在桌布上。
            return Math.min(width * taper, (path[i].y - target.y + .036) / 5);
        });
        double reach = pulse.reach() * STEPS;
        int n = (int) Math.ceil(reach);
        if (pulse.reach() < 1) {
            strip[n] = strip[n - 1].lerp(strip[n], reach - (n - 1));
        }
        int core = pulse.reach() < 1 ? 0xC8DCF4 : 0xFCFDFF;
        for (int i = 1; i <= n; i++) {
            var a = strip[i - 1];
            var b = strip[i];
            mesh.face(a.edge(1), b.edge(1), b.edge(-1), a.edge(-1), core, fade);
        }

        int count = decorate && !blocked ? style.branches() : 0;
        List<StormMesh.Arc> arcs = count == 0 ? List.of() : new ArrayList<>(count * 10);
        for (int i = 0; i < count; i++) {
            // 先导经过分岔点才逐渐点亮该支路，不能在主雷前泄出悬空的分叉。
            double growth = smooth(FORKS[i], FORKS[i] + 10, reach);
            double alpha = fade * growth * (.56 * (1 - smooth(.15, .30, t)) + .82 * light);
            if (alpha > .005) fork(mesh, arcs, path[FORKS[i]], across, radial, i,
                    style.power(), width, alpha, growth, target.y);
        }
        for (var arc : arcs) arc.core(mesh);

        // 远云需要被亮芯挡住。半透明外缘不写深度，主雷和分叉才不会互相截断。
        var glow = haloLayer.get();
        for (int i = 1; i <= n; i++) halo(glow, strip[i - 1], strip[i], fade, decorate);
        for (var arc : arcs) arc.halo(glow);
        return glow;
    }

    // 先确定大折点，再逐次细分。扰动只取决于本次威力与段号，同一次放电的分支不会逐帧乱跳。
    private static Vec3[] channel(Vec3 base, Vec3 target, Vec3 radial, Vec3 across, int power) {
        var path = new Vec3[STEPS + 1];
        path[0] = base;
        path[STEPS] = target;
        double skew = Math.sin(2.14 * power) * .41;
        // 加高后的云底距离接近原来的两倍，横向折点也要拉开，避免雷道近似直线。
        double spread = 1.28 + .10 * (power - 2);
        for (int i = 4; i < STEPS; i += 4) {
            double x = SIDE[i / 4], z = DEPTH[i / 4];
            path[i] = base.lerp(target, (double) i / STEPS)
                    .add(across.scale((.48 * x + skew * z) * spread))
                    .add(radial.scale((.42 * z - skew * x) * spread));
        }
        for (int step = 2; step > 0; step /= 2) {
            for (int i = step; i < STEPS; i += 2 * step) {
                double seed = 3.47 * i + power;
                path[i] = path[i - step].lerp(path[i + step], .5 + .13 * Math.cos(seed))
                        .add(across.scale(.013 * step * Math.sin(2.07 * seed)))
                        .add(radial.scale(.012 * step * Math.cos(3.51 * seed)));
            }
        }
        return path;
    }

    private static void halo(StormMesh mesh, RibbonSection a, RibbonSection b, double fade, boolean decorate) {
        for (int sign = -1; sign <= 1; sign += 2) {
            var midA = a.edge(2.55 * sign);
            var midB = b.edge(2.55 * sign);
            mesh.gradient(a.edge(sign), b.edge(sign), midB, midA, 0xEFF5FF, 0xD3DFFF, .64 * fade, .19 * fade);
            if (decorate) {
                mesh.gradient(midA, midB, b.edge(5 * sign), a.edge(5 * sign), 0xD3DFFF, 0xB1C4E2, .19 * fade, 0);
            }
        }
    }

    private static void fork(StormMesh mesh, List<StormMesh.Arc> arcs, Vec3 from, Vec3 across, Vec3 radial,
                             int index, int power, double width, double alpha, double growth, double floor) {
        // 分叉比主雷更细且长短不一，接近桌面时收尖。
        double reach = (.32 + .13 * (power - 5)) * (1 - .15 * index) * growth;
        double drop = Math.min(from.y - floor - .10, (.88 + .13 * index) * reach);
        var side = across.scale(index % 2 == 0 ? -reach : reach);
        var out = radial.scale((index < 2 ? -.44 : .42) * reach);
        var path = new Vec3[]{
                from,
                from.add(side.scale(.23)).add(out.scale(.22)).add(0, -.08 * drop, 0),
                from.add(side.scale(.37)).add(out.scale(.57)).add(0, -.31 * drop, 0),
                from.add(side.scale(.30)).add(out.scale(.62)).add(0, -.45 * drop, 0),
                from.add(side.scale(.64)).add(out.scale(.56)).add(0, -.52 * drop, 0),
                from.add(side.scale(.70)).add(out.scale(.83)).add(0, -.77 * drop, 0),
                from.add(side).add(out).add(0, -drop, 0)
        };
        // 远席看分叉时过早收尖会变成断续的像素点。保留大半段宽度，末端再快速收拢。
        var strip = RibbonSection.facing(path, mesh.near(), mesh.right(),
                i -> width * 1.95 * (1 - .94 * Math.pow(i / 6.0, 2.4)));
        for (int i = 1; i < strip.length; i++) {
            arcs.add(new StormMesh.Arc(path[i - 1], path[i], strip[i - 1].offset(), strip[i].offset(),
                    i == 1 ? 0xF3F7FF : 0xE6EFFF, alpha));
        }
        if (power >= 6 + index) {
            var b = path[2];
            var joint = b.add(out.scale(.44)).add(0, -.26 * drop, 0);
            var end = joint.add(side.scale(.36)).add(0, -.27 * drop, 0);
            var bend = mesh.normal(b, end).scale(width * .65);
            arcs.add(new StormMesh.Arc(b, joint, mesh.normal(b, joint).scale(width * 1.08), bend, 0xD9E7FA, alpha));
            arcs.add(new StormMesh.Arc(joint, end, bend, Vec3.ZERO, 0xC5D8EF, alpha));
        }
    }
}
