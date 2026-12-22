package dev.gameplat.common.world.seat;

import net.minecraft.core.Direction;
import net.minecraft.world.phys.shapes.BooleanOp;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.junit.Test;

import static org.junit.Assert.*;

public class ChairShapeTest {
    @Test
    public void everyChairKeepsTheSeatAnchorAndAnOpenBackOppositeThePlayer() {
        for (Direction facing : Direction.Plane.HORIZONTAL) {
            var chair = ChairShape.facing(facing);
            int x = 8 - 6 * facing.getStepX();
            int z = 8 - 6 * facing.getStepZ();
            assertTrue(occupied(chair, 8, 9.5, 8));
            assertFalse(occupied(chair, 8, 10.5, 8));
            assertFalse(occupied(chair, 16 - x, 15, 16 - z));
            assertTrue(occupied(chair, x, 10.5, z));
            assertFalse(occupied(chair, x, 12, z));
            assertTrue(occupied(chair, x, 15, z));
            for (int side : new int[]{-6, 6}) {
                assertTrue(occupied(chair, x + side * facing.getStepZ(), 12, z + side * facing.getStepX()));
            }
        }
    }

    @Test
    public void standaloneChairHasFourFeetAndStaysInsideOneBlock() {
        for (Direction facing : Direction.Plane.HORIZONTAL) {
            var chair = ChairShape.facing(facing);
            assertFalse(Shapes.joinIsNotEmpty(chair, Shapes.block(), BooleanOp.ONLY_FIRST));
            assertFalse(occupied(chair, 8, 4, 8));
            for (int x : new int[]{3, 13}) {
                for (int z : new int[]{3, 13}) assertTrue(occupied(chair, x, 4, z));
            }
        }
    }

    private static boolean occupied(VoxelShape shape, double x, double y, double z) {
        return Shapes.joinIsNotEmpty(shape, Shapes.box((x - 0.25) / 16, (y - 0.25) / 16, (z - 0.25) / 16,
                (x + 0.25) / 16, (y + 0.25) / 16, (z + 0.25) / 16), BooleanOp.AND);
    }
}
