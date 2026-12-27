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
            // 反弹时拍面立在出牌者和牌摞之间，把数字提到拍沿上方。俯看时给牌背额外留空。
            float pitch = camera.transform(new Vector3f(0, 0, 1)).y;
            float lift = state.labelLift() * (1 - pitch * pitch);
            float unit = style.amount() < 10 ? .019f : .017f;
            float size = Math.min(1.07f, state.size());
            // 只有新的撞击在扣住上限时有扫光。转移和反弹沿用已扣紧的数字。
            if (style.capped() && !ghost) size += .15f * BundlePose.pulse(state.sheen());
            // 束带和纸角弹开时，数字与扣面一起向镜头靠近。按镜头俯角换算顶边高度，
            // 避免靠近后越出普通桌面特效的 1.75 格上界。
            double fan = Math.min(1, state.spread() * 3) * (1 - pitch * pitch);
            double height = .18 + .095 * pitch * pitch;
            double depth = .145 * lift + .09 * fan;
            double front = .105 + .081 * fan;
            double up = Math.sqrt(Math.max(0, 1 - pitch * pitch));
            double top = (height + .125 * lift + 5 * unit * size) * up - (front + depth + .01) * pitch;
            // 俯看传递或反弹时，更靠近镜头的金属扣可能高于牌数。两块字牌一起限高。
            boolean showClasp = style.capped() && !ghost && state.split() <= .43f;
            double claspFront = .226 + Math.max(0, .096 * up * up - depth);
            if (showClasp) {
                double scale = 1 + .12 * state.tremor();
                double edge = .125 * lift - .008 + .12 * state.split() + .059 * scale;
                top = Math.max(top, edge * up - (depth + claspFront + .012 * scale) * pitch);
            }
            pose.translate(center.x, Math.min(center.y, 1.748 - top), center.z);
            pose.mulPose(camera);
            pose.scale(-1, -1, 1);
            pose.translate(0, -.125 * lift, -depth);
            if (showClasp) clasp(mesh, state, claspFront);
            pose.translate(0, -height, -front);
            pose.scale(size, size * state.flip(), size);
            double width = (style.number().length() * 6 - 1) * unit;
            if (!ghost) {
                var backing = mesh.fade(1 - state.split() * 3);
                plate(backing, width + .061, 7 * unit + .046, .003, 0x251826);
                plate(backing, width + .051, 7 * unit + .036, 0, INK);
                backing.xy(0, -3.5 * unit - .012, -.002, width + .018, .006,
                        style.capped() ? HONEY : 0x96644F);
                backing.xy(0, 3.5 * unit + .011, -.002, width + .018, .011, edge(color));
                text(mesh, style.number(), unit, .007, -.004, 0x862D28, state.split());
            }
            text(mesh, style.number(), unit, 0, -.007, ghost ? HONEY : style.rgb(), state.split());
        } finally {
            pose.popPose();
        }
    }

    private static void clasp(PenaltyMesh mesh, BundlePose state, double front) {
        var pose = mesh.pose();
        pose.pushPose();
        try {
            mesh = mesh.fade(1 - state.split() / .43);
            pose.translate(.16 * state.split(), .008 - .12 * state.split(), -front);
            // 搭扣独立扣紧。旋转数字时不压扁 MAX。
            float size = 1 + .12f * state.tremor();
            pose.scale(size, size, size);
            plate(mesh, .256, .118, 0, 0x2B2734);
            plate(mesh, .244, .105, -.003, 0x8E9FB6);
            mesh.xy(0, -.015, -.004, .241, .048, 0xBBD4DD);
            mesh.xy(0, -.043, -.006, .219, .014, 0xF6FFFF);
            mesh.xy(0, .043, -.006, .219, .015, 0x586B7F);
            // 先从两侧合拢，再随断带松脱。搭扣的内缘始终在 MAX 字模外。
            double gap = .053 * (1 - state.flip()) + .12 * state.split();
            for (int side = -1; side <= 1; side += 2) {
                double x = side * (.119 + gap);
                mesh.xy(x, 0, -.007, .040, .078, 0x39262B);
                mesh.xy(x, 0, -.008, .031, .070, 0xBE6A22);
                mesh.xy(x, -.024, -.009, .031, .014, HONEY);
                mesh.xy(x, 0, -.010, .019, .025, 0x574131);
                mesh.xy(x, -.003, -.011, .012, .013, CREAM);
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
