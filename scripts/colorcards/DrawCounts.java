package dev.gameplat.engine.games.colorcards;

import dev.gameplat.engine.games.colorcards.card.Card;
import dev.gameplat.engine.games.colorcards.card.CardKind;
import java.util.List;
import java.util.function.Supplier;

class DrawCounts {
    int voluntary, forced, timeoutDraws, ordinary, lightning;
    int wheel, wheel0, wheel2, wheel4, wheel8, wheelSodaHits, wheelSodaDraws;
    int peak = DrawTracker.HAND_SIZE;
    int gained, removed;

    // 5.0.1 没有独立展示窗口，也没有公开事件，保留原操作顺序和随机数消耗。
    boolean automatic(ColorCardsRound round) {
        return false;
    }

    <T> T observe(ColorCardsRound round, Supplier<T> operation) {
        return operation.get();
    }

    void verify(ColorCardsRound round, RoundSeats seats) {
        int actual = 0;
        for (int seat : seats.clockwise()) actual += round.handSize(seat);
        int expected = seats.clockwise().size() * DrawTracker.HAND_SIZE + gained - removed;
        if (actual != expected || gained != voluntary + forced + timeoutDraws + ordinary + lightning + wheel) {
            throw new IllegalStateException("Hand conservation mismatch: actual=" + actual + " expected=" + expected);
        }
        round.verifyOwnership();
    }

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
