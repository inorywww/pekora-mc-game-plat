package dev.gameplat.common.client.doudizhu;

import dev.gameplat.common.game.doudizhu.network.DoudizhuBoard;
import dev.gameplat.common.game.doudizhu.network.DoudizhuBoard.Seat;
import dev.gameplat.engine.games.doudizhu.round.Settlement;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import org.junit.Test;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.junit.Assert.*;

public class SeatDisplayTest {
    private static Seat seat(int id, int chair, int factor) {
        return new Seat(id, chair, "P" + id, 10, false, true, factor, "", List.of(), false, "SEATED");
    }

    private static DoudizhuBoard board(int multiplier, int a, int b, int c) {
        return new DoudizhuBoard(ResourceLocation.tryParse("minecraft:overworld"), BlockPos.ZERO,
                UUID.randomUUID(), UUID.randomUUID(), "FOLLOW", false, 15, 6, -1, multiplier, 0,
                List.of(), List.of(), List.of(seat(6, 0, a), seat(8, 2, b), seat(7, 3, c)));
    }

    @Test
    public void seatsRotateFromSelfAndSkipAnEmptyChair() {
        var table = board(1, 1, 1, 1);
        assertEquals(List.of(6, 7, 8), SeatDisplay.relative(table, 6).stream().map(Seat::id).toList());
        assertEquals(List.of(7, 8, 6), SeatDisplay.relative(table, 7).stream().map(Seat::id).toList());
        assertEquals(List.of(8, 6, 7), SeatDisplay.relative(table, 8).stream().map(Seat::id).toList());
    }

    @Test
    public void personalSharesAppearTogetherAndCapIndependently() {
        var secret = board(8, 2, 2, -1);
        for (int id : List.of(6, 7, 8)) {
            assertFalse(SeatDisplay.atCap(secret, id));
            assertTrue(SeatDisplay.amount(secret, id).isEmpty());
        }
        var revealed = board(8, 2, 2, 1);
        assertEquals(48, SeatDisplay.amount(revealed, 6).orElseThrow());
        var first = board(16, 2, 2, 1);
        assertTrue(SeatDisplay.atCap(first, 8));
        assertFalse(SeatDisplay.atCap(first, 7));
        assertEquals(96, SeatDisplay.amount(first, 6).orElseThrow());
        assertEquals(128, SeatDisplay.amount(board(128, 2, 2, 1), 6).orElseThrow());
    }

    @Test
    public void scoreSheetMatchesBothKindsOfSpringAndRocket() {
        for (int finisher : List.of(6, 7)) {
            var result = Settlement.calculate(6, finisher, 4, Map.of(6, true, 7, false, 8, true),
                    1, true, Map.of(6, 1, 7, finisher == 6 ? 0 : 1, 8, 0));
            var last = board(result.commonMultiplier(), 2, 2, 1);
            result.points().forEach((id, score) ->
                    assertEquals(Math.abs(score), SeatDisplay.amount(last, id).orElseThrow()));
        }
    }
}
