package dev.gameplat.common.client.colorcards.screen;

import dev.gameplat.common.client.ClientTabletops;
import dev.gameplat.common.client.colorcards.card.CardFaceRenderer;
import dev.gameplat.common.client.colorcards.hand.HandArea;
import dev.gameplat.common.client.colorcards.tabletop.wheel.WheelMotion;
import dev.gameplat.common.client.effect.EffectFrame;
import dev.gameplat.common.client.ui.LastCardNotice.TopCards;
import dev.gameplat.common.client.ui.TableHud;
import dev.gameplat.common.game.colorcards.view.ColorCardsSnapshot;
import dev.gameplat.engine.games.colorcards.card.CardKind;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;

/** 只读顶牌在等待和操作时使用同一尺寸。沿用原有的转盘避让，其他时候始终居中。 */
record CurrentCard(int left, int width) {
    static CurrentCard layout(int width, int height, boolean aside) {
        int w = TableHud.cardWidth(width, height);
        int offset = aside ? Math.min(width / 2 - w / 2 - 36, height / 5 + w / 2) : 0;
        return new CurrentCard((width - w) / 2 + offset, w);
    }

    int height() { return width * 3 / 2; }

    static int hintY(GuiGraphics g) {
        return TableHud.TOP + layout(g.guiWidth(), g.guiHeight(), false).height() + 8;
    }

    static int choiceHintY(HandArea area) {
        var wheel = area.wheel();
        int top = TableHud.TOP + layout(area.width(), area.height(), false).height() + 8;
        if (wheel.x() - wheel.radius() > area.width() / 2 + 40 || wheel.y() - wheel.radius() > top + 18) {
            return top;
        }
        return wheel.y() + wheel.radius() + 10;
    }

    static TopCards draw(GuiGraphics g, Font font, ColorCardsSnapshot snapshot, long now) {
        var piles = ClientTabletops.visiblePiles(snapshot, EffectFrame.time(now)).orElse(null);
        if (piles == null) return TopCards.NONE;
        boolean wheel = piles.kind() == CardKind.WHEEL
                && snapshot.table().flatMap(t -> t.wheel()).filter(WheelMotion::replacesLabels).isPresent();
        var box = layout(g.guiWidth(), g.guiHeight(), wheel);
        CardFaceRenderer.drawTop(g, font, piles, box.left(), TableHud.TOP, box.width(), box.height());
        return new TopCards(box.left() + box.width(), TableHud.TOP + box.height());
    }
}
