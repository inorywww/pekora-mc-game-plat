package dev.gameplat.engine.room;

import dev.gameplat.engine.GameDefinition;
import dev.gameplat.engine.GameId;
import dev.gameplat.engine.games.colorcards.rules.ColorCards;
import dev.gameplat.engine.games.doudizhu.Doudizhu;
import org.junit.Test;

import java.util.List;
import java.util.UUID;

import static dev.gameplat.engine.room.GameRoom.JoinResult.*;
import static org.junit.Assert.*;

public class GameRoomTest {
    private static final UUID A = new UUID(0, 1);
    private static final UUID B = new UUID(0, 2);
    private static final UUID C = new UUID(0, 3);
    private final GameRoom room = new GameRoom(ColorCards.GAME, 4);

    @Test
    public void changingChairsPreservesHostOrderSeatIdsAndReadiness() {
        room.join(A, 3);
        room.join(B, 0);
        room.setReady(B, true);
        assertTrue(room.changeChair(A, 1));
        assertTrue(room.changeChair(B, 3));
        assertEquals(List.of(new GameRoom.Member(A, 1, 0), new GameRoom.Member(B, 3, 1)), room.members());
        assertEquals(A, room.host().orElseThrow());
        assertTrue(room.isReady(B));
        assertEquals(GameRoom.StartCheck.ALLOWED, room.checkStart(A));
        assertEquals(JOINED, room.join(C, 0));
        room.leave(A);
        assertEquals(B, room.host().orElseThrow());
    }

    @Test
    public void rejectedChairChangesLeaveRoomUntouched() {
        room.join(A, 0);
        room.join(B, 1);
        room.setReady(B, true);
        var before = room.members();
        for (int target : new int[]{-1, 0, 1, 4}) assertFalse(room.changeChair(B, target));
        assertFalse(room.changeChair(C, 2));
        assertEquals(before, room.members());
        assertTrue(room.isReady(B));
    }

    @Test
    public void allTwoThreeAndFourChairLayoutsWork() {
        for (int mask = 0; mask < 16; mask++) {
            if (Integer.bitCount(mask) < 2) continue;
            GameRoom lobby = new GameRoom(ColorCards.GAME, 4);
            for (int chair = 3; chair >= 0; chair--) {
                if ((mask & (1 << chair)) == 0) continue;
                assertEquals(JOINED, lobby.join(new UUID(0, chair), chair));
            }
            assertEquals(Integer.bitCount(mask), lobby.members().size());
            assertEquals(lobby.members().size(), lobby.members().stream()
                    .map(GameRoom.Member::seatId).distinct().count());
        }
    }

    @Test
    public void rejectedActionsLeaveBindingsUnchanged() {
        assertEquals(JOINED, room.join(A, 3));
        assertEquals(ALREADY_SEATED, room.join(A, 0));
        assertEquals(CHAIR_TAKEN, room.join(B, 3));
        assertEquals(INVALID_CHAIR, room.join(B, -1));
        assertEquals(INVALID_CHAIR, room.join(B, 4));
        assertFalse(room.leave(B));
        assertEquals(List.of(new GameRoom.Member(A, 3, 0)), room.members());
    }

    @Test
    public void hostFollowsArrivalEvenAfterRejoining() {
        room.join(A, 3);
        room.join(B, 2);
        room.join(C, 0);
        assertEquals(A, room.host().orElseThrow());
        assertTrue(room.leave(A));
        assertEquals(JOINED, room.join(A, 1));
        assertEquals(B, room.host().orElseThrow());
        assertEquals(List.of(new GameRoom.Member(B, 2, 1), new GameRoom.Member(C, 0, 2),
                new GameRoom.Member(A, 1, 0)), room.members());
        room.leave(B);
        assertEquals(C, room.host().orElseThrow());
    }

    @Test
    public void emptyRoomStartsFreshAndSnapshotsStayIndependent() {
        assertTrue(room.host().isEmpty());
        room.join(A, 1);
        var snapshot = room.members();
        assertThrows(UnsupportedOperationException.class, snapshot::clear);
        room.leave(A);
        assertFalse(room.leave(A));
        assertTrue(room.host().isEmpty());
        assertTrue(room.members().isEmpty());
        assertEquals(1, snapshot.size());
        assertEquals(JOINED, room.join(B, 1));
        assertEquals(B, room.host().orElseThrow());
        assertEquals(0, room.members().get(0).seatId());
    }

    @Test
    public void doudizhuFullRoomAllowsChairChangesButNeverAFourthMember() {
        var lobby = new GameRoom(Doudizhu.GAME, 4);
        assertEquals(JOINED, lobby.join(A, 3));
        assertEquals(JOINED, lobby.join(B, 0));
        assertFalse(lobby.setReady(A, true));
        assertTrue(lobby.setReady(B, true));
        assertEquals(GameRoom.StartCheck.INVALID_PLAYER_COUNT, lobby.checkStart(A));
        assertEquals(JOINED, lobby.join(C, 1));
        assertEquals(GameRoom.StartCheck.WAITING_FOR_PLAYERS, lobby.checkStart(A));
        assertTrue(lobby.setReady(C, true));
        assertEquals(GameRoom.StartCheck.ALLOWED, lobby.checkStart(A));
        long revision = lobby.startRevision();
        assertEquals(FULL, lobby.join(new UUID(0, 4), 2));
        assertEquals(revision, lobby.startRevision());

        assertTrue(lobby.changeChair(B, 2));
        assertTrue(lobby.changeChair(A, 0));
        assertEquals(List.of(new GameRoom.Member(A, 0, 0), new GameRoom.Member(B, 2, 1),
                new GameRoom.Member(C, 1, 2)), lobby.members());
        assertFalse(lobby.requestStart(A, revision));
        assertEquals(GameRoom.StartCheck.ALLOWED, lobby.checkStart(A));
        assertTrue(lobby.leave(A));
        assertEquals(B, lobby.host().orElseThrow());
        assertFalse(lobby.isReady(B));
        assertTrue(lobby.isReady(C));
        assertEquals(GameRoom.StartCheck.INVALID_PLAYER_COUNT, lobby.checkStart(B));
    }

    @Test
    public void ruleLimitAppliesEvenWithSpareChairs() {
        var two = new GameDefinition(new GameId("pair"), 2, 2);
        assertThrows(IllegalArgumentException.class, () -> new GameRoom(two, 1));
        var lobby = new GameRoom(two, 4);
        assertEquals(JOINED, lobby.join(A, 3));
        assertEquals(JOINED, lobby.join(B, 1));
        assertEquals(FULL, lobby.join(C, 2));
        lobby.leave(B);
        assertEquals(A, lobby.host().orElseThrow());
        assertEquals(JOINED, lobby.join(C, 2));
    }
}
