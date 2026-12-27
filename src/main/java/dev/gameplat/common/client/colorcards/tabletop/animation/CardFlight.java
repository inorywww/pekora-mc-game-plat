package dev.gameplat.common.client.colorcards.tabletop.animation;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.gameplat.common.client.colorcards.tabletop.layout.TabletopLayout;
import dev.gameplat.common.client.colorcards.tabletop.layout.HandFan;
import dev.gameplat.common.game.colorcards.view.ColorCardsTabletop.Hand;
import dev.gameplat.engine.games.colorcards.event.PublicAction.Played;

import javax.annotation.Nullable;
import java.util.Optional;

/** 移动中的公开牌，隐藏牌仅携带牌背与槽位。 */
public record CardFlight(Hand hand, int slot, int pileSize, Optional<Played> face, FlightKind kind, float progress,
                         int index, int total, boolean straight, boolean winning) {
    public enum FlightKind { DRAW, PLAY, CLEAR_BACK }

    public static CardFlight draw(Hand hand, int slot, int pileSize, float progress) {
        return draw(hand, slot, pileSize, progress, 0, 1);
    }

    public static CardFlight draw(Hand hand, int slot, int pileSize, float progress, int index, int total) {
        return new CardFlight(hand, slot, pileSize, Optional.empty(), FlightKind.DRAW, progress, index, total, false, false);
    }

    public static CardFlight play(Hand hand, int slot, int pileSize, Played face, float progress) {
        return play(hand, slot, pileSize, face, progress, 0, 1, false);
    }

    public static CardFlight play(Hand hand, int slot, int pileSize, Played face, float progress,
                                  int index, int total, boolean straight) {
        return play(hand, slot, pileSize, face, progress, index, total, straight, false);
    }

    public static CardFlight play(Hand hand, int slot, int pileSize, Played face, float progress,
                                  int index, int total, boolean straight, boolean winningPlay) {
        return new CardFlight(hand, slot, pileSize, Optional.of(face), FlightKind.PLAY, progress,
                index, total, straight, winningPlay && index + 1 == total);
    }

    static CardFlight clearBack(Hand hand, int slot, int pileSize, float progress, int index, int extra) {
        return new CardFlight(hand, slot, pileSize, Optional.empty(), FlightKind.CLEAR_BACK, progress, index, extra, false, false);
    }

    public void apply(TabletopLayout layout, PoseStack pose, boolean wheelVisible) {
        apply(layout, pose, wheelVisible, null);
    }

    public void apply(TabletopLayout layout, PoseStack pose, boolean wheelVisible, @Nullable CardMotion.Release release) {
        if (wheelVisible && kind == FlightKind.DRAW) {
            // 转盘出牌的第一批贴摸牌堆一侧飞行，避免从下家看去整排牌背横穿盘心。
            // 只横移弧线中段，起点、落点、高度及飞行时长均不变。
            var delta = layout.stock().anchor().base().subtract(layout.discard().anchor().base());
            double bend = 4 * progress * (1 - progress) * .6;
            var right = layout.hand(hand.chairIndex()).right();
            double side = delta.dot(right);
            // 斜角席与两堆共线时没有天然的侧向分量，固定绕向该席右侧。
            if (Math.abs(side) < 1e-6) side = Math.abs(delta.x);
            pose.translate(right.x * side * bend, 0, right.z * side * bend);
        }
        var motion = motion(layout);
        if (release != null && kind == FlightKind.PLAY) motion = motion.fromScreen(release);
        motion.apply(pose, progress);
    }

    public CardMotion motion(TabletopLayout layout) {
        return switch (kind) {
            case DRAW -> {
                // 可见槽位未满时，逐张飞向其落地瞬间的扇面，避免先飞向整批终态再跳回。
                var arrival = hand.count() <= HandFan.forCount(hand.count()).size()
                        ? new Hand(hand.seat(), hand.chairIndex(), hand.operator(), slot + 1) : hand;
                yield CardMotion.draw(layout, pileSize, arrival, slot).group(index, total, false);
            }
            case PLAY -> CardMotion.play(layout, hand, slot, pileSize).group(index, total, straight, winning);
            case CLEAR_BACK -> CardMotion.clearBack(layout, hand, slot, pileSize, index, total);
        };
    }
}
