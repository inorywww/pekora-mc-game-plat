package dev.gameplat.common.client.colorcards.screen;

import dev.gameplat.common.client.colorcards.hand.CardHandLayout;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;

import static dev.gameplat.common.client.colorcards.screen.ScreenStyle.*;

final class HandPageControls {
    private HandPageControls() {}

    static void draw(GuiGraphics g, Font font, CardHandLayout layout) {
        var pages = layout.pages();
        if (pages.count() == 1) return;
        var area = pages.area();
        int end = area.height() - CardHandLayout.BOTTOM_MARGIN;
        int middle = (layout.baseY() + end - font.lineHeight) / 2;
        if (pages.page() > 0) {
            g.fill(0, layout.baseY(), layout.viewportLeft(), end, BG_DARK);
            g.drawCenteredString(font, "<", layout.viewportLeft() / 2, middle, TEXT_GOLD);
        }
        if (pages.page() + 1 < pages.count()) {
            g.fill(layout.viewportRight(), layout.baseY(), area.width(), end, BG_DARK);
            g.drawCenteredString(font, ">", (layout.viewportRight() + area.width()) / 2, middle, TEXT_GOLD);
        }
        int y = area.dotsY();
        for (int i = 0; i < pages.count(); i++) {
            int x = area.width() / 2 + (2 * i - pages.count() + 1) * 5;
            int border = pages.selectedPages().contains(i) ? TEXT_GOLD : 0xCC30291F;
            dot(g, x, y, 3, border);
            dot(g, x, y, 2, pages.page() == i ? 0xFFFAF6E8 : 0xFF77736D);
        }
    }

    private static void dot(GuiGraphics g, int x, int y, int radius, int color) {
        g.fill(x - radius, y - radius + 1, x + radius + 1, y + radius, color);
        g.fill(x - radius + 1, y - radius, x + radius, y + radius + 1, color);
    }
}
