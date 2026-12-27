package dev.gameplat.common.client.colorcards.tabletop.effects;

import dev.gameplat.common.client.colorcards.tabletop.layout.TabletopLayout;
import dev.gameplat.common.client.colorcards.tabletop.scene.TabletopScene.SkipEffect;
import net.minecraft.core.Direction;
import org.junit.Test;

import static org.junit.Assert.*;

public class OrchardMotionTest {
    @Test
    public void leavesConvergeAndArrowsReturnWithoutLeavingTheTableBounds() {
        var layout = TabletopLayout.forFacing(Direction.NORTH);
        var origin = layout.discard().anchor().base();
        var dest = layout.hand(3).offset(0, .21, .19);
        for (int i = 0; i < 12; i++) {
            double start = TurnArrows.leafAngle(true, 0, i);
            double mid = TurnArrows.leafAngle(true, .5f, i);
            assertTrue(start < mid && mid < 0);
            assertEquals(-mid, TurnArrows.leafAngle(false, .5f, i), 0);
            assertEquals(0, TurnArrows.leafAngle(true, 1, i), 0);
        }
        for (double pile : new double[]{.012, .20}) {
            assertEquals(origin.y + pile + .03, TurnArrows.center(origin, dest, pile, 0).y, 1e-6);
            assertEquals(0, TurnArrows.center(origin, dest, pile, 1).distanceTo(dest), 1e-5);
            for (int i = 0; i <= 100; i++) {
                float t = i / 100f;
                assertTrue(TurnArrows.center(origin, dest, pile, t).y + .373 * TurnArrows.size(t) < 1.75);
            }
        }
    }

    @Test
    public void woodFallsAndReboundsOnceAsLightPassesTheSkippedSeat() {
        assertEquals(.36, SkipStamp.lift(0), .001);
        assertEquals(0, SkipStamp.lift(SkipEffect.STAMP), .001);
        assertEquals(.115, SkipStamp.lift(SkipEffect.STAMP + .17f), .001);
        assertEquals(0, SkipStamp.lift(1), 0);
        for (var facing : Direction.Plane.HORIZONTAL) {
            var layout = TabletopLayout.forFacing(facing);
            for (boolean clockwise : new boolean[]{true, false}) {
                var skip = new SkipEffect(0, 2, false, 0, .5f, 0, clockwise);
                var start = SkipStamp.leap(layout, skip, 0);
                assertEquals(0, start.distanceTo(SkipStamp.leap(layout, skip, 1)), 1e-5);
                var center = layout.discard().anchor().base();
                var mid = SkipStamp.leap(layout, skip, SkipEffect.STAMP).subtract(center);
                assertTrue(mid.y - .061 > .49 + .014 + .145 * 1.05);
                assertTrue(center.y + mid.y + .061 < 1.75);
                assertEquals(.79, mid.dot(layout.hand(2).base().subtract(center).normalize()), 1e-5);
                var side = SkipStamp.leap(layout, skip, SkipEffect.STAMP / 2).subtract(center);
                assertEquals(.79, side.dot(layout.hand(clockwise ? 1 : 3).base().subtract(center).normalize()), 1e-5);
            }
        }
    }
}
