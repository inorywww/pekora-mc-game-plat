package dev.gameplat.common.client.colorcards.screen;

import dev.gameplat.common.client.colorcards.screen.ColorCardsUiLayout.SettlementBox;
import net.minecraft.client.gui.GuiGraphics;

/** 胜者一行的四色折纸印记。先在行底色上扫光，名字与本人高亮不被盖住。 */
final class WinnerSeal {
    private static final int[] COLORS = {0xFFF45941, 0xFFFFC732, 0xFF479FDA, 0xFF64BE53};
    private WinnerSeal() {}

    static int lift(long age) {
        float t = Math.max(0, Math.min(1, age / 160f));
        float bounce = Math.max(0, Math.min(1, (age - 160) / 140f));
        return Math.round(8 * (1 - t * t) + 2 * 4 * bounce * (1 - bounce));
    }

    static int shine(int x, int width, long age) {
        if (age < 100 || age >= 580) return 0;
        float center = (width + 48) * (age - 100) / 480f - 24;
        return Math.max(0, Math.round(130 * (1 - Math.abs(x - center) / 24f)));
    }

    static void draw(GuiGraphics g, SettlementBox box, int top, long age) {
        int left = box.left() + 10;
        int width = box.width() - 18;
        int height = box.rowHeight() - 1;
        if (age >= 100 && age < 580) {
            for (int i = 0; i < width; i += 3) {
                int a = shine(i, width, age);
                if (a > 0) g.fill(left + i, top, left + Math.min(width, i + 3), top + height, a << 24 | 0xFFDF61);
            }
        }
        // 13×10，最窄行也为皇冠留出 15 像素，四个折面分别接续桌面彩带。
        int y = top + box.rowHeight() / 2 - 5 - Math.min(height / 2, lift(age));
        int edge = 0xFF803E1B;
        for (int i = 0; i < 4; i++) {
            int x = left + i * 3;
            int tip = y + (i == 0 || i == 3 ? 1 : 0);
            g.fill(x + 1, tip, x + 3, y + 6, edge);
            g.fill(x, tip + 2, x + 4, y + 8, edge);
            g.fill(x + 1, tip + 1, x + 2, y + 6, 0xFFFFED9A);
            g.fill(x + 1, tip + 2, x + 3, y + 7, COLORS[i]);
            g.fill(x + 1, y + 5, x + 4, y + 7, COLORS[i]);
        }
        g.fill(left + 1, y + 7, left + 12, y + 10, edge);
        g.fill(left + 2, y + 7, left + 11, y + 9, 0xFFFFBD2D);
        g.fill(left + 5, y + 7, left + 8, y + 8, 0xFFFFF7A0);
    }
}
