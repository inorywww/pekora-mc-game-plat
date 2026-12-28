package dev.gameplat.engine.games.texasholdem;

import dev.gameplat.engine.room.ChairOrder;
import dev.gameplat.engine.room.GameRoom.Member;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.UUID;
import java.util.function.ToIntFunction;

/** 一场只排座、抽庄一次。物理椅号按长桌示意图从 0 开始顺时针编号。 */
final class HoldemSeats {
    static final ChairOrder CHAIRS = new ChairOrder(0, 1, 2, 3, 4, 5, 6, 7);

    private final List<Member> members;
    private final List<Integer> clockwise;
    private final int firstDealerIndex;

    HoldemSeats(List<Member> lineup, Random random) {
        this(lineup, seats -> random.nextInt(seats.size()));
    }

    HoldemSeats(List<Member> lineup, int firstDealer) {
        this(lineup, seats -> seats.indexOf(firstDealer));
    }

    private HoldemSeats(List<Member> lineup, ToIntFunction<List<Integer>> pick) {
        if (lineup.size() < 2 || lineup.size() > CHAIRS.size()) {
            throw new IllegalArgumentException("Expected 2 to 8 players");
        }
        var chairs = new HashSet<Integer>();
        var seats = new HashSet<Integer>();
        var players = new HashSet<UUID>();
        for (Member member : lineup) {
            if (member == null || !CHAIRS.contains(member.chairIndex()) || !chairs.add(member.chairIndex())
                    || member.seatId() < 0 || !seats.add(member.seatId())
                    || member.playerId() == null || !players.add(member.playerId())) {
                throw new IllegalArgumentException("Invalid or duplicate seat assignment");
            }
        }
        members = lineup.stream().sorted(Comparator.comparingInt(m -> CHAIRS.rank(m.chairIndex()))).toList();
        clockwise = members.stream().map(Member::seatId).toList();
        firstDealerIndex = pick.applyAsInt(clockwise);
        if (firstDealerIndex < 0) throw new IllegalArgumentException("Unknown first dealer");
    }

    List<Member> members() {
        return members;
    }

    List<Integer> clockwise() {
        return clockwise;
    }

    int handLimit() {
        return 2 * clockwise.size();
    }

    int dealer(int handNumber) {
        if (handNumber < 1 || handNumber > handLimit()) {
            throw new IllegalArgumentException("Invalid hand number: " + handNumber);
        }
        return clockwise.get((firstDealerIndex + handNumber - 1) % clockwise.size());
    }

    List<Integer> fromDealerLeft(int dealer) {
        var order = new ArrayList<Integer>();
        int seat = dealer;
        do {
            seat = next(seat);
            order.add(seat);
        } while (seat != dealer);
        return List.copyOf(order);
    }

    int next(int seat) {
        int index = clockwise.indexOf(seat);
        if (index < 0) throw new IllegalArgumentException("Unknown seat: " + seat);
        return clockwise.get((index + 1) % clockwise.size());
    }
}
