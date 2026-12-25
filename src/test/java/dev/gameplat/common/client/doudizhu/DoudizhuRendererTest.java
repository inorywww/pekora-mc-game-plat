package dev.gameplat.common.client.doudizhu;

import dev.gameplat.common.game.doudizhu.network.DoudizhuBoard;
import dev.gameplat.common.game.doudizhu.network.DoudizhuView;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import org.junit.Test;

import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static dev.gameplat.common.client.doudizhu.PokerSurfaces.HEIGHT;
import static dev.gameplat.common.client.doudizhu.PokerSurfaces.WIDTH;
import static org.junit.Assert.*;

public class DoudizhuRendererTest {
    @Test
    public void facingUsesAllFourPhysicalChairsWithoutCompressingTheGap() {
        for (Direction front : Direction.Plane.HORIZONTAL) {
            var side = front;
            for (int chair = 0; chair < 4; chair++) {
                assertEquals(side, DoudizhuRenderer.outward(front, chair));
                side = side.getClockWise();
            }
        }
    }

    @Test
    public void longestCombinationsKeepEveryCornerInOneRowClearOfOtherSeatsAndBottom() {
        for (int n = 1; n <= 20; n++) {
            var first = DoudizhuRenderer.slot(n, 0);
            for (int i = 0; i < n; i++) {
                var slot = DoudizhuRenderer.slot(n, i);
                assertEquals(first.y(), slot.y(), 0);
                assertEquals(-slot.x(), DoudizhuRenderer.slot(n, n - 1 - i).x(), 1e-6);
                assertTrue(Math.abs(slot.x()) + WIDTH / 2 < .65);
                assertTrue(-slot.y() - HEIGHT / 2 > .65 && -slot.y() + HEIGHT / 2 < 1);
                if (i > 0) {
                    var previous = DoudizhuRenderer.slot(n, i - 1);
                    assertTrue(slot.lift() > previous.lift());
                    assertTrue(slot.x() - previous.x() >= WIDTH * 20 / 64);
                }
            }
        }
        assertTrue(DoudizhuRenderer.slot(20, 1).x() - DoudizhuRenderer.slot(20, 0).x() < WIDTH);
    }

    @Test
    public void tenBacksRepresentUpToTwentyCardsWithoutChangingPublicCountOrShowingOwnHand() {
        for (int count = 0; count <= 20; count++) {
            var seat = new DoudizhuBoard.Seat(1, 3, "B", count, false, false, -1,
                    "", List.of(), false, "SEATED");
            assertTrue(DoudizhuRenderer.fan(seat, 1).isEmpty());
            assertEquals(Math.min(count, 10), DoudizhuRenderer.fan(seat, -1).size());
            assertEquals(Math.min(count, 10), DoudizhuRenderer.fan(seat, 2).size());
            assertEquals(count, seat.count());
        }
    }

    @Test
    public void selfOnlyAppliesAtMatchingLocationTableAndRound() {
        var world = ResourceLocation.tryParse("minecraft:overworld");
        var end = ResourceLocation.tryParse("minecraft:the_end");
        UUID table = new UUID(0, 1), round = new UUID(0, 2), other = new UUID(0, 3);
        var board = board(world, BlockPos.ZERO, table, round);
        var view = Optional.of(new DoudizhuView(board, 1, List.of(), Set.of(), 1, 1,
                false, false, false, List.of(), Optional.empty()));
        assertEquals(1, DoudizhuRenderer.viewerSeat(board, view));
        assertEquals(-1, DoudizhuRenderer.viewerSeat(board, Optional.empty()));
        for (var mismatch : List.of(board(end, BlockPos.ZERO, table, round),
                board(world, BlockPos.ZERO.above(), table, round), board(world, BlockPos.ZERO, other, round),
                board(world, BlockPos.ZERO, table, other))) {
            assertEquals(-1, DoudizhuRenderer.viewerSeat(mismatch, view));
        }
    }

    private static DoudizhuBoard board(ResourceLocation world, BlockPos center, UUID table, UUID round) {
        return new DoudizhuBoard(world, center, table, round, "FOLLOW", false,
                1, 0, -1, 1, 0, List.of(), List.of(), List.of());
    }
}
