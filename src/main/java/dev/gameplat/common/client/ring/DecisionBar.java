package dev.gameplat.common.client.ring;

import net.minecraft.client.gui.GuiGraphics;

/** 本席独有的决策读条。锚点在屏幕坐标中给出，手牌的缩放不影响条宽。 */
public record DecisionBar(boolean automatic, long remainingMillis, float fraction) {
    public static final int HAND_SHADE = 0x40808080;
    public static final int HEIGHT = 4;
    public static final int CLEARANCE = HEIGHT + 4;

    public static int hudInset(int height, int hudHeight) {
        return Math.max(24, Math.min(hudHeight, height / 3));
    }

    public int top(int usableBottom, int handTop) {
        return Math.max(0, (automatic ? handTop : usableBottom) - HEIGHT - 2);
    }

    int color() {
        return automatic ? 0xFFFFC337 : RingTimer.tint(remainingMillis);
    }

    public void draw(GuiGraphics g, int usableBottom, int handTop) {
        draw(g, usableBottom, handTop, color());
    }

    public void draw(GuiGraphics g, int usableBottom, int handTop, int tint) {
        int width = Math.min(240, g.guiWidth() / 2);
        int x = (g.guiWidth() - width) / 2;
        int y = top(usableBottom, handTop);
        g.fill(x - 1, y, x + width + 1, y + HEIGHT, RingTimer.TRACK);
        int len = RingTimer.filled(width, fraction);
        if (len > 0) g.fill(x, y + 1, x + len, y + HEIGHT - 1, tint);
    }
}
