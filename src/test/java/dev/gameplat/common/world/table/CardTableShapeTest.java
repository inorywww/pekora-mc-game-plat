package dev.gameplat.common.world.table;

import dev.gameplat.common.world.table.layout.TableFootprint;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.shapes.BooleanOp;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.junit.Test;

import java.io.IOException;

import static org.junit.Assert.*;

public class CardTableShapeTest {
    @Test
    public void nineCellsCoverExactlyTheModelIncludingLegsAndTrim() throws IOException {
        assertEquals(new TableFootprint(1, 1), TableFootprint.CARD);
        var model = OrchardTableModelTest.checkedModel("color_cards_table");
        VoxelShape expected = Shapes.empty();
        for (var element : model.getAsJsonArray("elements")) {
            var from = element.getAsJsonObject().getAsJsonArray("from");
            var to = element.getAsJsonObject().getAsJsonArray("to");
            expected = Shapes.or(expected, Shapes.box(
                    from.get(0).getAsDouble() / 16, from.get(1).getAsDouble() / 16, from.get(2).getAsDouble() / 16,
                    to.get(0).getAsDouble() / 16, to.get(1).getAsDouble() / 16, to.get(2).getAsDouble() / 16));
        }
        VoxelShape actual = Shapes.empty();
        for (int x = 0; x < 3; x++) {
            for (int z = 0; z < 3; z++) {
                var cell = CardTableShape.cell(x, z);
                assertFalse(cell.isEmpty());
                assertFalse(Shapes.joinIsNotEmpty(cell, Shapes.block(), BooleanOp.ONLY_FIRST));
                actual = Shapes.or(actual, cell.move(x - 1, 0, z - 1));
            }
        }
        assertFalse(Shapes.joinIsNotEmpty(expected, actual, BooleanOp.NOT_SAME));
        assertEquals(13 / 16.0, CardTableShape.cell(1, 1).min(Direction.Axis.Y), 0);
        assertEquals(15 / 16.0, CardTableShape.cell(1, 1).max(Direction.Axis.Y), 0);
    }

    @Test
    public void walkingPastTheCornerFollowsBothCutSteps() {
        // 西北外围格内，玩家从西向东移动。最北一带没有桌面，可以整格通过。
        var corner = CardTableShape.cell(0, 0);
        for (int edge : new int[]{2, 4, 6, 8}) {
            var player = new AABB(-0.6, 0, edge / 16.0 - 0.6, 0, 1.8, edge / 16.0);
            int limit = switch (edge) {
                case 2 -> 16;
                case 4 -> 6;
                case 6 -> 4;
                default -> 2;
            };
            assertEquals(limit / 16.0, corner.collide(Direction.Axis.X, player, 1), 1e-7);
        }
    }
}
