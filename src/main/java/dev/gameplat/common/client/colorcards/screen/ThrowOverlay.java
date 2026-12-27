package dev.gameplat.common.client.colorcards.screen;

import dev.gameplat.common.client.colorcards.card.CardFaceRenderer;
import dev.gameplat.common.client.colorcards.hand.LocalThrow;
import dev.gameplat.engine.games.colorcards.card.Card;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;

import javax.annotation.Nullable;

/** 手牌托盘在世界层之上。离开托盘后交给世界薄牌模型，不再绘制第二份。 */
final class ThrowOverlay {
    private ThrowOverlay() {}

    static void draw(GuiGraphics g, Font font, @Nullable LocalThrow flight) {
        if (flight == null) return;
        for (int i = flight.sources().size() - 1; i >= 0; i--) {
            var source = flight.sources().get(i);
            float progress = flight.progress(i);
            if (source.origin().isEmpty() || progress >= flight.handoff()) continue;
            var paper = flight.paper(source.origin().get(), progress);
            var face = source.face();
            var card = new Card(face.color(), face.kind(), face.number(), 1);
            int x = Math.round(paper.x() - paper.width() / 2), y = Math.round(paper.y() - paper.height() / 2);
            g.pose().pushPose();
            try {
                g.pose().translate(0, 0, 20);
                CardFaceRenderer.drawCard(g, font, card, x, y, Math.round(paper.width()), Math.round(paper.height()),
                        true, false, 0, false);
            } finally {
                g.pose().popPose();
            }
        }
    }
}
