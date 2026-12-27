package dev.gameplat.common.client.colorcards.tabletop.penalty;

import dev.gameplat.common.client.colorcards.tabletop.style.PenaltyStyle;
import net.minecraft.world.phys.Vec3;

import static dev.gameplat.common.client.colorcards.tabletop.penalty.BundlePose.*;
import static dev.gameplat.common.client.colorcards.tabletop.penalty.PenaltyMesh.*;

/** 在牌摞的局部坐标里绕带。断开后两段带子共用断裂进度，不另起计时。 */
final class BundleStrap {
    private static final int SEAM = 0x782F24;
    private static final int GLINT = 0xFFFEDC;

    private BundleStrap() {}

    static void draw(PenaltyMesh mesh, PenaltyMesh shine, BundlePose state, PenaltyStyle style,
                     double halfDepth, boolean decorate) {
        double width = (style.taut() ? .050 : .062) + state.tremor() * .006;
        double h = style.height() * .5 + .011;
        if (state.split() > 0) {
            unwind(shine, state.split(), h, halfDepth, width, decorate);
            return;
        }
        if (state.bind() <= .02f) return;
        double slack = 1 - state.bind();
        h += slack * .073 + .055 * state.spread();
        double z = halfDepth + .005 + slack * .030 + .037 * state.spread();
        double x = state.tremor() * .012;
        width += .012 * slack;
        mesh = mesh.fade(state.bind());
        int surface = style.taut() ? 0xFF8B27 : HONEY;
        for (int side = -1; side <= 1; side += 2) {
            // 窄边也有厚度，从相邻座位侧看仍有一道亮线。
            mesh.box(x, h * side, 0, width, .011, 2 * z, SEAM, 0xBD551E);
            mesh.box(x, 0, z * side, width, 2 * h, .010, SEAM, SEAM);
            mesh.xz(x, (h + .007) * side, 0, width - .012, 2 * z, surface);
            mesh.xy(x, 0, (z + .007) * side, width - .012, 2 * h, 0xF58922);
            if (!decorate) continue;
            mesh.xz(x - .009, (h + .009) * side, 0, .008, 2 * z, CREAM);
            mesh.xy(x - .009, 0, (z + .009) * side, .008, 2 * h, HONEY);
        }
        if (!decorate || state.sheen() <= 0 || state.sheen() >= 1) return;
        // 高光沿顶边游走，前后窄面同拍扫亮。只在勒紧的瞬间出现。
        var lit = shine.fade(pulse(state.sheen()) * state.bind());
        double travel = 2 * state.sheen() - 1;
        for (int side = -1; side <= 1; side += 2) {
            double y = side * (h + .011);
            double at = travel * (z - .045);
            lit.xz(x, y, at, width, .041, GLINT);
            lit.xz(x, y, at - .035, width, .010, CREAM);
            lit.xy(x, travel * (h - .013), side * (z + .011), width, .024, GLINT);
        }
    }

    private static void unwind(PenaltyMesh shine, float t, double h, double depth, double width, boolean decorate) {
        if (t >= .92f) return;
        var ribbon = shine.fade(1 - smooth((t - .34f) / .58f));
        int steps = decorate ? 14 : 8;
        for (int side = -1; side <= 1; side += 2) {
            Vec3 last = curl(side, 0, t, h, depth);
            // 两条深色包边和亮带共用同一条曲线，转到背面时也没有叠面闪烁。
            for (int i = 1; i <= steps; i++) {
                Vec3 next = curl(side, i / (double) steps, t, h, depth);
                int face = i <= 2 ? GLINT : i % 4 == 1 ? CREAM : HONEY;
                double half = width * .5;
                if (decorate) {
                    strip(ribbon, last, next, -half, -.68 * half, SEAM);
                    strip(ribbon, last, next, .68 * half, half, 0xD75819);
                    half *= .68;
                }
                strip(ribbon, last, next, -half, half, face);
                last = next;
            }
        }
    }

    private static void strip(PenaltyMesh ribbon, Vec3 a, Vec3 b, double left, double right, int color) {
        ribbon.quad(a.add(left, 0, 0), a.add(right, 0, 0), b.add(right, 0, 0), b.add(left, 0, 0), color);
    }

    private static Vec3 curl(int side, double u, float t, double h, double depth) {
        // u=0 为断口，先离开牌背再回卷。横向散开让顺着带子看的座位也能看到两个断头。
        double roll = smooth(t / .67f);
        double angle = (1 - u) * (2.6 + 5.4 * roll);
        double r = (.038 + .036 * u) * roll;
        return new Vec3(side * (.38 * t + .055 * roll * (1 - u)),
                h + .065 * pulse(t) + r * Math.cos(angle) - Math.max(0, u - .72) * h * 5,
                side * (depth * Math.min(1, 1.4 * u) * (1 - roll) + .39 * t + r * Math.sin(angle)));
    }
}
