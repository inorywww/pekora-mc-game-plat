package dev.gameplat.common.world.table;

import dev.gameplat.engine.games.doudizhu.Doudizhu;
import dev.gameplat.engine.games.doudizhu.DoudizhuSeats;
import dev.gameplat.engine.room.GameRoom;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import org.junit.Test;

import java.util.List;
import java.util.UUID;

import static net.minecraft.core.Direction.*;
import static org.junit.Assert.*;

public class TableSeatsTest {
    @Test
    public void renderingCoversCloudsOverAllFourSeatsWithoutExpandingFurniture() {
        var pos = new BlockPos(-53, 72, 321);
        var cloud = TableBlockEntity.stormBounds(pos);
        var base = TableBlockEntity.tabletopBounds(pos);
        for (var side : Direction.Plane.HORIZONTAL) {
            var high = net.minecraft.world.phys.Vec3.atCenterOf(pos).relative(side, 4.3).add(0, 5.8, 0);
            assertTrue(cloud.contains(high));
            assertFalse(base.contains(high));
        }
    }

    private static final BlockPos CENTER = new BlockPos(11, 64, -7);
    private static final List<Direction> CLOCKWISE = List.of(NORTH, EAST, SOUTH, WEST);

    @Test
    public void everyFrontPreservesPhysicalIndicesAcrossMissingChairs() {
        for (Direction front : CLOCKWISE) {
            var all = TableSeats.at(CENTER, front, chair -> true);
            assertEquals(4, all.size());
            for (int i = 0; i < 4; i++) {
                Direction side = CLOCKWISE.get((CLOCKWISE.indexOf(front) + i) % 4);
                assertEquals(new TableSeats.Seat(i, CENTER.relative(side, 2), side.getOpposite()), all.get(i));
                var gap = CENTER.relative(side, 2);
                var three = TableSeats.at(CENTER, front, chair -> !gap.equals(chair));
                assertEquals(all.stream().filter(seat -> !gap.equals(seat.chair())).toList(), three);
            }
        }
    }

    @Test
    public void westSouthNorthCycleSkipsEastRegardlessOfTableFront() {
        // 规则示例中东侧即便放了椅子也无人入座。北、南、西依次加入，西从逻辑席 2 起走。
        var occupied = List.of(NORTH, SOUTH, WEST);
        for (Direction front : CLOCKWISE) {
            var physical = TableSeats.at(CENTER, front, chair -> true);
            var room = new GameRoom(Doudizhu.GAME, TableSeats.CAPACITY);
            for (Direction side : occupied) {
                var chair = physical.stream().filter(seat -> seat.chair().equals(CENTER.relative(side, 2)))
                        .findFirst().orElseThrow();
                assertEquals(GameRoom.JoinResult.JOINED, room.join(new UUID(0, chair.index()), chair.index()));
            }
            var order = new DoudizhuSeats(room.members());
            assertEquals(1, order.next(2));
            assertEquals(0, order.next(1));
            assertEquals(2, order.next(0));
        }
    }
}
