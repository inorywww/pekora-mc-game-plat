package dev.gameplat.engine.games.doudizhu.round;

import dev.gameplat.engine.games.doudizhu.DoudizhuSeats;
import dev.gameplat.engine.games.doudizhu.cards.PokerCard;
import dev.gameplat.engine.games.doudizhu.cards.PokerDeal;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** 只在发牌、亮底和合法出牌时变更实体牌归属。向调用方提供不可变手牌。 */
final class RoundCards {
    private final Map<Integer, List<PokerCard>> hands = new HashMap<>();
    private final List<PokerCard> originalBottom;
    private final List<PokerCard> played = new ArrayList<>();
    private boolean revealed;

    RoundCards(DoudizhuSeats seats, PokerDeal deal) {
        for (int seat : seats.counterclockwise()) hands.put(seat, deal.hand(seat));
        originalBottom = deal.bottom();
    }

    RoundCards(RoundSnapshot saved) {
        hands.putAll(saved.hands());
        originalBottom = saved.bottom();
        played.addAll(saved.played());
        revealed = saved.turn().isPresent();
    }

    List<PokerCard> hand(int seat) {
        var hand = hands.get(seat);
        if (hand == null) throw new IllegalArgumentException("Unknown seat: " + seat);
        return hand;
    }

    boolean hasPlayed() { return !played.isEmpty(); }
    List<PokerCard> played() { return List.copyOf(played); }
    List<PokerCard> bottom() { return revealed ? originalBottom : List.of(); }
    List<PokerCard> hiddenBottom() { return revealed ? List.of() : originalBottom; }

    void reveal(int landlord) {
        if (revealed) throw new IllegalStateException("Bottom already revealed");
        var hand = new ArrayList<>(hand(landlord));
        hand.addAll(originalBottom);
        hand.sort(PokerCard.HAND_ORDER);
        hands.put(landlord, List.copyOf(hand));
        revealed = true;
    }

    void play(int seat, List<PokerCard> selected) {
        var remaining = new ArrayList<>(hand(seat));
        remaining.removeAll(selected);
        hands.put(seat, List.copyOf(remaining));
        played.addAll(selected);
    }
}
