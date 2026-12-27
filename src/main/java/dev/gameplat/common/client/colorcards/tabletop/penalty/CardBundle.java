package dev.gameplat.common.client.colorcards.tabletop.penalty;

import com.mojang.math.Axis;
import dev.gameplat.common.client.colorcards.tabletop.style.PenaltyStyle;
import dev.gameplat.engine.games.colorcards.card.CardColor;
import net.minecraft.world.phys.Vec3;

import static dev.gameplat.common.client.colorcards.tabletop.penalty.PenaltyMesh.*;

/** 纯几何的悬浮预告，用红白格纹和纸页边缘表现厚度。这里从不访问摸牌堆或个人手牌。 */
final class CardBundle {
    private static final double WIDTH = .222;
    private static final double DEPTH = .316;

    private CardBundle() {}

    static void draw(PenaltyMesh mesh, BundlePose state, PenaltyStyle style, CardColor color, boolean decorate) {
        var pose = mesh.pose();
        var at = state.center();
        pose.pushPose();
        try {
            pose.translate(at.x, at.y, at.z);
            pose.mulPose(Axis.YP.rotationDegrees(state.yaw()));
            pose.mulPose(Axis.XP.rotationDegrees(17 + state.tremor() * 4));
            float sx = state.size() * (1 + state.squash() * .20f);
            float sy = state.size() * (1 - state.squash() * .58f);
            pose.scale(sx, sy, state.size());
            int layers = style.amount();
            double step = style.height() / layers;
            for (int i = 0; i < layers; i++) {
                double f = layers == 1 ? 0 : i / (double) (layers - 1) - .5;
                double offset = state.spread() * f;
                pose.pushPose();
                try {
                    pose.translate(offset * .31, (i + .5 - layers * .5) * step + offset * .13,
                            Math.sin(2.4 * i) * state.spread() * .071);
                    pose.mulPose(Axis.YP.rotation((float) (offset * 1.33)));
                    pose.mulPose(Axis.ZP.rotation((float) (offset * .41)));
                    boolean top = i == layers - 1;
                    page(mesh, step, color, top || state.spread() > .06f, decorate);
                } finally {
                    pose.popPose();
                }
            }
            if (state.split() > 0) looseEnds(mesh, state);
            else if (state.bind() > .02f) strap(mesh, state, style);
        } finally {
            pose.popPose();
        }
    }

    private static void page(PenaltyMesh mesh, double thickness, CardColor color, boolean showFace, boolean decorate) {
        double y = thickness * .5;
        mesh.box(0, 0, 0, WIDTH, thickness - .002, DEPTH, CREAM, 0xE7CAA3);
        // 四个窄边都保留同色印刷线。顶牌的白纸边和格纹各自独占一层深度。
        for (int side = -1; side <= 1; side += 2) {
            mesh.xy(0, -.001, side * (DEPTH * .5 + .001), WIDTH, thickness * .50, edge(color));
            double x = side * (WIDTH * .5 + .001);
            double z = DEPTH * .5;
            double k = thickness * .27;
            mesh.face(x, -k, -z, x, k, -z, x, k, z, x, -k, z, edge(color));
        }
        if (!showFace) return;
        mesh.xz(0, y + .001, 0, WIDTH - .009, DEPTH - .009, 0x9D392B);
        mesh.xz(0, y + .0025, 0, .190, .280, 0xF69780);
        int n = decorate ? 6 : 4;
        int rows = decorate ? 8 : 6;
        double dx = .190 / n, dz = .280 / rows;
        for (int row = 0; row < rows; row++) {
            for (int i = 0; i < n; i++) {
                int shade = (i % 2 == 0) == (row % 2 == 0) ? 0xFFF4D9 : 0xDA4C37;
                mesh.xz((i + .5) * dx - .095, y + .004, (row + .5) * dz - .140,
                        dx - .002, dz - .002, shade);
            }
        }
    }

    private static void strap(PenaltyMesh mesh, BundlePose state, PenaltyStyle style) {
        // 起飞先散开几张牌，再让两端收紧；张力越大，横向伸缩越明显。
        float bound = state.bind();
        mesh = mesh.fade(bound);
        double x = state.tremor() * .012;
        double h = style.height() * .5 + .011 + (1 - bound) * .073;
        double z = DEPTH * .5 + .005 + (1 - bound) * .028;
        double width = (style.taut() ? .048 : .059) + state.tremor() * .006;
        for (int side = -1; side <= 1; side += 2) {
            mesh.xz(x, h * side, 0, width, 2 * z, 0x773129);
            mesh.xy(x, 0, z * side, width, 2 * h, 0x773129);
            mesh.xz(x, (h + .002) * side, 0, width - .012, 2 * z, HONEY);
            mesh.xy(x, 0, (z + .002) * side, width - .012, 2 * h, 0xF58922);
            mesh.xz(x - .009, (h + .004) * side, 0, .008, 2 * z, CREAM);
        }
    }

    private static void looseEnds(PenaltyMesh mesh, BundlePose state) {
        float t = state.split();
        mesh = mesh.fade(1 - BundlePose.smooth(t / .75f));
        for (int side = -1; side <= 1; side += 2) {
            var previous = curl(side, 0, t);
            for (int i = 1; i <= 10; i++) {
                var point = curl(side, i / 10., t);
                mesh.quad(previous.add(-.019, 0, 0), previous.add(.019, 0, 0),
                        point.add(.019, 0, 0), point.add(-.019, 0, 0), HONEY);
                previous = point;
            }
        }
    }

    private static Vec3 curl(int side, double u, double t) {
        double phase = u * 5.4 + t * 8;
        return new Vec3(side * t * .36, .06 + .18 * t * Math.sin(phase),
                side * (.17 * u + .32 * t + .11 * t * Math.cos(phase)));
    }
}
