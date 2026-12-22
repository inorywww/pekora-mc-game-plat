package dev.gameplat.common.client.colorcards.tabletop.effects;

import org.junit.Test;

import static org.junit.Assert.*;

public class OrchardMotionTest {
    @Test
    public void crownSettlesOnTheWinnerAndNeverCrossesTheRenderCeiling() {
        for (int i = 0; i <= 100; i++) {
            double h = RoundEffects.crownHeight(i / 100f);
            assertTrue(h >= .389);
            assertTrue(.94 + h + .16 < 1.75);
        }
        assertEquals(.39, RoundEffects.crownHeight(.36f), .001);
        assertTrue(RoundEffects.crownHeight(.48f) > .44);
        assertEquals(.39, RoundEffects.crownHeight(1), .001);
    }

    @Test
    public void leavesTurnWithTheNewDirectionAndTheStampBouncesOnce() {
        assertEquals(0, DirectionEffects.leafAngle(false, 0), 0);
        assertTrue(DirectionEffects.leafAngle(true, .4f) > 0);
        assertEquals(-DirectionEffects.leafAngle(true, .7f), DirectionEffects.leafAngle(false, .7f), 0);
        assertEquals(.18, DirectionEffects.stampLift(0), .001);
        assertEquals(0, DirectionEffects.stampLift(.28f), .001);
        assertEquals(.045, DirectionEffects.stampLift(.415f), .001);
        assertEquals(0, DirectionEffects.stampLift(1), 0);
    }
}
