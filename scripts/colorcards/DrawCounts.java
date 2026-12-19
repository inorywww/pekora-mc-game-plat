package dev.gameplat.engine.games.colorcards;

import dev.gameplat.engine.games.colorcards.card.Card;
import dev.gameplat.engine.games.colorcards.card.CardKind;
import java.util.List;

class DrawCounts {
    int voluntary, forced, timeoutDraws, ordinary, lightning;
    int peak = DrawTracker.HAND_SIZE;
    int gained, removed;

    void playing(List<Card> hand, List<String> ids) {
        removed += ids.size();
        if (ids.size() != 1) return;
        Card first = hand.stream().filter(c -> c.id().equals(ids.get(0))).findFirst().orElseThrow();
        if (first.kind() == CardKind.CLEAR_COLOR) {
            for (Card c : hand) {
                if (c.kind() == CardKind.NUMBER && c.color() == first.color()) removed++;
            }
        }
    }
}
