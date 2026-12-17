package dev.gameplat.engine.games.colorcards.card;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public final class DeckOrder {
    private DeckOrder() {}

    // 第一项是牌顶。只接受标准牌组的完整排列，不从外部重建牌面。
    public static List<Card> fromIds(List<String> ids) {
        Map<String, Card> remaining = new HashMap<>();
        for (Card card : StandardDeck.cards()) {
            remaining.put(card.id(), card);
        }
        if (ids.size() != remaining.size()) {
            throw new IllegalArgumentException("Expected " + remaining.size() + " cards");
        }
        List<Card> ordered = new ArrayList<>(ids.size());
        for (String id : ids) {
            Card card = remaining.remove(id);
            if (card == null) {
                throw new IllegalArgumentException("Unknown or duplicate card ID: " + id);
            }
            ordered.add(card);
        }
        return List.copyOf(ordered);
    }
}
