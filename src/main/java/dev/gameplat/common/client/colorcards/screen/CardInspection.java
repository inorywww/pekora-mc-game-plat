package dev.gameplat.common.client.colorcards.screen;

import dev.gameplat.common.client.colorcards.card.CardFaceRenderer;
import dev.gameplat.common.client.colorcards.hand.CardHandLayout;
import dev.gameplat.engine.games.colorcards.card.CardKind;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;

import java.util.Locale;
import java.util.Objects;

/** 等待时仅放大本人手牌，说明层不改变原始命中区域。 */
final class CardInspection {
    private String hovered;
    private long since;

    void reset() {
        hovered = null;
    }

    boolean showDescription(String id, CardKind kind, long now) {
        if (!Objects.equals(id, hovered)) {
            hovered = id;
            since = now;
        }
        return kind != CardKind.NUMBER && now - since >= 800;
    }

    void draw(GuiGraphics g, Font font, HandPanel.Sample sample) {
        var slots = sample.frame().layout().slots();
        for (int i = 0; i < slots.size(); i++) {
            var slot = slots.get(i);
            if (!slot.card().id().equals(sample.hoveredCardId()) || sample.frame().visuals().get(i).alpha() < 1) continue;
            drawFace(g, font, slot);
            return;
        }
        reset();
    }

    private void drawFace(GuiGraphics g, Font font, CardHandLayout.Slot slot) {
        int w = Math.round(slot.width() * 1.15f);
        int h = Math.round(slot.height() * 1.15f);
        int x = slot.x() - (w - slot.width()) / 2;
        int y = slot.y() - (h - slot.height());
        var card = slot.card();
        CardFaceRenderer.drawCard(g, font, card, x, y, w, h, true, false, 0, true, 1f, 0f);
        if (showDescription(card.id(), card.kind(), net.minecraft.Util.getMillis())) {
            var text = Component.translatable("gui.pekora_game_plat.color_cards.inspect_"
                    + card.kind().name().toLowerCase(Locale.ROOT));
            g.renderTooltip(font, text, x + w / 2, y - font.lineHeight);
        }
    }
}
