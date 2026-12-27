package dev.gameplat.engine.room;

import dev.gameplat.engine.games.colorcards.rules.ColorCards;
import dev.gameplat.engine.games.doudizhu.Doudizhu;
import org.junit.Test;

import java.util.List;
import java.util.Set;
import java.util.UUID;

import static dev.gameplat.engine.room.GameRoom.JoinResult.*;
import static dev.gameplat.engine.room.GameRoom.StartCheck.*;
import static org.junit.Assert.*;

public class MaidRoomTest {
    private static final UUID ALICE = new UUID(5, 1), BOB = new UUID(5, 2);
    private static final UUID MAID = new UUID(6, 1), OTHER = new UUID(6, 2);

    @Test
    public void returningFromMatchKeepsSeatedMaidEvenWhileWaitingForOneMoreChair() {
        var room = new GameRoom(Doudizhu.GAME, 4);
        assertEquals(INVALID_CHAIR, room.joinMaid(MAID, 0, 0b101));
        assertEquals(JOINED, room.retainMaid(MAID, 0, 0b101));
        assertEquals(FULL, room.retainMaid(OTHER, 2, 0b101));
        assertEquals(JOINED, room.join(ALICE, 2));
        assertTrue(room.isReady(MAID));
        assertEquals(ALICE, room.host().orElseThrow());
        assertNotEquals(ALLOWED, room.checkStart(ALICE));
        assertEquals(JOINED, room.joinMaid(OTHER, 1, 0b111));
        assertEquals(ALLOWED, room.checkStart(ALICE));
    }

    @Test
    public void losingTheReservedChairOnlyDisplacesTheLastMaidWhenNoHumanIsSeated() {
        var room = new GameRoom(Doudizhu.GAME, 4);
        assertEquals(JOINED, room.joinMaid(MAID, 2, 0b111));
        assertEquals(JOINED, room.joinMaid(OTHER, 0, 0b111));
        assertEquals(List.of(), room.excessMaids(0b111));
        assertEquals(List.of(OTHER), room.excessMaids(0b101));
        assertEquals(JOINED, room.join(ALICE, 1));
        assertEquals(List.of(), room.excessMaids(0b101));
        assertTrue(room.leave(ALICE));
        assertEquals(List.of(OTHER), room.excessMaids(0b101));
    }

    @Test
    public void everyChairMaskReservesPhysicalAndLogicalSpaceUntilFirstHumanJoins() {
        for (var game : List.of(ColorCards.GAME, Doudizhu.GAME)) {
            int positions = game == ColorCards.GAME ? 8 : 4;
            for (int mask = 0; mask < (1 << positions); mask++) {
                var room = new GameRoom(game, positions);
                int chairs = Integer.bitCount(mask);
                int capacity = Math.min(game.maxPlayers(), chairs);
                int maxMaids = chairs >= game.minPlayers() ? capacity - 1 : 0;
                int reserved = -1;
                for (int i = 0; i < positions; i++) {
                    boolean present = (mask & (1 << i)) != 0;
                    boolean available = present && room.members().size() < maxMaids;
                    long before = room.startRevision();
                    assertEquals(available, room.canJoinMaid(i, mask));
                    assertEquals(before, room.startRevision());
                    var id = new UUID(12, i);
                    assertEquals(available, room.joinMaid(id, i, mask) == JOINED);
                    if (available) {
                        assertTrue(room.isReady(id));
                        assertFalse(room.canJoinMaid(i, mask));
                        assertEquals(NOT_HOST, room.checkStart(id));
                    } else {
                        assertEquals(before, room.startRevision());
                        if (present) reserved = i;
                    }
                }
                assertEquals(maxMaids, room.members().size());
                assertTrue(room.host().isEmpty());
                if (maxMaids == 0) continue;
                assertEquals(JOINED, room.join(ALICE, reserved));
                assertEquals(ALICE, room.host().orElseThrow());
                assertEquals(ALLOWED, room.checkStart(ALICE));
                assertTrue(room.leave(ALICE));
                assertTrue(room.host().isEmpty());
                assertFalse(room.canJoinMaid(reserved, mask));
                assertEquals(JOINED, room.join(BOB, reserved));
                assertEquals(BOB, room.host().orElseThrow());
            }
        }
    }

    @Test
    public void lateArrivalRechecksChairReserveAndStaleStartWithoutReservingThePath() {
        var room = new GameRoom(ColorCards.GAME, 4);
        assertTrue(room.canJoinMaid(1, 0b0110));
        assertTrue(room.canJoinMaid(2, 0b0110));
        assertTrue(room.members().isEmpty());
        assertEquals(JOINED, room.joinMaid(MAID, 1, 0b0110));
        assertEquals(CHAIR_TAKEN, room.joinMaid(OTHER, 1, 0b0110));
        assertEquals(FULL, room.joinMaid(OTHER, 2, 0b0110));
        assertEquals(INVALID_CHAIR, room.joinMaid(OTHER, 2, 0b1100));
        assertFalse(room.canJoinMaid(3, 0b10110));
        assertFalse(room.canJoinMaid(-1, 0b1111));
        assertEquals(ALREADY_SEATED, room.joinMaid(MAID, 2, 0b1111));
        assertEquals(JOINED, room.join(ALICE, 2));
        long before = room.startRevision();
        assertEquals(JOINED, room.joinMaid(OTHER, 0, 0b0111));
        assertFalse(room.requestStart(ALICE, before));
        assertFalse(room.requestStart(MAID, room.startRevision()));
        assertTrue(room.requestStart(ALICE, room.startRevision()));
        assertTrue(room.leave(OTHER));
        assertFalse(room.isMaid(OTHER));
        assertFalse(room.startAccepted());
        assertTrue(room.requestStart(ALICE, room.startRevision(), 4));
    }

    @Test
    public void onlyHumansCanChangeReadyStateAndBecomeHostEvenAfterReset() {
        var room = new GameRoom(ColorCards.GAME, 4);
        room.joinMaid(MAID, 0, 15);
        room.join(ALICE, 2);
        room.join(BOB, 3);
        assertEquals(WAITING_FOR_PLAYERS, room.checkStart(ALICE));
        assertFalse(room.setReady(ALICE, true));
        assertTrue(room.setReady(BOB, true));
        assertEquals(JOINED, room.joinMaid(OTHER, 1, 15));
        assertTrue(room.isReady(BOB));
        assertFalse(room.setReady(OTHER, false));
        assertFalse(room.changeChair(MAID, 2));
        assertEquals(Set.of(MAID, OTHER), room.maids());
        assertThrows(UnsupportedOperationException.class, () -> room.maids().clear());
        assertEquals(ALLOWED, room.checkStart(ALICE));
        room.resetReadiness();
        assertTrue(room.isReady(MAID));
        assertTrue(room.isReady(OTHER));
        assertFalse(room.isReady(BOB));
        assertTrue(room.setReady(BOB, true));
        assertTrue(room.leave(ALICE));
        assertEquals(BOB, room.host().orElseThrow());
        assertFalse(room.isReady(BOB));
        assertTrue(room.isReady(OTHER));
        assertEquals(ALLOWED, room.checkStart(BOB));
        assertFalse(room.changeChair(MAID, 2));
        assertTrue(room.leave(BOB));
        assertTrue(room.host().isEmpty());
        assertTrue(room.leave(MAID));
        assertTrue(room.leave(OTHER));
        assertTrue(room.maids().isEmpty());
        assertEquals(JOINED, room.join(ALICE, 0));
        assertEquals(ALICE, room.host().orElseThrow());
    }
}
