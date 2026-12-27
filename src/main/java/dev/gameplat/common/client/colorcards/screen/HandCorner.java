package dev.gameplat.common.client.colorcards.screen;

import dev.gameplat.common.client.ClientColorCards;
import dev.gameplat.common.client.colorcards.tabletop.animation.LastCardFold;
import net.minecraft.client.gui.GuiGraphics;

/** 跟随最后一张实际可见的牌，不按当前页的槽位数猜测报单。 */
final class HandCorner {
    private HandCorner() {}

    static LastCardFold sample(HandPanel.Sample sample, String id) {
        var ids = sample.frame().layout().pages().handIds();
        if (ids.size() != 1 || !ids.contains(id)) {
            return LastCardFold.flatten(ClientColorCards.handArrival().unfoldAge(id, sample.now()));
        }
        var view = sample.snapshot();
        var announcement = ClientColorCards.announcement(sample.now());
        if (announcement.isEmpty() || view.table().orElseThrow().paused()) return LastCardFold.HELD;
        int seat = view.personal().orElseThrow().seat();
        boolean mine = view.seats().stream().anyMatch(e -> e.seat() == seat && e.playerId().equals(announcement));
        return mine ? LastCardFold.announce(ClientColorCards.announcementAge(sample.now())) : LastCardFold.HELD;
    }

    static void draw(GuiGraphics g, HandFace face, LastCardFold fold) {
        int x = face.x(), y = face.y(), w = face.width(), h = face.height();
        if (fold.edge()) {
            g.renderOutline(x - 2, y - 2, w + 4, h + 4, 0xFF924F13);
            g.renderOutline(x - 1, y - 1, w + 2, h + 2, 0xFFFFD043);
        }
        int side = Math.round(Math.min(14, w * .38f) * fold.amount());
        if (side < 1) return;
        // 只占右上角的留白，角标和中心图案不动。两条明暗线表现向内翻的纸边。
        int r = x + w + 1;
        for (int i = 0; i < side; i++) {
            int l = r - side + i;
            g.fill(l, y + i, r, y + i + 1, 0xFF90480F);
            if (r - l > 1) g.fill(l + 1, y + i, r, y + i + 1, 0xFFFFBC29);
            if (r - l > 3) g.fill(l + 2, y + i, r - 1, y + i + 1, 0xFFFFE26D);
        }
        if (side >= 11 && fold.edge()) {
            int ink = 0xFF73360D;
            g.fill(r - 4, y + 1, r - 3, y + 6, ink);
            g.fill(r - 5, y + 2, r - 4, y + 3, ink);
            g.fill(r - 5, y + 6, r - 2, y + 7, ink);
        }
    }
}
