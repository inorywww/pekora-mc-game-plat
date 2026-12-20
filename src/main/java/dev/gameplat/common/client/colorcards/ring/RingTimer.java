package dev.gameplat.common.client.colorcards.ring;

import net.minecraft.client.gui.GuiGraphics;

/** 本人看底边，对手和旁观者看头像外沿。只读取公开进度，不影响输入。 */
final class RingTimer {
    private static final int TRACK = 0xCC19202C;

    private RingTimer() {}

    static int tint(long remainingMillis) {
        if (remainingMillis <= 5000) return 0xFFFF6961;
        if (remainingMillis <= 10000) return 0xFFFFBC52;
        return 0xFF86E9DC;
    }

    static int filled(int length, float fraction) {
        return fraction <= 0 ? 0 : Math.max(1, Math.round(length * fraction));
    }

    static void draw(GuiGraphics g, RingLayout layout, RingLayout.Slot slot, TurnProgress progress) {
        int color = tint(progress.remainingMillis());
        if (slot.local()) {
            int width = Math.min(240, g.guiWidth() / 2);
            int x = (g.guiWidth() - width) / 2, y = g.guiHeight() - 5;
            g.fill(x - 1, y - 1, x + width + 1, y + 3, TRACK);
            int len = filled(width, progress.fraction());
            if (len > 0) g.fill(x, y, x + len, y + 2, color);
            return;
        }
        // 方形头像外侧留一像素间隙，从正上方沿顺时针依次填满五段。
        int size = layout.faceSize() + 12;
        int x = slot.x() - size / 2, y = slot.y() - size / 2;
        g.renderOutline(x, y, size, size, TRACK);
        g.renderOutline(x + 1, y + 1, size - 2, size - 2, TRACK);
        int length = filled(4 * size, progress.fraction());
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
