package dev.gameplat.common.client.colorcards.screen;

import dev.gameplat.common.client.colorcards.hand.CardHandLayout;
import dev.gameplat.common.client.input.TableScreen;
import dev.gameplat.common.client.ui.UiFrame;
import dev.gameplat.common.client.ui.UiText;
import net.minecraft.client.gui.GuiGraphics;

final class HandPageControls {
    private HandPageControls() {}

    static void draw(GuiGraphics g, CardHandLayout layout) {
        var pages = layout.pages();
        if (pages.count() == 1) return;
        var area = pages.area();
        int end = area.height() - CardHandLayout.BOTTOM_MARGIN;
        int middle = (layout.baseY() + end) / 2;
        if (pages.page() > 0) {
            int down = TableScreen.pressed(g, 0, layout.baseY(), layout.viewportLeft(), end) ? 1 : 0;
            UiFrame.WOOD.draw(g, 0, layout.baseY() + down, layout.viewportLeft(), end - layout.baseY() - down);
            arrow(g, layout.viewportLeft() / 2, middle + down, -1);
        }
        if (pages.page() + 1 < pages.count()) {
            int down = TableScreen.pressed(g, layout.viewportRight(), layout.baseY(), area.width(), end) ? 1 : 0;
            UiFrame.WOOD.draw(g, layout.viewportRight(), layout.baseY() + down,
                    area.width() - layout.viewportRight(), end - layout.baseY() - down);
            arrow(g, (layout.viewportRight() + area.width()) / 2, middle + down, 1);
        }
        int y = area.dotsY();
        for (int i = 0; i < pages.count(); i++) {
            int x = area.width() / 2 + (2 * i - pages.count() + 1) * 5;
            int border = pages.selectedPages().contains(i) ? UiText.HONEY : 0xFF4A291B;
            dot(g, x, y, 3, border);
            dot(g, x, y, 2, pages.page() == i ? UiText.CREAM : 0xFFA47A58);
        }
    }

    private static void arrow(GuiGraphics g, int x, int y, int direction) {
        for (int row = -3; row <= 3; row++) {
            int left = x + direction * (2 - Math.abs(row)) - 1;
            g.fill(left, y + row, left + 2, y + row + 1, UiText.HONEY);
        }
    }

    private static void dot(GuiGraphics g, int x, int y, int radius, int color) {
        g.fill(x - radius, y - radius + 1, x + radius + 1, y + radius, color);
        g.fill(x - radius + 1, y - radius, x + radius, y + radius + 1, color);
    }
}
