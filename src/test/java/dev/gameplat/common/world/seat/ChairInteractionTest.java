package dev.gameplat.common.world.seat;

import dev.gameplat.engine.games.colorcards.rules.ColorCards;
import dev.gameplat.engine.games.doudizhu.Doudizhu;
import dev.gameplat.engine.room.GameRoom;
import org.junit.Test;

import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.Assert.*;

public class ChairInteractionTest {
    @Test
    public void fullDoudizhuTableDeclinesFourthChairBeforeMovingPlayerOrOpeningPanel() {
        var room = new GameRoom(Doudizhu.GAME, 4);
        var opened = new AtomicInteger();
        for (int chair : new int[]{3, 0, 1}) {
            assertTrue(ChairInteraction.enterRoom(room, new UUID(0, chair), chair,
                    () -> true, opened::incrementAndGet));
        }
        var members = room.members();
        assertFalse(ChairInteraction.enterRoom(room, new UUID(0, 2), 2, () -> {
            throw new AssertionError("Fourth player must stay on the original chair");
        }, opened::incrementAndGet));
        assertEquals(members, room.members());
        assertEquals(3, opened.get());
    }

    @Test
    public void mountBeforeOpeningAndRepeatedUseCannotReopen() {
        var room = new GameRoom(ColorCards.GAME, 4);
        var host = UUID.randomUUID();
        var guest = UUID.randomUUID();
        var calls = new AtomicInteger();
        assertTrue(ChairInteraction.enterRoom(room, host, 0, () -> calls.incrementAndGet() == 1,
                () -> assertEquals(2, calls.incrementAndGet())));
        assertFalse(ChairInteraction.enterRoom(room, host, 0, () -> true, calls::incrementAndGet));
        assertFalse(ChairInteraction.enterRoom(room, guest, 0, () -> true, calls::incrementAndGet));
        assertFalse(ChairInteraction.enterRoom(room, guest, 1, () -> false, calls::incrementAndGet));
        assertEquals(2, calls.get());
        assertEquals(1, room.members().size());
        assertEquals(host, room.host().orElseThrow());
        assertTrue(ChairInteraction.enterRoom(room, guest, 1, () -> true, calls::incrementAndGet));
        assertTrue(room.setReady(guest, true));
        assertTrue(room.changeChair(guest, 2));
        assertTrue(room.isReady(guest));
        assertEquals(3, calls.get());
    }
}
