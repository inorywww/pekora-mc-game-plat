package dev.gameplat.common.client.colorcards.ring;

import dev.gameplat.common.client.colorcards.card.EffectIcons;
import dev.gameplat.common.client.ui.UiText;
import dev.gameplat.common.game.colorcards.view.ColorCardsSnapshot.SeatEntry;
import dev.gameplat.engine.games.colorcards.view.ColorCardsView.Table;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;

import java.util.Optional;
import java.util.UUID;

/** 所有标记均从同一份快照取得，报单事件只影响短暂弹出和金色亮度。 */
record RingBadge(int count, boolean lightning, boolean fresh) {
    static RingBadge from(SeatEntry entry, Table table, Optional<UUID> announcement) {
        boolean bolt = table.lightningPower() > 0 && entry.seat() == table.actingSeat();
        boolean justAnnounced = entry.remaining() == 1 && announcement.isPresent()
                && announcement.equals(entry.playerId());
        return new RingBadge(entry.remaining(), bolt, justAnnounced);
    }

    boolean single() {
        return count == 1;
    }

    static int popHeight(long age) {
        if (age < 0 || age >= 700) return 0;
        float t = Math.min(1, age / 180f);
        return Math.round((8 + 4 * 4 * t * (1 - t)) * Math.min(1, (700 - age) / 140f));
    }

    void pop(GuiGraphics g, RingLayout.Slot slot, int size, long age) {
        int h = popHeight(age);
        if (!fresh || !single() || h < 3) return;
        int x = slot.x() + size / 2 + 4, y = slot.y() - h;
        g.fill(x, y, x + 6, y + h + 4, 0xFF713815);
        g.fill(x + 1, y + 1, x + 5, y + h - 1, 0xFFFFDB50);
        g.fill(x + 1, y + h + 1, x + 5, y + h + 3, 0xFFFFEDA1);
    }

    void draw(GuiGraphics g, Font font, RingLayout.Slot slot, int size) {
        int x = slot.x() - size / 2, y = slot.y() - size / 2;
        int gold = fresh ? 0xFFFFF69C : 0xFFFFCA51;
        if (single()) g.renderOutline(x, y, size, size, gold);
        if (lightning) EffectIcons.drawSoda(g, x - 3, y - 3);
        String label = Integer.toString(count);
        // 锚定右下角，三位数向左展开，不挤动头像。
        int right = x + size + 5, bottom = y + size + 5;
        int width = font.width(label);
        g.fill(right - width - 5, bottom - 10, right, bottom, 0xFF5A3219);
        g.fill(right - width - 4, bottom - 9, right - 1, bottom - 1, single() ? gold : 0xFFFFF1D8);
        g.drawString(font, label, right - width - 3, bottom - 9, UiText.INK, false);
    }
}
