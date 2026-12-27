package dev.gameplat.common.client.colorcards.screen;

import dev.gameplat.common.client.colorcards.card.CardFaceRenderer;
import dev.gameplat.common.client.colorcards.hand.CardHandLayout.Slot;
import dev.gameplat.common.client.colorcards.hand.HandArrival.Visual;
import dev.gameplat.common.client.colorcards.hand.HandSelection;
import dev.gameplat.common.client.colorcards.input.CardInputMode;
import dev.gameplat.common.client.ring.DecisionBar;
import dev.gameplat.common.game.colorcards.view.ColorCardsSnapshot;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;

import java.util.List;

/** 放大只作用于绘制。命中、动画和跨页选择仍使用原始槽位。 */
record HandFace(int x, int y, int width, int height, boolean bright, int badge) {
    // 和本人立即执行按钮共用判定。等别人、选色、清空牌自动附带的数字牌都不属于自动倒计时。
    static int waitShade(ColorCardsSnapshot snapshot) {
        return CardInputMode.automatic(snapshot) ? DecisionBar.HAND_SHADE : 0;
    }

    static HandFace of(Slot slot, boolean choosing, boolean multiple, float emphasis) {
        float scale = 1 + emphasis * .08f;
        int w = Math.round(slot.width() * scale);
        int h = Math.round(slot.height() * scale);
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
              HandSelection.Preview preview, int waitShade) {
        boolean automatic = preview.outcome().automatic().contains(slot.card().id());
        if (slot.selected()) {
            g.fill(x + 2, y + 4, x + width + 3, y + height + 5, 0x9027130C);
            g.fill(x + 4, y + height + 5, x + width + 2, y + height + 7, 0x4827130C);
        }
        CardFaceRenderer.drawCard(g, font, slot.card(), x, y, width, height, bright || automatic,
                slot.selected(), badge, hover, visual.alpha(), visual.highlight(), compact);
        if (waitShade != 0) {
            int alpha = Math.round((waitShade >>> 24) * visual.alpha());
            g.fill(x, y, x + width, y + height, (alpha << 24) | (waitShade & 0xFFFFFF));
        }
        if (visual.highlight() > 0 && !slot.selected()) {
            // 两道高光从顶边中央沿牌缘向下滑，避开角标与选牌金边。
            int distance = height + width / 2;
            int head = Math.round(visual.sweep() * distance);
            int tail = Math.max(0, head - distance / 4);
            int color = (Math.round(235 * visual.highlight() * visual.alpha()) << 24) | 0xFFFF91;
            int a = Math.min(width / 2, tail), b = Math.min(width / 2, head);
            if (a < b) {
                g.fill(x + width / 2 - b, y - 2, x + width / 2 - a, y, color);
                g.fill(x + width / 2 + a, y - 2, x + width / 2 + b, y, color);
            }
            if (head > width / 2) {
                int top = y + Math.max(0, tail - width / 2), bottom = y + head - width / 2;
                g.fill(x - 2, top, x, bottom, color);
                g.fill(x + width, top, x + width + 2, bottom, color);
            }
        }
        if (automatic) {
            g.fill(x, y, x + width, y + height, 0x40FFF1A6);
            g.renderOutline(x, y, width, height, 0xFFFFDB79);
        } else if (preview.appendable(slot.card().id())) {
            // 左侧色条即使在最密的叠牌下也能看见。
            g.fill(x + 1, y + 14, x + 4, y + height - 3, 0xFF9FFFF0);
        }
    }
}
