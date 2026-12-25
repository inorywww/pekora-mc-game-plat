package dev.gameplat.engine.games.doudizhu.round;

import dev.gameplat.engine.games.doudizhu.DoudizhuSeats;

import java.util.ArrayList;
import java.util.List;
import java.util.OptionalInt;

/** 一次发牌的叫抢进度。前三次沿席序各行动一次，只有首叫者可能得到第四次机会。 */
final class Bidding {
    private final DoudizhuSeats seats;
    private final List<DoudizhuRound.Bid> bids = new ArrayList<>(4);
    private int actor;
    private OptionalInt firstCaller = OptionalInt.empty();
    private OptionalInt candidate = OptionalInt.empty();
    private int multiplier = 1;

    Bidding(DoudizhuSeats seats, int firstSeat) {
        this.seats = seats;
        actor = firstSeat;
    }

    int actor() { return actor; }
    int multiplier() { return multiplier; }
    OptionalInt firstCaller() { return firstCaller; }
    OptionalInt candidate() { return candidate; }
    List<DoudizhuRound.Bid> bids() { return List.copyOf(bids); }

    boolean finished() {
        return bids.size() == 4 || (bids.size() == 3 && multiplier == 1);
    }

    void accept(Action action) {
        bids.add(new DoudizhuRound.Bid(actor, action));
        if (action == Action.CALL) {
            candidate = firstCaller = OptionalInt.of(actor);
        } else if (action == Action.ROB) {
            candidate = OptionalInt.of(actor);
            multiplier *= 2;
        }
        if (!finished()) {
            actor = bids.size() == 3 ? firstCaller.orElseThrow() : seats.next(actor);
        }
    }
}
