package dev.gameplat.common.client.colorcards.ring;

import dev.gameplat.common.game.colorcards.view.ColorCardsSnapshot.SeatEntry;
import org.junit.Test;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static dev.gameplat.common.game.colorcards.view.ColorCardsSnapshot.SeatStatus.*;
import static org.junit.Assert.*;

public class RingPortraitTest {
    @Test
    public void onlyVacantSeatDropsThePortraitAndReplacementGetsItsOwnSkin() {
        var a = Optional.of(new UUID(0, 1));
        var b = new UUID(0, 2);
        for (var status : List.of(SEATED, AWAY, OFFLINE)) {
            var portrait = RingPortrait.from(new SeatEntry(8, a, "A", 2, status));
            assertEquals(a, portrait.player());
            assertEquals(status, portrait.status());
        }
        assertTrue(RingPortrait.from(new SeatEntry(8, a, "A", 2, VACANT)).player().isEmpty());
        assertEquals(Optional.of(b), RingPortrait.from(new SeatEntry(8, b, "B", 2)).player());
    }
}
