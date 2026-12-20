package dev.gameplat.common.client.colorcards.ring;

import org.junit.Test;
import java.util.UUID;

import static org.junit.Assert.*;

public class RingMotionTest {
    private final RingMotion motion = new RingMotion();
    private final UUID id = new UUID(54, 8);

    @Test
    public void reverseChangesFlowWithoutRepositioningTheActor() {
        motion.sample(id, 3, 4, true, false, 0);
        var half = motion.sample(id, 3, 4, true, false, 2750);
        assertEquals(.5, half.arrows(), .001);
        var back = motion.sample(id, 3, 4, false, false, 4125);
        assertEquals(.25, back.arrows(), .001);
        assertEquals(.75, back.highlight(), .001);
    }

    @Test
    public void skippedSeatIsNeverQueuedAndNewUpdateContinuesFromCurrentPoint() {
        motion.sample(id, 0, 4, true, false, 0);
        motion.sample(id, 2, 4, true, false, 50);
        assertEquals(.25, motion.sample(id, 2, 4, true, false, 175).highlight(), .001);
        assertEquals(.25, motion.sample(id, 3, 4, true, false, 175).highlight(), .001);
        assertEquals(.75, motion.sample(id, 3, 4, true, false, 425).highlight(), .001);
    }

    @Test
    public void reverseCrossesZeroAndPauseFreezesTheWholeFrame() {
        motion.sample(id, 0, 4, false, false, 0);
        motion.sample(id, 3, 4, false, false, 10);
        var stopped = motion.sample(id, 3, 4, false, true, 135);
        assertEquals(.875, stopped.highlight(), .001);
        assertEquals(stopped, motion.sample(id, 3, 4, false, true, 3000));
        assertEquals(stopped, motion.sample(id, 3, 4, false, false, 3500));
        assertEquals(.75, motion.sample(id, 3, 4, false, false, 3625).highlight(), .001);
        var restart = motion.sample(new UUID(54, 9), 1, 3, true, false, 3630);
        assertEquals(1.0 / 3, restart.highlight(), .001);
        assertEquals(0, restart.arrows(), 0);
    }
}
