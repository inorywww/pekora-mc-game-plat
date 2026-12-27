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
    public void maidIdentityTakesPrecedenceOverAPlayerOrComputerName() {
        var maid = Optional.of(UUID.randomUUID());
        for (var status : List.of(SEATED, AWAY)) {
            var portrait = RingPortrait.from(new SeatEntry(3, maid, "CPU CAT", 8, status, true));
            assertTrue(portrait.maid());
            assertEquals(maid, portrait.maidId());
            assertTrue(portrait.player().isEmpty());
            assertEquals("CPU CAT", portrait.name());
            assertEquals(status, portrait.status());
        }
    }

    @Test
    public void replacementAndNewRoundDoNotReuseThePreviousMaidModel() {
        var first = Optional.of(new UUID(0, 1));
        var second = Optional.of(new UUID(0, 2));
        assertEquals(first, RingPortrait.from(new SeatEntry(3, first, "M", 8, SEATED, true)).maidId());
        // 提前补电脑时，沿用身份 UUID，但不能再指向原女仆实体。
        assertFalse(RingPortrait.from(new SeatEntry(3, first, "CPU CAT", 8, SEATED, false)).maid());
        assertEquals(second, RingPortrait.from(new SeatEntry(3, second, "M", 8, SEATED, true)).maidId());
        assertFalse(RingPortrait.from(new SeatEntry(3, second, "M", 8, VACANT, true)).maid());
    }

    @Test
    public void onlyVacantSeatDropsThePortraitAndReplacementGetsItsOwnSkin() {
        var a = Optional.of(new UUID(0, 1));
        var b = new UUID(0, 2);
        for (var status : List.of(SEATED, AWAY, OFFLINE, MANAGED)) {
            var portrait = RingPortrait.from(new SeatEntry(8, a, "A", 2, status));
            assertEquals(a, portrait.player());
            assertEquals("A", portrait.name());
            assertEquals(status, portrait.status());
        }
        assertTrue(RingPortrait.from(new SeatEntry(8, a, "A", 2, VACANT)).player().isEmpty());
        assertEquals(Optional.of(b), RingPortrait.from(new SeatEntry(8, b, "B", 2)).player());
    }
}
