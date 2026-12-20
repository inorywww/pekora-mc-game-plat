package dev.gameplat.common.client.colorcards.ring;

import dev.gameplat.common.game.colorcards.view.ColorCardsSnapshot.SeatEntry;
import dev.gameplat.common.client.colorcards.card.EffectIcons;
import dev.gameplat.engine.games.colorcards.view.ColorCardsView.Table;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;

import java.util.Optional;
import java.util.UUID;

/** 所有标记均从同一份快照取得，报单事件只影响金色亮度。 */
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

    void draw(GuiGraphics g, Font font, RingLayout.Slot slot, int size) {
        int x = slot.x() - size / 2, y = slot.y() - size / 2;
        int gold = fresh ? 0xFFFFF69C : 0xFFFFCA51;
        if (single()) g.renderOutline(x, y, size, size, gold);
        if (lightning) EffectIcons.drawBolt(g, x - 3, y - 3);
        String label = Integer.toString(count);
        // 锚定右下角，三位数向左展开，不挤动头像。
        int right = x + size + 5, bottom = y + size + 5;
        int width = font.width(label);
        g.fill(right - width - 4, bottom - 10, right, bottom, 0xF0191920);
        g.drawString(font, label, right - width - 2, bottom - 9, single() ? gold : 0xFFFAF6EC, false);
    }
}
