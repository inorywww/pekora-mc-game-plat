package dev.gameplat.common.client.ring;

import net.minecraft.client.gui.GuiGraphics;

/** 本人使用横条，对手和旁观者看头像外沿。只读取公开进度，不影响输入。 */
public final class RingTimer {
    private static final int TRACK = 0xEB492D23;

    private RingTimer() {}

    static int filled(int length, float fraction) {
        return fraction <= 0 ? 0 : Math.max(1, Math.round(length * fraction));
    }

    static int tint(long remainingMillis) {
        return remainingMillis <= 5000 ? 0xFFFF6033 : 0xFFFFC337;
    }

    public static void drawBar(GuiGraphics g, int y, float fraction, long remainingMillis) {
        int width = Math.min(240, g.guiWidth() / 2);
        int x = (g.guiWidth() - width) / 2;
        g.fill(x - 1, y - 1, x + width + 1, y + 3, TRACK);
        int len = filled(width, fraction);
        if (len > 0) g.fill(x, y, x + len, y + 2, tint(remainingMillis));
    }

    public static void drawOuter(GuiGraphics g, RingLayout layout, RingLayout.Slot slot,
                                 float fraction, long remainingMillis) {
        int color = tint(remainingMillis);
        // 方形头像外侧留一像素间隙，从正上方沿顺时针依次填满五段。
        int size = layout.faceSize() + 12;
        int x = slot.x() - size / 2, y = slot.y() - size / 2;
        g.renderOutline(x, y, size, size, TRACK);
        g.renderOutline(x + 1, y + 1, size - 2, size - 2, TRACK);
        int length = filled(4 * size, fraction);
        if (length <= 0) return;
        g.fill(slot.x(), y, slot.x() + Math.min(length, size / 2), y + 2, color);
        if ((length -= size / 2) <= 0) return;
        g.fill(x + size - 2, y, x + size, y + Math.min(length, size), color);
        if ((length -= size) <= 0) return;
        g.fill(x + size - Math.min(length, size), y + size - 2, x + size, y + size, color);
        if ((length -= size) <= 0) return;
        g.fill(x, y + size - Math.min(length, size), x + 2, y + size, color);
        if ((length -= size) > 0) g.fill(x, y, x + length, y + 2, color);
    }
}
