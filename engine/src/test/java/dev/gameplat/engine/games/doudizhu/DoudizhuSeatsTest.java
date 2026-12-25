package dev.gameplat.engine.games.doudizhu;

import dev.gameplat.engine.room.GameRoom;
import dev.gameplat.engine.room.GameRoom.Member;
import org.junit.Test;

import java.util.List;
import java.util.UUID;

import static org.junit.Assert.*;

public class DoudizhuSeatsTest {
    private static final UUID A = new UUID(0, 1);
    private static final UUID B = new UUID(0, 2);
    private static final UUID C = new UUID(0, 3);

    @Test
    public void everyGapAndArrivalOrderUsesFinalChairs() {
        // 每种空位都穷举三个人的六种入座顺序，按物理位置核对每席的下一家。
        for (int a = 0; a < 4; a++) {
            for (int b = 0; b < 4; b++) {
                if (a == b) continue;
                for (int c = 0; c < 4; c++) {
                    if (a == c || b == c) continue;
                    var room = new GameRoom(Doudizhu.GAME, 4);
                    room.join(A, a);
                    room.join(B, b);
                    room.join(C, c);
                    var seats = new DoudizhuSeats(room.members());
                    var chairs = List.of(a, b, c);
                    for (var member : room.members()) {
                        int nextChair = (member.chairIndex() + 3) % 4;
                        if (!chairs.contains(nextChair)) nextChair = (nextChair + 3) % 4;
                        assertEquals(chairs.indexOf(nextChair), seats.next(member.seatId()));
                    }
                }
            }
        }
    }

    @Test
    public void changingChairBeforeStartKeepsLogicalIdsAndOrderIsFrozen() {
        var room = new GameRoom(Doudizhu.GAME, 4);
        room.join(A, 1);
        room.join(B, 0);
        room.join(C, 2);
        assertTrue(room.changeChair(A, 3));
        var seats = new DoudizhuSeats(room.members());
        room.leave(C);
        assertEquals(List.of(0, 2, 1), seats.counterclockwise());
        assertThrows(UnsupportedOperationException.class, seats.counterclockwise()::clear);
        assertThrows(IllegalArgumentException.class, () -> seats.next(3));
    }

    @Test
    public void rejectsWrongPlayerCountAndAmbiguousAssignments() {
        var a = new Member(A, 3, 0);
        var b = new Member(B, 1, 1);
        var c = new Member(C, 0, 2);
        assertThrows(IllegalArgumentException.class, () -> new DoudizhuSeats(List.of(a, b)));
        assertThrows(IllegalArgumentException.class, () -> new DoudizhuSeats(List.of(
                a, b, c, new Member(new UUID(0, 4), 2, 3))));
        for (var invalid : List.of(new Member(C, -1, 2), new Member(C, 4, 2), new Member(C, 3, 2),
                new Member(C, 0, 1), new Member(C, 0, -1), new Member(A, 0, 2), new Member(null, 0, 2))) {
            assertThrows(IllegalArgumentException.class, () -> new DoudizhuSeats(List.of(a, b, invalid)));
        }
    }
}
