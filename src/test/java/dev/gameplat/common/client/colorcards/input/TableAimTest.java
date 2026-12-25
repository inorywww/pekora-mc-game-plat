package dev.gameplat.common.client.colorcards.input;

import dev.gameplat.common.client.colorcards.tabletop.layout.PileProfile;
import dev.gameplat.common.client.input.TableAim;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;
import org.junit.Test;

import static org.junit.Assert.*;

public class TableAimTest {
    @Test
    public void allFacingsAndSeatsAimAtTopUsingWorldCoordinates() {
        var center = new BlockPos(-42, 211, 305);
        for (var facing : Direction.Plane.HORIZONTAL) {
            var top = DiscardAim.top(center, facing, 17);
            assertEquals(-41.5, top.x, 1e-6);
            assertEquals(305.5, top.z, 1e-6);
            assertEquals(211 + 15.0 / 16 + 1.0 / 512 + PileProfile.of(17).height(), top.y, 1e-6);
            for (var side : Direction.Plane.HORIZONTAL) {
                var eye = top.relative(side, 2).add(0, 2, 0);
                var end = new TableAim(370, -45).towards(eye, top).orElseThrow();
                assertEquals(45, end.pitch(), 1e-4);
                assertEquals(1, Vec3.directionFromRotation(end.pitch(), end.yaw())
                        .dot(top.subtract(eye).normalize()), 1e-4);
            }
        }
    }

    @Test
    public void crossesSeamBothWaysAndHandlesVerticalAndMissingDirection() {
        for (int sign : new int[]{-1, 1}) {
            var from = new TableAim(179 * sign, 0);
            var to = from.towards(Vec3.ZERO, new Vec3(sign * 0.017455, 0, -1)).orElseThrow();
            assertEquals(sign * 181, to.yaw(), .01);
            assertEquals(new TableAim(from.yaw(), -90 * sign),
                    from.towards(Vec3.ZERO, new Vec3(0, sign, 0)).orElseThrow());
            assertTrue(from.towards(Vec3.ZERO, Vec3.ZERO).isEmpty());
        }
    }
}
