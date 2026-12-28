package dev.gameplat.common.world.table.layout;

import dev.gameplat.common.world.table.layout.TableLayout.Slot;
import dev.gameplat.engine.room.ChairOrder;
import net.minecraft.core.BlockPos;
import org.junit.Test;

import java.util.HashSet;
import java.util.List;

import static net.minecraft.core.Direction.*;
import static org.junit.Assert.*;

public class TableLayoutTest {
    private static final TableFootprint RECTANGLE = new TableFootprint(2, 1);
    private static final Slot SIDE = new Slot(new BlockPos(-1, 0, -2), SOUTH, false);
    private static final Slot CORNER = new Slot(new BlockPos(3, 0, 2), WEST, true);

    @Test
    public void rectangularFootprintRotatesIndependentlyOfChairNumbersAndSpacing() {
        var center = new BlockPos(-14, 64, 30);
        var layout = new TableLayout(RECTANGLE, new ChairOrder(1, 0), List.of(SIDE, CORNER));
        assertEquals(CORNER, layout.slot(NORTH, 0));
        assertEquals(new Slot(new BlockPos(-2, 0, 3), NORTH, true), layout.slot(EAST, 0));
        assertEquals(new Slot(new BlockPos(2, 0, -1), WEST, false), layout.slot(EAST, 1));
        for (var front : Plane.HORIZONTAL) {
            var area = layout.footprint().oriented(front);
            var cells = new HashSet<BlockPos>();
            for (var cell : area.cells(center)) cells.add(cell.immutable());
            assertEquals(15, cells.size());
            assertTrue(cells.contains(center));
            assertTrue(cells.contains(center.relative(front, 1).relative(front.getClockWise(), 2)));
            for (var slot : layout.slots(front)) assertFalse(cells.contains(center.offset(slot.offset())));
        }
    }

    @Test
    public void rejectsInconsistentOrOverlappingSlots() {
        var order = new ChairOrder(0, 1);
        assertThrows(IllegalArgumentException.class, () -> new TableLayout(RECTANGLE, order, List.of(SIDE)));
        assertThrows(IllegalArgumentException.class, () -> new TableLayout(RECTANGLE, order, List.of(SIDE, SIDE)));
        assertThrows(IllegalArgumentException.class, () -> new TableLayout(RECTANGLE, order,
                List.of(SIDE, new Slot(new BlockPos(2, 0, 1), NORTH, false))));
        assertThrows(IllegalArgumentException.class, () -> new Slot(BlockPos.ZERO, UP, false));
        assertThrows(IllegalArgumentException.class, () -> RECTANGLE.oriented(DOWN));
    }
}
