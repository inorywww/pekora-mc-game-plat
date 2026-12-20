package dev.gameplat.common.client.colorcards.hand;

import dev.gameplat.engine.games.colorcards.card.Card;
import dev.gameplat.engine.games.colorcards.card.CardKind;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** 只用于本人显示。自动附带的数字牌不占选牌序号，也不随出牌请求发送。 */
public record PlayOutcome(Set<String> automatic, int clearCount, boolean winning) {
    static final PlayOutcome NONE = new PlayOutcome(Set.of(), 0, false);

    public PlayOutcome {
        automatic = Set.copyOf(automatic);
    }

    static PlayOutcome predict(List<Card> hand, List<Card> selected, boolean valid) {
        if (!valid || selected.isEmpty()) return NONE;
        var first = selected.get(0);
        if (first.kind() != CardKind.CLEAR_COLOR) {
            return hand.size() == selected.size() ? new PlayOutcome(Set.of(), 0, true) : NONE;
        }
        var numbers = new HashSet<String>();
        for (Card card : hand) {
            if (card.color() == first.color() && card.kind() == CardKind.NUMBER) numbers.add(card.id());
        }
        int removed = numbers.size() + 1;
        return new PlayOutcome(numbers, removed, removed == hand.size());
    }
}
