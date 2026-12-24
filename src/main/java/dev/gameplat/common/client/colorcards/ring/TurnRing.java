package dev.gameplat.common.client.colorcards.ring;

import dev.gameplat.common.client.ClientColorCards;
import dev.gameplat.common.client.colorcards.hand.HandSelection;
import dev.gameplat.common.game.colorcards.view.ColorCardsSnapshot;
import net.minecraft.Util;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;

/** 每个对局界面持有自己的动画，不保存玩家身份或手牌。 */
public final class TurnRing {
    private final RingMotion motion = new RingMotion();

    public void draw(GuiGraphics g, Font font, ColorCardsSnapshot snapshot, HandSelection.Preview play) {
        var table = snapshot.table().orElseThrow();
        var seats = RingSeats.from(snapshot);
        var index = seats.indexOfSeat(table.actingSeat());
        if (index.isEmpty()) return;
        var layout = RingLayout.arrange(seats, g.guiWidth(), g.guiHeight());
        long now = Util.getMillis();
        var frame = motion.sample(snapshot.roundId(), index.getAsInt(), layout.slots().size(),
                table.clockwise(), table.paused(), now);
        RingTrack.draw(g, layout, frame, table.clockwise());
        if (table.paused()) RingTrack.pause(g, font, layout.center(), seats.attendance());
        if (TurnProgress.highlight(table)) RingTrack.highlight(g, layout, frame);
        // 预告框在余牌数下方，避免边框穿过两位数和三位数。
        RingPreview.from(snapshot, seats, play).ifPresent(effect -> effect.draw(g, font, layout));
        var progress = ClientColorCards.progress(now);
        var announcement = ClientColorCards.announcement(now);
        for (int i = 0; i < layout.slots().size(); i++) {
            var slot = layout.slots().get(i);
            var entry = seats.clockwise().get(i);
            RingPortrait.from(entry).draw(g, font, slot, layout.faceSize());
            if (progress.isPresent() && progress.get().seat() == slot.seat()) {
                RingTimer.draw(g, layout, slot, progress.get());
            }
            var badge = RingBadge.from(entry, table, announcement);
            badge.draw(g, font, slot, layout.faceSize());
            if (badge.fresh() && !table.paused()) {
                badge.pop(g, slot, layout.faceSize(), ClientColorCards.announcementAge(now));
            }
        }
    }
}
