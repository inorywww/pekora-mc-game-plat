package dev.gameplat.engine.games.texasholdem;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.LongSupplier;

/** 牌顶在前。服务端单向消耗同一副牌，烧牌不进入公开视图。 */
final class HoldemDeal {
    private final List<HoldemCard> deck;
    private final Map<Integer, List<HoldemCard>> holes = new HashMap<>();
    private final List<HoldemCard> board = new ArrayList<>(5);
    private final List<HoldemCard> burned = new ArrayList<>(3);
    private final LongSupplier clockMillis;
    private long dealtAtMillis;
    private int cursor;
    private boolean closed;

    HoldemDeal(HoldemSeats seats, int dealer, List<HoldemCard> deck, LongSupplier clockMillis) {
        this.deck = deck;
        this.clockMillis = clockMillis;
        // 两圈都从庄左开始。单挑也由非庄先拿第一张，与小盲归属无关。
        var order = seats.fromDealerLeft(dealer);
        int count = order.size();
        for (int i = 0; i < count; i++) {
            holes.put(order.get(i), List.of(deck.get(i), deck.get(i + count)));
        }
        cursor = count * 2;
        dealtAtMillis = clockMillis.getAsLong();
    }

    void revealNext() {
        revealNext(clockMillis.getAsLong());
    }

    // 同一次操作只取一次服务器时间，避免扣款后再次读钟。
    void revealNext(long now) {
        if (closed || board.size() == 5) throw new IllegalStateException("No further cards to reveal");
        int count = board.isEmpty() ? 3 : 1;
        burned.add(deck.get(cursor++));
        for (int i = 0; i < count; i++) board.add(deck.get(cursor++));
        dealtAtMillis = now;
    }

    void close() {
        closed = true;
    }

    boolean closed() {
        return closed;
    }

    long dealtAtMillis() {
        return dealtAtMillis;
    }

    List<HoldemCard> hole(int seat) {
        var cards = holes.get(seat);
        if (cards == null) throw new IllegalArgumentException("Unknown seat: " + seat);
        return cards;
    }

    List<HoldemCard> deck() {
        return deck;
    }

    int boardSize() {
        return board.size();
    }

    List<HoldemCard> board() {
        return List.copyOf(board);
    }

    List<HoldemCard> burned() {
        return List.copyOf(burned);
    }

    List<HoldemCard> remaining() {
        return List.copyOf(deck.subList(cursor, deck.size()));
    }
}
