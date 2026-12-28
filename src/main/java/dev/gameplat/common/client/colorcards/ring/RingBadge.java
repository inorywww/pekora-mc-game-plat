package dev.gameplat.common.client.colorcards.ring;

import dev.gameplat.common.client.colorcards.card.EffectIcons;
import dev.gameplat.common.client.colorcards.tabletop.animation.LastCardFold;
import dev.gameplat.common.client.colorcards.tabletop.scene.TabletopScene;
import dev.gameplat.common.client.ring.RingFace;
import dev.gameplat.common.client.ring.RingLayout;
import dev.gameplat.common.client.ui.UiIcon;
import dev.gameplat.common.game.colorcards.view.ColorCardsSnapshot.SeatEntry;
import dev.gameplat.common.game.colorcards.view.ColorCardsTabletop.Hand;
import dev.gameplat.engine.games.colorcards.view.ColorCardsView.Table;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** 余牌与威力标记跟随当前画面，报单事件只影响短暂弹出和金色亮度。 */
record RingBadge(int count, int power, boolean single, boolean fresh) {
    static RingBadge from(SeatEntry entry, Table table, Optional<UUID> announcement) {
        return from(entry, table, Optional.empty(), announcement, entry.remaining(), List.of());
    }

    static int lightningSeat(Table table, Optional<TabletopScene> scene) {
        if (scene.isEmpty()) return table.lightningPower() > 0 ? table.actingSeat() : -1;
        // 传递途中不标记。判定期间仍在目标席，落雷才移除，不能从终值预告命中。
        var held = scene.get().lightning().filter(s -> s.phase() == TabletopScene.LightningPhase.HELD);
        if (held.isPresent()) {
            for (var hand : scene.get().hands()) {
                if (hand.chairIndex() == held.get().chair()) return hand.seat();
            }
        }
        return -1;
    }

    static RingBadge from(SeatEntry entry, Table table, Optional<TabletopScene> scene,
                          Optional<UUID> announcement, int visible, List<Hand> opening) {
        for (var hand : opening) {
            if (hand.seat() == entry.seat()) return new RingBadge(hand.count(), 0, false, false);
        }
        int bolt = entry.seat() == lightningSeat(table, scene)
                ? scene.flatMap(TabletopScene::lightning).map(TabletopScene.LightningState::power)
                    .orElse(table.lightningPower()) : 0;
        boolean justAnnounced = visible == 1 && announcement.isPresent()
                && announcement.equals(entry.playerId());
        return new RingBadge(visible, bolt, visible == 1, justAnnounced);
    }

    static void stamp(GuiGraphics g, RingLayout.Slot slot, int size) {
        int x = slot.x() - size / 2, y = slot.y() - size / 2;
        g.fill(x, y, x + size, y + size, 0xD9FFDBC3);
        g.renderOutline(x - 1, y - 1, size + 2, size + 2, 0xFFB42218);
        if (UiIcon.SKIP.draw(g, x + 1, y + 1, size - 2)) return;
        g.renderOutline(x + 2, y + 2, size - 4, size - 4, 0xFFC51D12);
        for (int i = 2; i < size - 3; i++) g.fill(x + i, y + i, x + i + 2, y + i + 2, 0xFFC51D12);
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

    void draw(GuiGraphics g, Font font, RingLayout.Slot slot, int size, long age) {
        int x = slot.x() - size / 2, y = slot.y() - size / 2;
        int gold = fresh ? 0xFFFFF69C : 0xFFFFCA51;
        if (single()) g.renderOutline(x, y, size, size, gold);
        if (power > 0) {
            String digit = Integer.toString(power);
            int left = slot.x() - (13 + font.width(digit)) / 2;
            int top = y - 13;
            if (!UiIcon.STORM.draw(g, left, top, 12)) EffectIcons.drawLightning(g, left + 2, top + 1);
            // 不给头像再叠一块底板，金色描边数字在晴空和夜色下都可读。
            int tx = left + 13, ty = top + 2;
            g.drawString(font, digit, tx - 1, ty, 0xFF452F17, false);
            g.drawString(font, digit, tx + 1, ty, 0xFF452F17, false);
            g.drawString(font, digit, tx, ty - 1, 0xFF452F17, false);
            g.drawString(font, digit, tx, ty + 1, 0xFF452F17, false);
            g.drawString(font, digit, tx, ty, 0xFFFFD856, false);
        }
        int jump = fresh ? Math.round(3 * LastCardFold.announce(age).lift()) : 0;
        g.pose().pushPose();
        g.pose().translate(0, -jump, 0);
        RingFace.count(g, font, slot, size, count, single() ? gold : 0xFFFFF1D8);
        g.pose().popPose();
    }
}
