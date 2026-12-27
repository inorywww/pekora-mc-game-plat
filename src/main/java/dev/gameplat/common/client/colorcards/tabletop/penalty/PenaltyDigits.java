package dev.gameplat.common.client.colorcards.tabletop.penalty;

import dev.gameplat.common.client.colorcards.tabletop.style.PenaltyStyle;
import dev.gameplat.engine.games.colorcards.card.CardColor;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import static dev.gameplat.common.client.colorcards.tabletop.penalty.PenaltyMesh.*;

/** 5×7 像素数字与单独的铆钉搭扣。坐标与原版名牌一致，向右、向下为正，负 z 接近观察者。 */
final class PenaltyDigits {
    static final String CLASP = "MAX";
    private static final String LETTERS = "+0123456789MAX";
    private static final int[][] FONT = {
            {0, 4, 4, 31, 4, 4, 0}, {14, 19, 19, 21, 25, 25, 14},
            {4, 12, 28, 12, 12, 12, 31}, {30, 3, 3, 14, 24, 24, 31},
            {30, 3, 3, 14, 3, 3, 30}, {6, 14, 22, 22, 31, 6, 6},
            {31, 24, 24, 30, 3, 3, 30}, {14, 24, 24, 30, 19, 19, 14},
            {31, 3, 6, 6, 12, 12, 12}, {14, 19, 19, 14, 19, 19, 14},
            {14, 25, 25, 15, 3, 3, 14}, {17, 27, 31, 21, 17, 17, 17},
            {14, 17, 17, 31, 17, 17, 17}, {17, 17, 10, 4, 10, 17, 17}
    };

    private PenaltyDigits() {}

    static void draw(PenaltyMesh mesh, Quaternionf camera, BundlePose state, PenaltyStyle style,
                     CardColor color, boolean ghost) {
        mesh = mesh.facingCamera();
        var pose = mesh.pose();
        var center = state.center();
        pose.pushPose();
        try {
            pose.translate(center.x, center.y, center.z);
            pose.mulPose(camera);
            pose.scale(-1, -1, 1);
            // 反弹时拍面立在出牌者和牌摞之间，把数字提到拍沿上方。俯看时给牌背额外留空。
            float pitch = camera.transform(new Vector3f(0, 0, 1)).y;
            float lift = state.labelLift() * (1 - pitch * pitch);
            pose.translate(0, -.125 * lift, -.145 * lift);
            if (style.capped() && !ghost) clasp(mesh, state);
            float unit = style.amount() < 10 ? .019f : .017f;
            float size = Math.min(1.07f, state.size());
            pose.translate(0, -.18 - .095 * pitch * pitch, -.052);
            pose.scale(size, size * state.flip(), size);
            double width = (style.number().length() * 6 - 1) * unit;
            if (!ghost) {
                var backing = mesh.fade(1 - state.split() * 3);
                plate(backing, width + .051, 7 * unit + .036, 0, INK);
                backing.xy(0, 3.5 * unit + .011, -.002, width + .018, .011, edge(color));
                text(mesh, style.number(), unit, .007, -.004, 0x862D28, state.split());
            }
            text(mesh, style.number(), unit, 0, -.007, ghost ? HONEY : style.rgb(), state.split());
        } finally {
            pose.popPose();
        }
    }

    private static void clasp(PenaltyMesh mesh, BundlePose state) {
        if (state.split() > .43f) return;
        var pose = mesh.pose();
        pose.pushPose();
        try {
            mesh = mesh.fade(1 - state.split() / .43);
            pose.translate(.16 * state.split(), .008 - .12 * state.split(), -.226);
            // 搭扣独立扣紧。旋转数字时不压扁 MAX。
            float size = 1 + .12f * state.tremor();
            pose.scale(size, size, size);
            plate(mesh, .256, .118, 0, 0x2B2734);
            plate(mesh, .244, .105, -.003, 0x8E9FB6);
            mesh.xy(0, -.038, -.006, .225, .021, 0xF6FFFF);
            mesh.xy(0, .041, -.006, .225, .018, 0x586B7F);
            for (int side = -1; side <= 1; side += 2) {
                mesh.xy(side * .111, 0, -.008, .016, .024, 0x574131);
                mesh.xy(side * .111, -.004, -.010, .011, .011, HONEY);
            }
            text(mesh, CLASP, .011, .005, -.009, 0xD1E6ED, 0);
            text(mesh, CLASP, .011, 0, -.012, 0x251E28, 0);
        } finally {
            pose.popPose();
        }
    }

    private static void plate(PenaltyMesh mesh, double w, double h, double z, int rgb) {
        mesh.xy(0, 0, z, w, h - .022, rgb);
        for (int side = -1; side <= 1; side += 2) {
            mesh.xy(0, side * (h - .011) / 2, z, w - .022, .011, rgb);
        }
    }

    private static void text(PenaltyMesh mesh, String text, double pixel, double y, double z, int rgb, double split) {
        for (int i = 0; i < text.length(); i++) {
            int[] glyph = FONT[LETTERS.indexOf(text.charAt(i))];
            double x = (i - (text.length() - 1) * .5) * (pixel * 6 + split * .14);
            for (int row = 0; row < glyph.length; row++) {
                for (int col = 0; col < 5;) {
                    int start = col++;
                    if ((glyph[row] & (16 >> start)) == 0) continue;
                    while (col < 5 && (glyph[row] & (16 >> col)) != 0) col++;
                    mesh.xy(x + ((start + col) * .5 - 2.5) * pixel, y + (row - 3) * pixel,
                            z, (col - start) * pixel, pixel, rgb);
                }
            }
        }
    }
}
