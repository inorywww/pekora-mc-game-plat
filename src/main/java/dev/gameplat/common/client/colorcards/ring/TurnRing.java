package dev.gameplat.common.client.colorcards.ring;

import dev.gameplat.common.client.ClientColorCards;
import dev.gameplat.common.client.effect.EffectFrame;
import dev.gameplat.common.client.ClientTabletops;
import dev.gameplat.common.client.colorcards.hand.HandSelection;
import dev.gameplat.common.client.colorcards.tabletop.scene.TabletopScene;
import dev.gameplat.common.client.ring.RingLayout;
import dev.gameplat.common.client.ring.RingTimer;
import dev.gameplat.common.client.ring.RingTrack;
import dev.gameplat.common.game.colorcards.view.ColorCardsSnapshot;
import net.minecraft.Util;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;

/** 每个对局界面持有自己的动画，不保存玩家身份或手牌。 */
public final class TurnRing {
    private final RingMotion motion = new RingMotion();

    public void draw(GuiGraphics g, Font font, ColorCardsSnapshot snapshot, HandSelection.Preview play) {
        var seats = RingSeats.from(snapshot);
        var index = seats.indexOfSeat(snapshot.table().orElseThrow().actingSeat());
        if (index.isEmpty()) return;
        var layout = seats.layout(g.guiWidth(), g.guiHeight());
        layout.draw(g, () -> drawRing(g, font, snapshot, play, seats, index.getAsInt(), layout));
    }

    private void drawRing(GuiGraphics g, Font font, ColorCardsSnapshot snapshot, HandSelection.Preview play,
                          RingSeats seats, int index, RingLayout layout) {
        var table = snapshot.table().orElseThrow();
        long now = EffectFrame.time(Util.getMillis());
        // 最新私人快照可能已经换向。桌面和头像在同一帧翻面，倒计时仍由服务端决定。
        var scene = ClientTabletops.alignedScene(snapshot, now);
        boolean clockwise = scene.map(TabletopScene::visualClockwise).orElse(table.clockwise());
        int stamped = scene.map(TabletopScene::stampedSeat).orElse(-1);
        var frame = motion.sample(snapshot.roundId(), index, layout.slots().size(),
                clockwise, table.paused(), now);
        RingTrack.draw(g, layout, frame.arrows(), clockwise);
        if (table.paused()) RingTrack.pause(g, font, layout.center(), seats.attendance());
        if (TurnProgress.highlight(table)) {
            double angle = frame.highlight() * 2 * Math.PI;
            int x = layout.center() - (int) Math.round(Math.sin(angle) * layout.radius());
            int y = layout.center() + (int) Math.round(Math.cos(angle) * layout.radius());
            RingTrack.highlight(g, x, y, layout.faceSize());
        }
        // 预告框在余牌数下方，避免边框穿过两位数和三位数。
        var preview = RingPreview.from(snapshot, seats, play);
        preview.ifPresent(effect -> effect.draw(g, font, layout));
        var progress = ClientColorCards.progress(now);
        var announcement = ClientColorCards.announcement(now);
        var penalty = RingPenalty.from(table, scene);
        var opening = ClientTabletops.openingHands(snapshot, now);
        for (int i = 0; i < layout.slots().size(); i++) {
            var slot = layout.slots().get(i);
            var entry = seats.clockwise().get(i);
            RingPortrait.from(entry).draw(g, font, snapshot.center(), layout, slot);
            if (stamped == entry.seat()) RingBadge.stamp(g, slot, layout.faceSize());
            if (!slot.local() && progress.isPresent() && progress.get().seat() == slot.seat()) {
                var timer = progress.get();
                RingTimer.drawOuter(g, layout, slot, timer.fraction(), timer.remainingMillis());
            }
            var badge = RingBadge.from(entry, table, scene, announcement,
                    ClientTabletops.visibleCount(snapshot, entry, now), opening);
            badge.draw(g, font, slot, layout.faceSize(), ClientColorCards.announcementAge(now));
            if (penalty.seat() == entry.seat() && !(table.paused() && layout.dense())) {
                penalty.draw(g, font, layout, slot, preview.isPresent());
            }
            if (badge.fresh() && !table.paused()) {
                badge.pop(g, slot, layout.faceSize(), ClientColorCards.announcementAge(now));
            }
        }
    }
}
