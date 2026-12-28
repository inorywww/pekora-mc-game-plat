package dev.gameplat.common.world.maid;

import dev.gameplat.common.world.maid.MaidNavigation.Candidate;
import dev.gameplat.common.world.table.TableSeats;
import dev.gameplat.engine.games.colorcards.rules.ColorCards;
import dev.gameplat.engine.games.doudizhu.Doudizhu;
import dev.gameplat.engine.room.GameRoom;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;
import org.junit.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static net.minecraft.core.Direction.*;
import static org.junit.Assert.*;

public class MaidNavigationTest {
    private static final BlockPos START = new BlockPos(9, 64, -7);
    private static final Vec3 ORIGIN = Vec3.atCenterOf(START);
    private static final BlockPos NEAR = START.east(4), FAR = START.west(5);

    private static Candidate chair(BlockPos center, Direction side) {
        int index = List.of(NORTH, EAST, SOUTH, WEST).indexOf(side);
        return new Candidate(center, new TableSeats.Seat(index, center.relative(side, 2), side.getOpposite(), false));
    }

    @Test
    public void eightBlocksIncludesTheTableEvenWhenItsChairIsFartherAway() {
        var edge = chair(START.east(8), EAST);
        var outside = chair(START.west(9), EAST);
        var tried = new ArrayList<Candidate>();
        assertTrue(MaidNavigation.choose(ORIGIN, List.of(outside, edge), tried::add));
        assertEquals(List.of(edge), tried);
        // 桌心刚刚超出 8 格，朝向女仆的椅子仍在范围内也不应尝试。
        tried.clear();
        assertFalse(MaidNavigation.choose(ORIGIN.add(-0.001, 0, 0),
                List.of(chair(START.east(8), WEST), outside), tried::add));
        assertTrue(tried.isEmpty());
    }

    @Test
    public void nearerTableWinsEvenIfAnotherTableHasACloserChair() {
        var fartherChair = chair(NEAR, EAST);
        var closerChair = chair(FAR, EAST);
        var tried = new ArrayList<Candidate>();
        assertTrue(MaidNavigation.choose(ORIGIN, List.of(closerChair, fartherChair), tried::add));
        assertEquals(List.of(fartherChair), tried);
    }

    @Test
    public void nearestChairAtOneTableWinsBeforeLowerSeatIndices() {
        var nearest = chair(NEAR, WEST);
        var tried = new ArrayList<Candidate>();
        assertTrue(MaidNavigation.choose(ORIGIN,
                List.of(chair(NEAR, NORTH), chair(NEAR, EAST), nearest), tried::add));
        assertEquals(List.of(nearest), tried);
    }

    @Test
    public void nearerCornerWinsAndKeepsBothOuterApproachesBeforeTheSideGaps() {
        var center = START.east(3).north(3);
        var options = TableSeats.positions(center, NORTH, ColorCards.GAME).stream()
                .map(seat -> new Candidate(center, seat)).toList();
        var tried = new ArrayList<Candidate>();
        assertTrue(MaidNavigation.choose(ORIGIN, options, tried::add));
        var seat = tried.get(0).seat();
        assertEquals(6, seat.index());
        assertEquals(center.south(2).west(2), seat.chair());
        assertEquals(List.of(SOUTH, WEST, NORTH, EAST), seat.bearing().approaches());
    }

    @Test
    public void blockedChairFallsBackAtSameTableThenOtherTableAndStopsAtSuccess() {
        var first = chair(NEAR, WEST);
        var second = chair(NEAR, EAST);
        var third = chair(FAR, EAST);
        var options = List.of(chair(FAR, WEST), third, second, first);
        for (var reachable : List.of(second, third)) {
            var tried = new ArrayList<Candidate>();
            assertTrue(MaidNavigation.choose(ORIGIN, options, candidate -> {
                tried.add(candidate);
                return candidate.equals(reachable);
            }));
            assertEquals(reachable == second ? List.of(first, second) : List.of(first, second, third), tried);
        }
    }

    @Test
    public void equalDistancesUseStableTableAndChairOrder() {
        var west = START.west(4);
        var north = chair(west, NORTH);
        var south = chair(west, SOUTH);
        var east = chair(NEAR, WEST);
        for (var options : List.of(List.of(east, south, north), List.of(north, south, east))) {
            var tried = new ArrayList<Candidate>();
            assertFalse(MaidNavigation.choose(ORIGIN, options, candidate -> {
                tried.add(candidate);
                return false;
            }));
            assertEquals(List.of(north, south, east), tried);
        }
    }

    @Test
    public void noReachablePathLeavesAllChairsAvailableForNextSearch() {
        var room = new GameRoom(Doudizhu.GAME, TableSeats.capacity(Doudizhu.GAME));
        var revision = room.startRevision();
        var options = List.of(chair(NEAR, NORTH), chair(NEAR, EAST), chair(NEAR, WEST));
        var tried = new ArrayList<Candidate>();
        assertFalse(MaidNavigation.choose(ORIGIN, options, candidate -> {
            assertTrue(room.canJoinMaid(candidate.seat().index(), 0b1011));
            tried.add(candidate);
            return false;
        }));
        assertEquals(List.of(options.get(2), options.get(0), options.get(1)), tried);
        assertEquals(revision, room.startRevision());
        assertTrue(room.members().isEmpty());
        assertTrue(room.maids().isEmpty());
        assertTrue(MaidNavigation.choose(ORIGIN, options, candidate ->
                room.joinMaid(new UUID(0, 1), candidate.seat().index(), 0b1011) == GameRoom.JoinResult.JOINED));
        assertEquals(3, room.members().get(0).chairIndex());
    }
}
