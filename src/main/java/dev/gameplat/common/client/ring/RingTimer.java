package dev.gameplat.common.client.ring;

import net.minecraft.client.gui.GuiGraphics;

/** 对手的头像外沿计时。只读取公开进度，不影响输入。 */
public final class RingTimer {
    static final int TRACK = 0xEB492D23;

    private RingTimer() {}

    static int filled(int length, float fraction) {
        return fraction <= 0 ? 0 : Math.max(1, Math.round(length * fraction));
    }

    static int tint(long remainingMillis) {
        return remainingMillis <= 5000 ? 0xFFFF6033 : 0xFFFFC337;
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
