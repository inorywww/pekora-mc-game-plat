package dev.gameplat.common.world.table;

import dev.gameplat.common.world.table.layout.TableLayouts;
import dev.gameplat.engine.GameId;
import dev.gameplat.engine.games.colorcards.rules.ColorCards;
import dev.gameplat.engine.games.doudizhu.Doudizhu;
import dev.gameplat.engine.games.doudizhu.DoudizhuSeats;
import dev.gameplat.engine.room.GameRoom;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.junit.Test;

import java.util.List;
import java.util.UUID;

import static net.minecraft.core.Direction.*;
import static org.junit.Assert.*;

public class TableSeatsTest {
    @Test
    public void renderingCoversCloudsOverAllEightSeatsWithoutExpandingFurniture() {
        var pos = new BlockPos(-53, 72, 321);
        var cloud = TableRenderBounds.forGame(ColorCards.GAME.id(), pos);
        var base = TableRenderBounds.tabletop(pos);
        for (var seat : TableSeats.positions(pos, NORTH, ColorCards.GAME)) {
            var high = Vec3.atCenterOf(seat.chair()).relative(seat.facing().getOpposite(), 3.5).add(0, 7.2, 0);
            if (seat.diagonal()) high = high.relative(seat.facing().getCounterClockWise(), 3.5);
            assertTrue(cloud.contains(high));
            assertFalse(base.contains(high));
        }
    }

    @Test
    public void renderingKeepsSeparateBoundsForEachTableAndNoUnknownGameEffects() {
        var pos = new BlockPos(12, 63, -78);
        var block = new AABB(pos);
        assertEquals(block.inflate(5.5, 0, 5.5).expandTowards(0, 7, 0),
                TableRenderBounds.forGame(ColorCards.GAME.id(), pos));
        assertEquals(block.inflate(2.25, 0, 2.25).expandTowards(0, 1.5, 0),
                TableRenderBounds.forGame(Doudizhu.GAME.id(), pos));
        assertEquals(block, TableRenderBounds.forGame(new GameId("unknown"), pos));
    }

    private static final BlockPos CENTER = new BlockPos(11, 64, -7);
    private static final List<Direction> CLOCKWISE = List.of(NORTH, EAST, SOUTH, WEST);

    @Test
    public void everyFrontPreservesPhysicalIndicesAcrossMissingChairs() {
        for (Direction front : CLOCKWISE) {
            var all = TableSeats.at(CENTER, front, Doudizhu.GAME, chair -> true);
            assertEquals(4, all.size());
            for (int i = 0; i < 4; i++) {
                Direction side = CLOCKWISE.get((CLOCKWISE.indexOf(front) + i) % 4);
                assertEquals(new TableSeats.Seat(i, CENTER.relative(side, 2), side.getOpposite(), false), all.get(i));
                var gap = CENTER.relative(side, 2);
                var three = TableSeats.at(CENTER, front, Doudizhu.GAME, chair -> !gap.equals(chair));
                assertEquals(all.stream().filter(seat -> !gap.equals(seat.chair())).toList(), three);
            }
        }
    }

    @Test
    public void everyFrontKeepsTheFourOldIndicesAndAddsOnlyColorCardCorners() {
        for (Direction front : CLOCKWISE) {
            var seats = TableSeats.positions(CENTER, front, ColorCards.GAME);
            assertEquals(List.of(0, 4, 1, 5, 2, 6, 3, 7), seats.stream().map(TableSeats.Seat::index).toList());
            var old = TableSeats.positions(CENTER, front, Doudizhu.GAME);
            assertEquals(old, seats.stream().filter(seat -> !seat.diagonal()).toList());
            for (var seat : seats) {
                assertEquals(CENTER, TableSeats.ownerOf(seat.chair(), seat.bearing(),
                        pos -> pos.equals(CENTER) ? TableLayouts.forGame(ColorCards.GAME).slots(front) : List.of()).orElseThrow());
                assertEquals(seat.bearing(), TableSeats.Bearing.fromYaw(seat.yaw() - 360f));
                var inward = Vec3.atCenterOf(CENTER).subtract(Vec3.atCenterOf(seat.chair())).normalize();
                assertEquals(1, Vec3.directionFromRotation(0, seat.yaw()).dot(inward), 0.0001);
                assertEquals(seat.diagonal() ? 8 : 4, seat.chair().distSqr(CENTER), 0);
                for (var side : seat.bearing().approaches()) {
                    var stand = seat.chair().relative(side);
                    assertFalse(seats.stream().anyMatch(other -> other.chair().equals(stand)));
                    assertTrue(stand.distSqr(CENTER) > 2);
                }
            }
        }
    }

    @Test
    public void autoAlignsOnlyToEligibleTablesAndResolvesAmbiguousCornersByGaze() {
        var chair = CENTER.north(2).east(2);
        var opposite = chair.north(2).east(2);
        var southwest = new TableSeats.Bearing(SOUTH, true);
        var northeast = new TableSeats.Bearing(NORTH, true);
        assertEquals(southwest, TableSeats.placementFacing(chair, NORTH, 180f,
                pos -> pos.equals(CENTER) ? TableLayouts.forGame(ColorCards.GAME).slots(NORTH) : List.of()));
        // 角落的斗地主桌不构成候选。独立椅沿用四向放置，后来摆上桌子也不会自动斜转。
        assertEquals(new TableSeats.Bearing(WEST, false), TableSeats.placementFacing(chair, WEST, 55f,
                pos -> pos.equals(CENTER) ? TableLayouts.forGame(Doudizhu.GAME).slots(NORTH) : List.of()));
        var both = List.of(CENTER, opposite);
        assertEquals(northeast, TableSeats.placementFacing(chair, EAST, -124f,
                pos -> both.contains(pos) ? TableLayouts.forGame(ColorCards.GAME).slots(NORTH) : List.of()));
        assertEquals(southwest, TableSeats.placementFacing(chair, SOUTH, 39f,
                pos -> both.contains(pos) ? TableLayouts.forGame(ColorCards.GAME).slots(NORTH) : List.of()));
        assertEquals(new TableSeats.Bearing(NORTH, false), TableSeats.placementFacing(chair, NORTH, 179f,
                pos -> both.contains(pos) ? TableLayouts.forGame(ColorCards.GAME).slots(NORTH) : List.of()));
    }

    @Test
    public void westSouthNorthCycleSkipsEastRegardlessOfTableFront() {
        // 规则示例中东侧即便放了椅子也无人入座。北、南、西依次加入，西从逻辑席 2 起走。
        var occupied = List.of(NORTH, SOUTH, WEST);
        for (Direction front : CLOCKWISE) {
            var physical = TableSeats.at(CENTER, front, Doudizhu.GAME, chair -> true);
            var room = new GameRoom(Doudizhu.GAME, TableSeats.capacity(Doudizhu.GAME));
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
