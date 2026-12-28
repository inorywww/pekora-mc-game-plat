package dev.gameplat.engine.games.texasholdem;

import dev.gameplat.engine.room.GameRoom.Member;
import org.junit.Test;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;
import java.util.UUID;
import java.util.stream.IntStream;

import static org.junit.Assert.*;

public class HoldemSeatsTest {
    @Test
    public void everyOccupiedChairPatternRotatesTwiceWithoutMovingPlayers() {
        int patterns = 0;
        for (int mask = 0; mask < 256; mask++) {
            if (Integer.bitCount(mask) < 2) continue;
            patterns++;
            var sorted = new ArrayList<Member>();
            for (int chair = 0; chair < 8; chair++) {
                if ((mask & (1 << chair)) != 0) sorted.add(member(chair));
            }
            var joined = new ArrayList<>(sorted);
            Collections.reverse(joined);
            var seats = new HoldemSeats(joined, new Random(mask));
            joined.clear();
            int n = sorted.size();
            assertEquals(2 * n, seats.handLimit());
            assertEquals(new HoldemSeats(sorted, new Random(mask)).dealer(1), seats.dealer(1));
            int first = new Random(mask).nextInt(n);
            var dealers = new ArrayList<Integer>();
            for (int hand = 1; hand <= 2 * n; hand++) {
                int index = (first + hand - 1) % n;
                int dealer = seats.dealer(hand);
                dealers.add(dealer);
                assertEquals(sorted.get(index).seatId(), dealer);
                assertEquals(sorted.get((index + 1) % n).seatId(), seats.next(dealer));
                assertEquals(sorted, seats.members());
            }
            for (Member m : sorted) assertEquals(2, Collections.frequency(dealers, m.seatId()));
            assertThrows(IllegalArgumentException.class, () -> seats.dealer(0));
            assertThrows(IllegalArgumentException.class, () -> seats.dealer(2 * n + 1));
            assertThrows(IllegalArgumentException.class, () -> seats.next(-1));
        }
        assertEquals(247, patterns);
    }

    @Test
    public void rejectsInvalidLineupBeforeDrawingDealer() {
        Member a = member(0);
        invalid(List.of());
        invalid(List.of(a));
        invalid(IntStream.range(0, 9).mapToObj(HoldemSeatsTest::member).toList());
        invalid(List.of(a, member(-1)));
        invalid(List.of(a, member(8)));
        invalid(List.of(a, new Member(new UUID(1, 2), 0, 9)));
        invalid(List.of(a, new Member(new UUID(1, 2), 1, a.seatId())));
        invalid(List.of(a, new Member(new UUID(1, 2), 1, -1)));
        invalid(List.of(a, new Member(a.playerId(), 1, 9)));
        invalid(List.of(a, new Member(null, 1, 9)));
    }

    private static Member member(int chair) {
        return new Member(new UUID(0, chair + 1), chair, 42 - chair * 3);
    }

    private static void invalid(List<Member> members) {
        Random random = new Random(11);
        assertThrows(IllegalArgumentException.class, () -> new HoldemSeats(members, random));
        assertEquals(new Random(11).nextLong(), random.nextLong());
    }
}
