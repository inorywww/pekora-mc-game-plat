package dev.gameplat.engine.room;

import dev.gameplat.engine.GameId;
import dev.gameplat.engine.games.colorcards.rules.ColorCards;
import dev.gameplat.engine.GameDefinition;
import org.junit.Test;

import java.util.UUID;

import static dev.gameplat.engine.room.GameRoom.StartCheck.*;
import static org.junit.Assert.*;

public class RoomReadinessTest {
    private static final UUID A = new UUID(0, 1);
    private static final UUID B = new UUID(0, 2);
    private static final UUID C = new UUID(0, 3);
    private static final UUID D = new UUID(0, 4);
    private final GameRoom room = new GameRoom(ColorCards.GAME, 4);

    @Test
    public void fillingSoloChecksSizeAndHostWithoutReservingAnyComputerSeats() {
        room.join(A, 3);
        var before = room.members();
        long revision = room.startRevision();
        assertFalse(room.requestStart(B, revision, 2));
        assertFalse(room.requestStart(A, revision, 1));
        assertFalse(room.requestStart(A, revision, 5));
        assertFalse(room.startAccepted());
        assertEquals(before, room.members());
        assertTrue(room.requestStart(A, revision, 2));
        assertFalse(room.requestStart(A, revision, 4));
        assertEquals(before, room.members());
    }

    @Test
    public void aFriendTakingTheLastSeatRevokesFillEvenAfterLeavingAgain() {
        room.join(A, 0);
        room.join(B, 1);
        assertFalse(room.requestStart(A, room.startRevision(), 3));
        room.setReady(B, true);
        long request = room.startRevision();
        room.join(C, 2);
        assertEquals(INVALID_PLAYER_COUNT, room.checkStart(A, 2));
        assertFalse(room.requestStart(A, request, 3));
        room.leave(C);
        assertFalse(room.requestStart(A, request, 3));
        assertTrue(room.requestStart(A, room.startRevision(), 3));
        assertFalse(room.requestStart(A, room.startRevision()));
        assertTrue(room.isReady(B));
        assertEquals(2, room.members().size());
    }

    @Test
    public void startRequestChecksAuthorityAndConsumesOneOpportunity() {
        room.join(A, 0);
        assertFalse(room.requestStart(A, room.startRevision()));
        room.join(B, 1);
        assertFalse(room.requestStart(A, room.startRevision()));
        room.setReady(B, true);
        long revision = room.startRevision();
        assertFalse(room.requestStart(B, revision));
        assertFalse(room.requestStart(C, revision));
        assertTrue(room.requestStart(A, revision));
        assertFalse(room.requestStart(A, revision));
        assertFalse(room.setReady(B, true));
        assertFalse(room.requestStart(A, room.startRevision()));
        assertTrue(room.startAccepted());
        assertTrue(room.isReady(B));
    }

    @Test
    public void restoringSameReadinessDoesNotReviveEarlierStart() {
        room.join(A, 0);
        room.join(B, 1);
        room.setReady(B, true);
        long old = room.startRevision();
        room.setReady(B, false);
        room.setReady(B, true);
        assertFalse(room.requestStart(A, old));
        assertTrue(room.requestStart(A, room.startRevision()));
        room.resetReadiness();
        assertFalse(room.startAccepted());
        assertFalse(room.requestStart(A, room.startRevision()));
    }

    @Test
    public void chairAndHostChangesInvalidateTheStartOpportunity() {
        room.join(A, 0);
        room.join(B, 1);
        room.setReady(B, true);
        long old = room.startRevision();
        room.changeChair(B, 2);
        assertFalse(room.requestStart(A, old));
        assertTrue(room.requestStart(A, room.startRevision()));
        room.join(C, 1);
        assertFalse(room.startAccepted());
        room.setReady(C, true);
        long beforeTransfer = room.startRevision();
        room.leave(A);
        assertFalse(room.requestStart(B, beforeTransfer));
        assertFalse(room.requestStart(A, room.startRevision()));
        assertTrue(room.requestStart(B, room.startRevision()));
    }

    @Test
    public void onlyHostCanStartAndOnlyGuestsCanReady() {
        assertEquals(NOT_HOST, room.checkStart(A));
        room.join(A, 3);
        assertEquals(INVALID_PLAYER_COUNT, room.checkStart(A));
        room.join(B, 0);
        assertFalse(room.setReady(A, true));
        assertFalse(room.setReady(C, true));
        assertEquals(WAITING_FOR_PLAYERS, room.checkStart(A));
        assertTrue(room.setReady(B, true));
        assertFalse(room.setReady(B, true));
        assertEquals(ALLOWED, room.checkStart(A));
        assertEquals(NOT_HOST, room.checkStart(B));
        assertEquals(NOT_HOST, room.checkStart(C));
        assertTrue(room.setReady(B, false));
        assertFalse(room.setReady(B, false));
        assertEquals(WAITING_FOR_PLAYERS, room.checkStart(A));
    }

    @Test
    public void changesOnlyAffectTheJoiningOrLeavingGuest() {
        room.join(A, 2);
        room.join(B, 0);
        room.setReady(B, true);
        room.join(C, 1);
        assertTrue(room.isReady(B));
        assertEquals(WAITING_FOR_PLAYERS, room.checkStart(A));
        room.setReady(C, true);
        assertEquals(ALLOWED, room.checkStart(A));
        room.join(D, 3);
        assertEquals(WAITING_FOR_PLAYERS, room.checkStart(A));
        room.setReady(D, true);
        assertEquals(ALLOWED, room.checkStart(A));
        room.leave(B);
        assertEquals(ALLOWED, room.checkStart(A));
        room.join(B, 0);
        assertFalse(room.isReady(B));
        assertEquals(WAITING_FOR_PLAYERS, room.checkStart(A));
    }

    @Test
    public void hostTransferPreservesOtherGuestsAndRevokesFormerHost() {
        room.join(A, 3);
        room.join(B, 2);
        room.join(C, 0);
        room.setReady(B, true);
        room.setReady(C, true);
        room.leave(A);
        assertFalse(room.isReady(B));
        assertTrue(room.isReady(C));
        assertEquals(NOT_HOST, room.checkStart(A));
        assertEquals(ALLOWED, room.checkStart(B));
        room.leave(B);
        room.leave(C);
        room.join(A, 0);
        room.join(C, 3);
        assertEquals(WAITING_FOR_PLAYERS, room.checkStart(A));
    }

    @Test
    public void resetRetainsSeatsAndHost() {
        room.join(A, 1);
        room.join(B, 3);
        room.join(C, 0);
        room.setReady(B, true);
        room.setReady(C, true);
        var before = room.members();
        room.resetReadiness();
        assertEquals(before, room.members());
        assertFalse(room.isReady(B));
        assertFalse(room.isReady(C));
        assertEquals(WAITING_FOR_PLAYERS, room.checkStart(A));
    }

    @Test
    public void minimumComesFromGameEvenWhenEveryGuestIsReady() {
        var three = new GameRoom(new GameDefinition(new GameId("three"), 3, 3), 4);
        three.join(A, 0);
        three.join(B, 3);
        three.setReady(B, true);
        assertEquals(INVALID_PLAYER_COUNT, three.checkStart(A));
        three.join(C, 2);
        three.setReady(C, true);
        assertEquals(ALLOWED, three.checkStart(A));
        three.leave(C);
        assertEquals(INVALID_PLAYER_COUNT, three.checkStart(A));
    }
}
