package dev.gameplat.common.client.colorcards.tabletop.penalty;

import com.mojang.math.Axis;
import dev.gameplat.common.client.colorcards.tabletop.style.PenaltyStyle;
import dev.gameplat.engine.games.colorcards.card.CardColor;

import static dev.gameplat.common.client.colorcards.tabletop.penalty.PenaltyMesh.*;

/** 纯几何的悬浮预告，用红白格纹和纸页边缘表现厚度。这里从不访问摸牌堆或个人手牌。 */
final class CardBundle {
    private static final double WIDTH = .222;
    private static final double DEPTH = .316;

    private CardBundle() {}

    static void draw(PenaltyMesh mesh, BundlePose state, PenaltyStyle style, CardColor color, boolean decorate) {
        var pose = mesh.pose();
        var at = state.center();
        var shine = mesh.facingCamera();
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
                // 两侧纸角交错弹开，收紧后只剩极轻的纸边错位，不在悬停时持续抖动。
                double offset = state.spread() * f;
                double stagger = (i % 2 == 0 ? -1 : 1) * (.002 + .014 * state.spread());
                pose.pushPose();
                try {
                    pose.translate(offset * .31 + stagger, (i + .5 - layers * .5) * step + offset * .13,
                            Math.sin(2.4 * i) * state.spread() * .071);
                    pose.mulPose(Axis.YP.rotation((float) (offset * 1.33)));
                    pose.mulPose(Axis.ZP.rotation((float) (offset * .41)));
                    boolean top = i == layers - 1;
                    page(mesh, step, color, top || state.spread() > .06f, decorate && top, i);
                } finally {
                    pose.popPose();
                }
            }
            BundleStrap.draw(mesh, shine, state, style, DEPTH * .5, decorate);
        } finally {
            pose.popPose();
        }
    }

    private static void page(PenaltyMesh mesh, double thickness, CardColor color, boolean showFace,
                             boolean decorate, int index) {
        double y = thickness * .5;
        mesh.box(0, 0, 0, WIDTH, thickness - .002, DEPTH, CREAM, index % 2 == 0 ? 0xECD2A8 : 0xFFF4DB);
        // 四个窄边都保留同色印刷线。顶牌的白纸边和格纹各自独占一层深度。
        for (int side = -1; side <= 1; side += 2) {
            mesh.xy(0, -.001, side * (DEPTH * .5 + .001), WIDTH - .012, thickness * .50, edge(color));
            double x = side * (WIDTH * .5 + .001);
            double z = DEPTH * .5 - .006;
            double k = thickness * .27;
            mesh.face(x, -k, -z, x, k, -z, x, k, z, x, -k, z, edge(color));
        }
        if (!showFace) return;
        mesh.xz(0, y + .001, 0, WIDTH - .009, DEPTH - .009, 0x9D392B);
        mesh.xz(0, y + .0025, 0, .190, .280, 0xF69780);
        // 细格仅留给最上层，卷开的下层仍显示简化牌背。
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
}
