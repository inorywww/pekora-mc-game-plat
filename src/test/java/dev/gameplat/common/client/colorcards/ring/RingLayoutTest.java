package dev.gameplat.common.client.colorcards.ring;

import dev.gameplat.common.client.ring.RingLayout;
import dev.gameplat.common.game.colorcards.view.ColorCardsSnapshot.SeatEntry;
import org.junit.Test;

import java.util.List;
import java.util.UUID;

import static org.junit.Assert.*;

public class RingLayoutTest {
    static RingSeats seats(int count, boolean local) {
        var rows = List.of(8, 3, 6, 1, 12, 13, 14, 15).stream().limit(count)
                .map(i -> new SeatEntry(i, new UUID(0, i), "Player", 124)).toList();
        return new RingSeats(rows, local);
    }

    @Test
    public void scaledWindowsReserveCornersAndLeaveActionAreaFree() {
        for (int[] window : List.of(new int[]{320, 240}, new int[]{427, 240},
                new int[]{640, 360}, new int[]{960, 540}, new int[]{1920, 1080})) {
            for (int n = 2; n <= 8; n++) {
                var ring = seats(n, true).layout(window[0], window[1]);
                assertTrue(ring.bottom() < window[1] - 112);
                int extent = ring.faceSize() / 2 + 6;
                for (var slot : ring.slots()) {
                    assertTrue(slot.x() >= extent && slot.y() >= extent);
                    assertTrue(slot.x() + extent < window[0] / 2);
                    assertEquals(ring.radius(), Math.hypot(slot.x() - ring.center(), slot.y() - ring.center()), .75);
                    for (var other : ring.slots()) {
                        if (other != slot) assertTrue(Math.abs(slot.x() - other.x()) >= 2 * extent
                                || Math.abs(slot.y() - other.y()) >= 2 * extent);
                    }
                }
            }
        }
    }

    @Test
    public void wholeRingIsScaledTogetherWithMouseAndBounds() {
        for (int seats : new int[]{2,3,4,8}) {
            var ring = seats(seats, true).layout(640, 360);
            assertEquals(1.2f, ring.scale(), .001f);
            assertTrue(ring.right() >= 2 * ring.center() * 1.2f);
            for (var slot : ring.slots()) {
                assertEquals(slot.x(), ring.local(Math.round(slot.x() * ring.scale())));
                assertEquals(slot.y(), ring.local(Math.round(slot.y() * ring.scale())));
            }
        }
    }

    @Test
    public void bottomLeftTopRightStayInChairOrderWithOnlyOneLocalMarker() {
        var ring = seats(4, true).layout(427, 240);
        int mid = ring.center(), r = ring.radius();
        assertEquals(List.of(new RingLayout.Slot(8, mid, mid + r, true),
                new RingLayout.Slot(3, mid - r, mid, false), new RingLayout.Slot(6, mid, mid - r, false),
                new RingLayout.Slot(1, mid + r, mid, false)), ring.slots());
        assertFalse(seats(3, false).layout(427, 240).slots().stream().anyMatch(RingLayout.Slot::local));
    }
}
