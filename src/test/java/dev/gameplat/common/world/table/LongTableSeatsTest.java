package dev.gameplat.common.world.table;

import dev.gameplat.common.world.table.layout.TableLayout;
import dev.gameplat.common.world.table.layout.TableLayouts;
import dev.gameplat.engine.games.colorcards.rules.ColorCards;
import dev.gameplat.engine.games.doudizhu.Doudizhu;
import dev.gameplat.engine.games.texasholdem.HoldemMatch;
import dev.gameplat.engine.games.texasholdem.HoldemView;
import dev.gameplat.engine.games.texasholdem.TexasHoldem;
import dev.gameplat.engine.room.GameRoom;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;
import org.junit.Test;

import java.util.HashMap;
import java.util.List;
import java.util.UUID;
import java.util.function.Function;

import static dev.gameplat.engine.games.texasholdem.TexasHoldem.GAME;
import static net.minecraft.core.Direction.*;
import static org.junit.Assert.*;

public class LongTableSeatsTest {
    private static final BlockPos CENTER = new BlockPos(15, 72, -16);
    private static final List<Direction> FRONTS = List.of(NORTH, EAST, SOUTH, WEST);

    @Test
    public void eachTurnPreservesAllEightNumbersAndFacesTheCenter() {
        var layout = TableLayouts.forGame(GAME);
        assertSame(TexasHoldem.CHAIRS, layout.order());
        int[] along = {-2, 0, 2, 3, 2, 0, -2, -3};
        int[] out = {2, 2, 2, 0, -2, -2, -2, 0};
        for (var front : FRONTS) {
            var seats = TableSeats.positions(CENTER, front, GAME);
            assertEquals(8, seats.size());
            for (int i = 0; i < 8; i++) {
                var seat = seats.get(i);
                assertEquals(i, seat.index());
                assertEquals(CENTER.relative(front, out[i]).relative(front.getClockWise(), along[i]), seat.chair());
                float yaw = -45 + 45 * i + 90 * FRONTS.indexOf(front);
                assertEquals(TableSeats.Bearing.fromYaw(yaw), seat.bearing());
                var inward = Vec3.atCenterOf(CENTER).subtract(Vec3.atCenterOf(seat.chair())).normalize();
                assertEquals(1, Vec3.directionFromRotation(0, seat.yaw()).dot(inward), .0001);
                assertEquals(seat.bearing(), TableSeats.placementFacing(seat.chair(), SOUTH, 0,
                        pos -> pos.equals(CENTER) ? layout.slots(front) : List.of()));
            }
        }
    }

    @Test
    public void sharedChairUsesItsBearingEvenWhileAnotherChunkIsAbsent() {
        var loaded = new HashMap<BlockPos, List<TableLayout.Slot>>();
        Function<BlockPos, List<TableLayout.Slot>> lookup = pos -> loaded.getOrDefault(pos, List.of());
        var end = CENTER.east(3);
        var other = CENTER.east(5);
        var west = new TableSeats.Bearing(WEST, false);
        var east = new TableSeats.Bearing(EAST, false);
        for (var neighbor : List.of(ColorCards.GAME, Doudizhu.GAME, GAME)) {
            loaded.put(CENTER, TableLayouts.forGame(GAME).slots(NORTH));
            loaded.put(other, TableLayouts.forGame(neighbor).slots(EAST));
            assertEquals(west, TableSeats.placementFacing(end, SOUTH, 90, lookup));
            assertEquals(east, TableSeats.placementFacing(end, NORTH, -90, lookup));
            assertEquals(CENTER, TableSeats.ownerOf(end, west, lookup).orElseThrow());
            assertEquals(other, TableSeats.ownerOf(end, east, lookup).orElseThrow());
            var before = loaded.remove(CENTER);
            assertTrue(TableSeats.ownerOf(end, west, lookup).isEmpty());
            assertEquals(other, TableSeats.ownerOf(end, east, lookup).orElseThrow());
            loaded.put(CENTER, before);
            assertEquals(CENTER, TableSeats.ownerOf(end, west, lookup).orElseThrow());
        }
    }

    @Test
    public void gapsAndJoinOrderPreservePhysicalAndLogicalSeatIds() {
        var all = TableSeats.positions(CENTER, SOUTH, GAME);
        var partial = TableSeats.at(CENTER, SOUTH, GAME, pos ->
                pos.equals(all.get(1).chair()) || pos.equals(all.get(7).chair()));
        assertEquals(List.of(all.get(1), all.get(7)), partial);
        var room = new GameRoom(GAME, TableSeats.capacity(GAME));
        var host = new UUID(1, 1);
        var guest = new UUID(1, 2);
        assertEquals(GameRoom.JoinResult.JOINED, room.join(host, all.get(7).index()));
        assertEquals(GameRoom.JoinResult.ALREADY_SEATED, room.join(host, all.get(1).index()));
        assertEquals(GameRoom.JoinResult.CHAIR_TAKEN, room.join(guest, all.get(7).index()));
        assertEquals(GameRoom.JoinResult.JOINED, room.join(guest, all.get(1).index()));
        assertEquals(GameRoom.StartCheck.WAITING_FOR_PLAYERS, room.checkStart(host));
        assertTrue(room.setReady(guest, true));
        assertFalse(room.requestStart(guest, room.startRevision()));
        assertTrue(room.requestStart(host, room.startRevision()));
        var view = new HoldemMatch(room.members()).viewFor(host);
        assertEquals(4, view.handLimit());
        assertEquals(List.of(1, 7), view.seats().stream().map(HoldemView.Seat::chairIndex).toList());
        assertEquals(List.of(1, 0), view.seats().stream().map(HoldemView.Seat::seatId).toList());
    }
}
