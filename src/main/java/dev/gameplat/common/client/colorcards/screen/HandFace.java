package dev.gameplat.common.client.colorcards.screen;

import dev.gameplat.common.client.colorcards.card.CardFaceRenderer;
import dev.gameplat.common.client.colorcards.hand.CardHandLayout.Slot;
import dev.gameplat.common.client.colorcards.hand.HandArrival.Visual;
import dev.gameplat.common.client.colorcards.hand.HandSelection;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;

import java.util.List;

/** 放大只作用于绘制。命中、动画和跨页选择仍使用原始槽位。 */
record HandFace(int x, int y, int width, int height, boolean bright, int badge) {
    static HandFace of(Slot slot, boolean choosing, boolean multiple, boolean hover) {
        int w = hover ? Math.round(slot.width() * 1.15f) : slot.width();
        int h = hover ? Math.round(slot.height() * 1.15f) : slot.height();
        return new HandFace(slot.x() - (w - slot.width()) / 2, slot.y() - (h - slot.height()),
                w, h, !choosing || slot.interactive(), multiple ? slot.orderNumber() : 0);
    }

    // 叠牌只保留可读的左上角牌值，避免中间的字被切成半个。
    static boolean covered(List<Slot> slots, int index) {
        if (index + 1 >= slots.size()) return false;
        var slot = slots.get(index);
        var next = slots.get(index + 1);
        int centerY = slot.y() + slot.height() / 2;
        return next.x() > slot.x() && next.x() < slot.x() + slot.width()
                && centerY >= next.y() && centerY < next.y() + next.height();
    }

    void draw(GuiGraphics g, Font font, Slot slot, Visual visual, boolean hover, boolean compact,
              HandSelection.Preview preview) {
        boolean automatic = preview.outcome().automatic().contains(slot.card().id());
        CardFaceRenderer.drawCard(g, font, slot.card(), x, y, width, height, bright || automatic,
                slot.selected(), badge, hover, visual.alpha(), visual.highlight(), compact);
        if (automatic) {
            g.fill(x, y, x + width, y + height, 0x40FFF1A6);
            g.renderOutline(x, y, width, height, 0xFFFFDB79);
        } else if (preview.appendable(slot.card().id())) {
            // 左侧色条即使在最密的叠牌下也能看见。
            g.fill(x + 1, y + 14, x + 4, y + height - 3, 0xFF9FFFF0);
        }
    }
}
