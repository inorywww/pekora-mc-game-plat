package dev.gameplat.common.client.colorcards.tabletop.animation;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.gameplat.common.client.colorcards.tabletop.layout.TabletopLayout;
import net.minecraft.core.Direction;
import dev.gameplat.common.game.colorcards.view.ColorCardsTabletop.Hand;
import dev.gameplat.engine.games.colorcards.event.PublicAction.Played;

import java.util.Optional;

/** 移动中的公开牌，隐藏牌仅携带牌背与槽位。 */
public record CardFlight(Hand hand, int slot, int pileSize, Optional<Played> face, FlightKind kind, float progress) {
    public enum FlightKind { DRAW, PLAY, CLEAR_BACK }

    public static CardFlight draw(Hand hand, int slot, int pileSize, float progress) {
        return new CardFlight(hand, slot, pileSize, Optional.empty(), FlightKind.DRAW, progress);
    }

    public static CardFlight play(Hand hand, int slot, int pileSize, Played face, float progress) {
        return new CardFlight(hand, slot, pileSize, Optional.of(face), FlightKind.PLAY, progress);
    }

    static CardFlight clearBack(Hand hand, int slot, int pileSize, float progress) {
        return new CardFlight(hand, slot, pileSize, Optional.empty(), FlightKind.CLEAR_BACK, progress);
    }

    public void apply(TabletopLayout layout, PoseStack pose, boolean wheelVisible) {
        if (wheelVisible && kind == FlightKind.DRAW) {
            // 转盘出牌的第一批贴摸牌堆一侧飞行，避免从下家看去整排牌背横穿盘心。
            // 只横移弧线中段，起点、落点、高度及飞行时长均不变。
            var delta = layout.stock().anchor().base().subtract(layout.discard().anchor().base());
            double bend = 4 * progress * (1 - progress) * .6;
            if (layout.hand(hand.chairIndex()).outward().getAxis() == Direction.Axis.Z) {
                pose.translate(delta.x * bend, 0, 0);
            } else {
                pose.translate(0, 0, delta.z * bend);
            }
        }
        motion(layout).apply(pose, progress);
    }

    public CardMotion motion(TabletopLayout layout) {
        return switch (kind) {
            case DRAW -> CardMotion.draw(layout, pileSize, hand, slot);
            case PLAY -> CardMotion.play(layout, hand, slot, pileSize);
            case CLEAR_BACK -> CardMotion.clearBack(layout, hand, slot, pileSize);
        };
    }
}
