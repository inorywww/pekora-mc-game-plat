package dev.gameplat.common.client.colorcards.tabletop.render;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.gameplat.common.client.ClientColorCards;
import dev.gameplat.common.client.ClientTabletops;
import dev.gameplat.common.client.colorcards.ring.RingPortrait;
import dev.gameplat.common.client.colorcards.screen.MatchDisplay;
import dev.gameplat.common.client.colorcards.tabletop.layout.TabletopLayout;
import dev.gameplat.common.client.colorcards.tabletop.playback.PenaltyLandings;
import dev.gameplat.common.client.colorcards.tabletop.scene.TabletopScene;
import dev.gameplat.common.client.computer.ComputerPortrait;
import dev.gameplat.common.client.effect.EffectFrame;
import dev.gameplat.common.client.effect.LastCardMarker;
import dev.gameplat.common.client.ui.LastCardNotice;
import dev.gameplat.common.game.colorcards.view.ColorCardsSnapshot.SeatEntry;
import dev.gameplat.common.game.colorcards.view.ColorCardsSnapshot.SeatStatus;
import dev.gameplat.common.game.colorcards.view.ColorCardsSnapshot;
import dev.gameplat.common.game.colorcards.view.ColorCardsTabletop.Hand;
import dev.gameplat.common.game.colorcards.view.ColorCardsTabletop;
import dev.gameplat.common.world.table.TableBlockEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.MultiBufferSource;

import javax.annotation.Nullable;

/** 通知和席前桌牌共用同一帧的公开手牌和时钟，不读取角色模型高度。 */
public final class LastCardSeats {
    private LastCardSeats() {}

    static void draw(TableBlockEntity table, TabletopLayout layout, ColorCardsTabletop latest, TabletopScene scene,
                     @Nullable PenaltyLandings landings, long now, PoseStack pose, MultiBufferSource buffers) {
        if (scene.hands().stream().noneMatch(Hand::oneCardLeft)) return;
        var mc = Minecraft.getInstance();
        var view = ClientColorCards.current().orElse(null);
        if (mc.player == null || mc.level == null || view == null || !table.getBlockPos().equals(view.center())
                || !MatchDisplay.participating(view, latest, mc.level.dimension().location(), mc.player.getUUID())) return;
        int self = view.personal().orElseThrow().seat();
        int ownChair = latest.hands().stream().filter(h -> h.seat() == self).findFirst().orElseThrow().chairIndex();
        var chairs = LastCardMarker.visibleChairs(table, ownChair);
        for (var hand : scene.hands()) {
            var seat = seat(view, hand);
            if (seat == null || !chairs.get(hand.chairIndex()) || seat.status() != SeatStatus.SEATED
                    && !table.computerChairs().containsKey(hand.chairIndex())) continue;
            var marker = marker(latest, scene, hand, landings, now, age(view, hand, now));
            if (marker == null) continue;
            var anchor = layout.hand(hand.chairIndex());
            marker.draw(anchor.base(), anchor.outward(), layout.hand(ownChair).outward(),
                    TabletopLayout.CARD_HEIGHT * .65, pose, buffers);
        }
    }

    public static void notices(GuiGraphics g, Font font, ColorCardsSnapshot view, int clearBelow,
                               LastCardNotice.TopCards topCards, long time) {
        var mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null || view.table().orElseThrow().paused()) return;
        long now = EffectFrame.time(time);
        // 有人曾经报过单不代表每一帧都需要再采样一次整桌动画。
        if (!ClientTabletops.announcing(view, now)) return;
        var latest = ClientTabletops.at(view.dimension(), view.center()).orElse(null);
        if (latest == null || !MatchDisplay.participating(view, latest, mc.level.dimension().location(), mc.player.getUUID())
                || !MatchDisplay.mountedHere(mc, view)) return;
        var scene = ClientTabletops.sceneAt(view.dimension(), view.center(), now).orElse(null);
        if (scene == null) return;
        var landings = ClientTabletops.landings(view.dimension(), view.center()).orElse(null);
        int row = 0;
        for (var hand : scene.hands()) {
            var seat = seat(view, hand);
            if (seat == null || seat.status() != SeatStatus.SEATED && seat.status() != SeatStatus.MANAGED) continue;
            var marker = marker(latest, scene, hand, landings, now, age(view, hand, now));
            if (marker == null || !marker.notifying()) continue;
            var face = RingPortrait.from(seat);
            String name = seat.maid() || seat.status() == SeatStatus.MANAGED ? seat.name()
                    : ComputerPortrait.settlementLabel(seat.name());
            LastCardNotice.draw(g, font, clearBelow, topCards, row++, marker, name, seat.seat() == view.personal().orElseThrow().seat(),
                    (x, y, size) -> face.face(g, font, view.center(), x, y, size));
        }
    }

    @Nullable
    private static SeatEntry seat(ColorCardsSnapshot view, Hand hand) {
        if (!hand.oneCardLeft() || hand.operator().isEmpty()) return null;
        for (var seat : view.seats()) {
            if (seat.seat() == hand.seat() && seat.playerId().equals(hand.operator())) return seat;
        }
        return null;
    }

    private static long age(ColorCardsSnapshot view, Hand hand, long now) {
        return !view.table().orElseThrow().paused() && ClientColorCards.sawAnnouncement(hand)
                ? ClientTabletops.lastCardAge(view, hand, now) : LastCardMarker.STEADY;
    }

    @Nullable
    static LastCardMarker marker(ColorCardsTabletop latest, TabletopScene scene, Hand hand,
                                 @Nullable PenaltyLandings landings, long now, long age) {
        if (age < 0 || !hand.oneCardLeft() || scene.roundEndEffect().isPresent()
                || !HandBackRenderer.fold(latest, scene, hand, landings, now).edge()) return null;
        return new LastCardMarker(latest.phase() == ColorCardsTabletop.Phase.PAUSED ? LastCardMarker.STEADY : age);
    }
}
