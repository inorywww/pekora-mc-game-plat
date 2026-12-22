package dev.gameplat.common.client.colorcards.card;

import dev.gameplat.common.client.ui.UiIcon;
import net.minecraft.client.gui.GuiGraphics;

/** 圆环和决策栏共用的像素符号，避免依赖字体是否含特殊图标。 */
public final class EffectIcons {
    private EffectIcons() {}

    /** 与原标记同为 7×9，手牌缺图时也能辨认瓶盖和标签。 */
    public static void drawSoda(GuiGraphics g, int x, int y) {
        if (UiIcon.SODA.draw(g, x - 1, y, 9)) return;
        g.fill(x - 1, y - 1, x + 8, y + 10, 0xEF35211A);
        g.fill(x + 1, y, x + 6, y + 1, 0xFFEE5342);
        g.fill(x + 2, y + 1, x + 5, y + 3, 0xFFFFF1D7);
        g.fill(x + 1, y + 3, x + 6, y + 9, 0xFFF39A23);
        g.fill(x, y + 4, x + 7, y + 8, 0xFFFFF1D7);
        g.fill(x + 2, y + 5, x + 5, y + 7, 0xFFC83631);
    }

    public static void drawReverse(GuiGraphics g, int cx, int cy, boolean clockwise, int spacing) {
        for (int sign : new int[]{-1, 1}) {
            int y = cy + sign * spacing;
            int dx = clockwise ? -sign : sign;
            g.fill(cx - 6, y, cx + 7, y + 2, 0xCD9FFFF0);
            for (int i = 1; i <= 3; i++) {
                int x = cx + dx * (7 - i);
                g.fill(x, y - i, x + 2, y - i + 1, 0xCD9FFFF0);
                g.fill(x, y + 1 + i, x + 2, y + 2 + i, 0xCD9FFFF0);
            }
        }
    }
}
