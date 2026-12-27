package dev.gameplat.common.client.colorcards.screen;

import dev.gameplat.common.client.ClientTabletops;
import dev.gameplat.common.client.colorcards.card.CardFaceRenderer;
import dev.gameplat.common.client.colorcards.tabletop.wheel.WheelMotion;
import dev.gameplat.common.client.effect.EffectFrame;
import dev.gameplat.common.game.colorcards.view.ColorCardsSnapshot;
import dev.gameplat.engine.games.colorcards.card.CardKind;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;

/** 只读顶牌在等待和操作时使用同一尺寸。转盘升起时让开指针和结果区域。 */
record CurrentCard(int left, int width) {
    static final int TOP = 5;

    static CurrentCard layout(int width, int height, boolean wheel) {
        int growth = Math.max(0, Math.min(8, Math.min((width - 320) / 22, (height - 240) / 30)));
        int w = 32 + 2 * (growth / 2);
        int offset = wheel ? Math.min(width / 2 - w / 2 - 36, height / 5 + w / 2) : 0;
        return new CurrentCard((width - w) / 2 + offset, w);
    }

    int height() { return width * 3 / 2; }

    static int hintY(GuiGraphics g) {
        return TOP + layout(g.guiWidth(), g.guiHeight(), false).height() + 10;
    }

    static void draw(GuiGraphics g, Font font, ColorCardsSnapshot snapshot, long now) {
        var piles = ClientTabletops.visiblePiles(snapshot, EffectFrame.time(now)).orElse(null);
        if (piles == null) return;
        boolean wheel = piles.kind() == CardKind.WHEEL
                && snapshot.table().flatMap(t -> t.wheel()).filter(WheelMotion::replacesLabels).isPresent();
        var box = layout(g.guiWidth(), g.guiHeight(), wheel);
        CardFaceRenderer.drawTop(g, font, piles, box.left(), TOP, box.width(), box.height());
    }
}
