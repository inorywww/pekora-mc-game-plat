package dev.gameplat.engine.games.colorcards.ai;

import dev.gameplat.engine.games.colorcards.card.Card;
import dev.gameplat.engine.games.colorcards.card.CardColor;
import dev.gameplat.engine.games.colorcards.event.PublicAction;
import dev.gameplat.engine.games.colorcards.rules.TableColors;
import dev.gameplat.engine.games.colorcards.view.ColorCardsView.Action;
import dev.gameplat.engine.games.colorcards.view.PublicPiles;

import java.util.List;
import java.util.Set;

/** 只包含本席可见的牌、当前合法选项与已公开的桌面。seats 始终按顺时针排列。 */
public record ColorCardsInput(int seat, List<Card> hand, Set<Action> actions, List<Card> playable,
                              boolean combinationsAllowed, List<CardColor> colorChoices,
                              PublicPiles piles, TableColors colors, boolean clockwise, int penalty,
                              int lightningPower, boolean lightningHit, List<SeatCount> seats,
                              List<PublicAction> history) {
    public record SeatCount(int seat, int remaining) {}

    public ColorCardsInput {
        hand = List.copyOf(hand);
        actions = Set.copyOf(actions);
        playable = List.copyOf(playable);
        colorChoices = List.copyOf(colorChoices);
        seats = List.copyOf(seats);
        history = List.copyOf(history);
    }
}
