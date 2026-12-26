package dev.gameplat.common.client.colorcards.ring;

import dev.gameplat.common.client.colorcards.card.EffectIcons;
import dev.gameplat.common.client.colorcards.tabletop.scene.TabletopScene;
import dev.gameplat.common.client.ring.RingFace;
import dev.gameplat.common.client.ring.RingLayout;
import dev.gameplat.common.game.colorcards.view.ColorCardsSnapshot.SeatEntry;
import dev.gameplat.engine.games.colorcards.view.ColorCardsView.Table;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;

import java.util.Optional;
import java.util.UUID;

/** 余牌与持瓶标记跟随当前画面，报单事件只影响短暂弹出和金色亮度。 */
record RingBadge(int count, boolean lightning, boolean fresh) {
    static RingBadge from(SeatEntry entry, Table table, Optional<UUID> announcement) {
        return from(entry, sodaSeat(table, Optional.empty()), announcement, entry.remaining());
    }

    static int sodaSeat(Table table, Optional<TabletopScene> scene) {
        if (scene.isEmpty()) return table.lightningPower() > 0 ? table.actingSeat() : -1;
        // 传递途中无人持瓶。瓶盖判色期间仍在目标席，喷发才移除，不能从终值预告命中。
        var held = scene.get().lightning().filter(s -> s.phase() == TabletopScene.LightningPhase.HELD);
        if (held.isPresent()) {
            for (var hand : scene.get().hands()) {
                if (hand.chairIndex() == held.get().chair()) return hand.seat();
            }
        }
        return -1;
    }

    static RingBadge from(SeatEntry entry, int sodaSeat, Optional<UUID> announcement, int visible) {
        boolean bolt = entry.seat() == sodaSeat;
        boolean justAnnounced = visible == 1 && announcement.isPresent()
                && announcement.equals(entry.playerId());
        return new RingBadge(visible, bolt, justAnnounced);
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
        RingFace.count(g, font, slot, size, count, single() ? gold : 0xFFFFF1D8);
    }
}
