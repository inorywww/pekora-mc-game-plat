package dev.gameplat.common.client.colorcards.tabletop.animation;

import dev.gameplat.common.client.colorcards.tabletop.layout.TabletopLayout;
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

    public CardMotion motion(TabletopLayout layout) {
        return switch (kind) {
            case DRAW -> CardMotion.draw(layout, pileSize, hand, slot);
            case PLAY -> CardMotion.play(layout, hand, slot, pileSize);
            case CLEAR_BACK -> CardMotion.clearBack(layout, hand, slot, pileSize);
        };
    }
}
