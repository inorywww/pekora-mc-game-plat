package dev.gameplat.common.client.colorcards.card;

import dev.gameplat.common.client.ui.UiIcon;
import net.minecraft.client.gui.GuiGraphics;

/** 圆环和决策栏共用的像素符号，避免依赖字体是否含特殊图标。 */
public final class EffectIcons {
    private EffectIcons() {}

    /** 在与小图标相同的 9×9 范围内保留金色折线。 */
    public static void drawLightning(GuiGraphics g, int x, int y) {
        if (UiIcon.LIGHTNING.draw(g, x - 1, y, 9)) return;
        g.fill(x - 1, y, x + 8, y + 9, 0xEF35244B);
        for (int row = 0; row < 4; row++) {
            int u = x + 4 - row;
            g.fill(u, y + row, u + 3, y + row + 1, 0xFFFFEA73);
            g.fill(u, y + row + 5, u + 2, y + row + 6, 0xFFFFCC31);
        }
        g.fill(x, y + 4, x + 7, y + 5, 0xFFFFDE45);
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
