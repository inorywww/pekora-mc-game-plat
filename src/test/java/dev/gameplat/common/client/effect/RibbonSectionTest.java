package dev.gameplat.common.client.effect;

import net.minecraft.world.phys.Vec3;
import org.junit.Test;

import static org.junit.Assert.*;

public class RibbonSectionTest {
    private static final Vec3 VIEW = new Vec3(0, 0, -1);
    private static final Vec3 RIGHT = new Vec3(1, 0, 0);

    @Test
    public void sharedSectionsKeepOrientationThroughSwitchbacksAndTaperAtTheTip() {
        var points = new Vec3[]{Vec3.ZERO, new Vec3(.4, .5, 0), new Vec3(0, -.3, 0), new Vec3(0, 2, 0)};
        var sections = RibbonSection.facing(points, VIEW, RIGHT, i -> .03 * (3 - i));
        for (int i = 0; i < points.length; i++) {
            var section = sections[i];
            assertEquals(.03 * (3 - i), section.offset().length(), 1e-6);
            assertEquals(0, section.offset().dot(VIEW), 1e-6);
            assertTrue(section.offset().dot(sections[0].offset()) >= 0);
            assertTrue(section.edge(1).lerp(section.edge(-1), .5).distanceTo(points[i]) < 1e-6);
        }
        assertEquals(points[3], sections[3].edge(1));
        var half = sections[1].lerp(sections[2], .5);
        assertTrue(half.edge(1).distanceTo(sections[1].edge(1).lerp(sections[2].edge(1), .5)) < 1e-6);
    }

    @Test
    public void straightAtCameraOrCoincidentPointsUseScreenHorizontal() {
        var sections = RibbonSection.facing(new Vec3[]{Vec3.ZERO, Vec3.ZERO, VIEW}, VIEW, RIGHT, i -> .2);
        for (var section : sections) assertEquals(RIGHT.scale(.2), section.offset());
    }

    @Test
    public void rejectsInvalidInputsBeforeSubmittingGeometry() {
        assertThrows(IllegalArgumentException.class, () ->
                RibbonSection.facing(new Vec3[]{Vec3.ZERO}, VIEW, RIGHT, i -> .2));
        for (double invalid : new double[]{-1, Double.NaN, Double.POSITIVE_INFINITY}) {
            assertThrows(IllegalArgumentException.class, () ->
                    RibbonSection.facing(new Vec3[]{Vec3.ZERO, VIEW}, VIEW, RIGHT, i -> invalid));
        }
    }
}
