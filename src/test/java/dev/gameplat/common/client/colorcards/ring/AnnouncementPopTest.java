package dev.gameplat.common.client.colorcards.ring;

import org.junit.Test;

import static org.junit.Assert.*;

public class AnnouncementPopTest {
    @Test
    public void exclamationBouncesOnceThenDisappearsBeforeTheHighlight() {
        assertEquals(0, RingBadge.popHeight(-1));
        assertTrue(RingBadge.popHeight(90) > RingBadge.popHeight(0));
        assertTrue(RingBadge.popHeight(180) > RingBadge.popHeight(650));
        assertEquals(0, RingBadge.popHeight(700));
        assertEquals(0, RingBadge.popHeight(1500));
    }
}
