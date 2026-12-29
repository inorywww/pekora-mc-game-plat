package dev.gameplat.engine.games.texasholdem;

import dev.gameplat.engine.room.GameRoom.Member;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.UUID;
import java.util.function.LongSupplier;

/** 仅测试使用。手写前缀按牌顶到牌底排列，不允许缺牌、重牌或自动替换指定的牌。 */
final class HoldemScenario {
    static final long DEALER_ZERO = 4096L; // 2、4、8 席时首庄均在首把实椅
    static final List<HoldemCard> FOUR_PLAYER_DECK = deck(
            "hearts_10", "clubs_7", "spades_10", "clubs_4",
            "diamonds_3", "hearts_7", "diamonds_8", "hearts_4",
            "spades_5", "clubs_a", "diamonds_k", "spades_q",
            "clubs_5", "hearts_j", "diamonds_5", "clubs_2");

    static Member member(int seat, int chair) {
        return new Member(new UUID(11, seat), chair, seat);
    }

    static final List<Member> FOUR = List.of(member(21, 4), member(37, 7), member(12, 0), member(5, 2));

    static List<HoldemCard> deck(String... prefix) {
        var cards = new ArrayList<HoldemCard>();
        for (String id : prefix) cards.add(HoldemCard.fromId(id));
        for (var card : HoldemCard.deck()) {
            if (!cards.contains(card)) cards.add(card);
        }
        return List.copyOf(cards);
    }

    static HoldemMatch fixed(List<Member> members, List<HoldemCard> deck, LongSupplier clock) {
        return new HoldemMatch(new HoldemSeats(members, new Random(DEALER_ZERO)), () -> deck, clock);
    }

    static final class Clock implements LongSupplier {
        long millis;

        @Override
        public long getAsLong() {
            return millis;
        }
    }

    record Snapshot(HoldemView table, Map<Integer, List<HoldemCard>> holes, List<HoldemCard> burned,
                    List<HoldemCard> remaining, long dealtAt, boolean closed) {}

    static Snapshot snapshot(HoldemMatch match) {
        var table = match.viewFor(null);
        var deal = match.hand().deal();
        var holes = new HashMap<Integer, List<HoldemCard>>();
        for (var row : table.seats()) holes.put(row.seatId(), deal.hole(row.seatId()));
        return new Snapshot(table, Map.copyOf(holes), deal.burned(), deal.remaining(),
                deal.dealtAtMillis(), deal.closed());
    }
}
