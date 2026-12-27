package dev.gameplat.common.client.colorcards.card;

import dev.gameplat.common.client.colorcards.hand.CardHandLayout;
import dev.gameplat.common.client.colorcards.hand.HandArea;
import dev.gameplat.common.client.ui.UiFrame;
import net.minecraft.client.gui.GuiGraphics;

/** 与手牌共用缩放和坐标系，底板不参与命中。 */
public final class HandTray {
    private HandTray() {}

    record Bounds(int left, int top, int right, int bottom) {}

    public static int firstRow(CardHandLayout layout) {
        var area = layout.pages().area();
        // 末页只剩一排时靠底。选中、收牌与悬停只抬高牌，避免底板跟着跳动。
        int firstRow = area.baseY();
        if (area.rows() == 2 && layout.slots().size() <= HandArea.capacity(area.width())) {
            firstRow += HandArea.ROW_STEP;
        }
        return firstRow;
    }

    static Bounds bounds(CardHandLayout layout) {
        var area = layout.pages().area();
        int left = area.width(), right = 0;
        for (var slot : layout.slots()) {
            left = Math.min(left, slot.x());
            right = Math.max(right, slot.x() + slot.width());
        }
        int halfDots = layout.pages().count() > 1 ? layout.pages().count() * 5 : 0;
        left = Math.min(left, area.width() / 2 - halfDots);
        right = Math.max(right, area.width() / 2 + halfDots);
        return new Bounds(Math.max(0, left - 7), firstRow(layout) - 6,
                Math.min(area.width(), right + 7), area.progressY() - 2);
    }

    public static int top(CardHandLayout layout) {
        return bounds(layout).top();
    }

    public static void draw(GuiGraphics g, CardHandLayout layout) {
        if (layout.slots().isEmpty()) return;
        var box = bounds(layout);
        UiFrame.COCOA.draw(g, box.left(), box.top(), box.right() - box.left(), box.bottom() - box.top());
    }
}
