package dev.gameplat.common.client.colorcards.tabletop.wheel;

import dev.gameplat.engine.games.colorcards.rules.Wheel;

import static dev.gameplat.common.client.colorcards.tabletop.wheel.WheelFace.*;

/** 木纹随盘转，黄铜的受光面朝左上。每一段木纹相同，落点揭晓时换格不会让盘框跳位。 */
final class WheelTrim {
    private static final int BRONZE = 0xFFA04B22;
    private static final int AMBER = 0xFFE58825;

    private WheelTrim() {}

    static void rim(WheelFace m, WheelMotion.Frame f) {
        m.ring(38, WheelPlacement.RADIUS, 0, INK);
        // 内外两道黄铜箍包住窄木条，两侧木纹错开，留出铆钉孔。
        m.ring(39, 46.5f, .08f, BRONZE);
        m.ring(40.1f, 45.2f, .13f, 0xFF7B341F);
        for (int i = 0; i < Wheel.SECTORS; i++) {
            float angle = f.angle(i);
            m.arc(40.6f, 44.7f, angle, 44, .19f, 0xFFC96B2B);
            m.arc(43.5f, 44.5f, angle - 3, 31, .26f, MAPLE);
            m.arc(41.2f, 42.2f, angle + 6, 21, .27f, 0xFF8F4120);
            m.arc(41.4f, 42.4f, angle - 11, 7, .27f, 0xFFFFA443);
            m.arc(42.2f, 43.1f, angle - 1, 9, .29f, 0xFFAA4D26);
            double peg = Math.toRadians(angle + WheelMotion.STEP / 2);
            rivet(m, (float) Math.sin(peg) * 42.9f, (float) -Math.cos(peg) * 42.9f);
        }
        m.ring(45.2f, 46.5f, .31f, AMBER);
        m.ring(38.8f, 40, .31f, HONEY);
        m.arc(45.2f, 46.5f, -40, 180, .37f, HONEY);
        m.arc(45.5f, 46.5f, -40, 53, .41f, CREAM);
        m.arc(38.8f, 40, -40, 180, .37f, AMBER);
        m.arc(38.8f, 40, 140, 60, .38f, CREAM);
        if (!f.revealed() && f.clarity() > 0) {
            // 扫光只随公开转速移动。临停时以一致亮度隐去，避免提前照亮中奖格。
            float angle = 70 - f.rotation() * .61f;
            m.arc(45.2f, 46.6f, angle, 36, .48f, mix(f.clarity(), AMBER, CREAM));
            m.arc(43.7f, 46.6f, angle - 11, 6, .51f, mix(f.clarity(), MAPLE, 0xFFFFFFED));
            m.arc(39, 40, angle - 9, 16, .52f, mix(f.clarity(), HONEY, CREAM));
        }
    }

    private static void rivet(WheelFace m, float x, float y) {
        m.box(x, y + .3f, 6.2f, 4.4f, .56f, INK);
        m.box(x, y + .3f, 4.4f, 6.2f, .56f, INK);
        m.box(x, y, 4.4f, 4.4f, .63f, AMBER);
        m.box(x - .3f, y - .3f, 3.4f, 3.4f, .68f, HONEY);
        m.box(x - 1, y - 1, 1.7f, 1.7f, .73f, CREAM);
        m.box(x + .35f, y + .35f, 1.3f, 1.3f, .76f, BRONZE);
    }

    static void pointer(WheelFace m, float kick, float tilt) {
        float y = -51 - 7 * Math.max(0, tilt);
        // 固定支点。指针下缘的暗面跟着尖端一起弹起，阴影止于中奖格的数字上方。
        for (int i = 0; i < 6; i++) {
            float u = i + 2;
            float x = kick * u;
            float tip = y + 2 * u - .36f * kick * u;
            float w = 14 - 2 * i;
            m.box(x + 1.1f, tip + 1.3f, w, 2.1f, 2, 0xFF502227);
            m.box(x, tip, w, 2.1f, 2.25f, INK);
            if (i < 5) {
                m.box(x, tip, w - 4, 2.1f, 2.5f, HONEY);
                m.box(x - (w - 4) / 4, tip, (w - 4) / 2, 2.1f, 2.6f, CREAM);
            }
        }
        m.box(0, y, 15, 8, 2.7f, INK);
        m.box(0, y, 12, 5.5f, 2.8f, AMBER);
        m.box(0, y - 1, 12, 3.5f, 2.9f, CREAM);
        m.box(0, y, 7, 4.6f, 3, BRONZE);
        m.box(0, y, 5, 3, 3.1f, 0xFFDB3C36);
        m.box(-1.3f, y - .65f, 1.4f, 1.4f, 3.2f, 0xFFFFAC76);
    }
}
