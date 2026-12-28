package dev.gameplat.common.client.doudizhu;

import dev.gameplat.common.client.doudizhu.animation.TableAnimation;
import dev.gameplat.common.game.doudizhu.network.DoudizhuBoard;
import dev.gameplat.common.game.doudizhu.network.DoudizhuBoard.Seat;
import dev.gameplat.common.game.doudizhu.network.DoudizhuTableUpdate;
import dev.gameplat.common.game.doudizhu.network.DoudizhuView;
import dev.gameplat.common.game.doudizhu.network.PokerCodec;
import dev.gameplat.engine.games.doudizhu.cards.PokerCard;
import dev.gameplat.engine.games.doudizhu.round.Settlement.Spring;
import io.netty.buffer.Unpooled;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import org.junit.Test;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static dev.gameplat.common.client.doudizhu.PokerMotion.Kind.*;
import static org.junit.Assert.*;

public class PokerMotionTest {
    private static final UUID TABLE = new UUID(23, 1), ROUND = new UUID(23, 2);
    private static final List<PokerCard> HAND = PokerCard.deck().stream().limit(20).sorted(PokerCard.HAND_ORDER).toList();
    private static final List<PokerCard> BOTTOM = List.of(HAND.get(4), HAND.get(7), HAND.get(12));
    private static final List<PokerCard> ROCKET = List.of(PokerCard.fromId("big_joker"), PokerCard.fromId("small_joker"));

    private static DoudizhuBoard board(String phase, List<PokerCard> played, boolean paused) {
        Seat first = new Seat(7, 3, "A", phase.equals("FINISH") ? 0 : 17, phase.equals("LEAD"), false,
                1, phase.equals("SHOW_BID") ? "ROB" : "", played, false, "SEATED");
        var other = new Seat(8, 1, "B", 17, false, false, 1, "", List.of(), false, "SEATED");
        var third = new Seat(9, 0, "C", 17, false, false, 1, "", List.of(), false, "SEATED");
        return new DoudizhuBoard(ResourceLocation.tryParse("minecraft:overworld"), BlockPos.ZERO, TABLE, ROUND, phase,
                paused, 0, 7, phase.equals("ROB") ? 8 : 7, 2, 0, BOTTOM, List.of(), List.of(first, other, third));
    }

    private static PokerTabletop next(PokerTabletop last, String phase, int time) {
        return new PokerTabletop(last, board(phase, List.of(), false), time);
    }

    private static DoudizhuView view(DoudizhuBoard board) {
        return new DoudizhuView(board, 7, HAND, Set.of(), 42, 3, false, true, true, List.of(), Optional.empty());
    }

    @Test
    public void seatCountsAndPersonalHandAdvanceOnTheSameBatch() {
        var board = board("DEAL", List.of(), false);
        var scene = new PokerTabletop(null, board, true, Spring.NONE, 200);
        var player = new DoudizhuView(board, 7, HAND.subList(0, 17), Set.of(), 42, 3,
                false, true, true, List.of(), Optional.empty());
        int expected = 0;
        for (int i = 0; i < 4; i++) {
            long landing = 200 + 700 + i * 360;
            var flying = TableAnimation.sample(scene.motion(), landing - 1);
            assertEquals(expected, flying.arrived(17));
            var landed = TableAnimation.sample(scene.motion(), landing);
            expected = List.of(4, 9, 13, 17).get(i);
            assertEquals(expected, MatchHud.visibleCards(player, landed).size());
            for (var seat : board.seats()) assertEquals(expected, landed.arrived(seat.count()));
        }
    }

    @Test
    public void liveDealBatchesOnceButReconnectUsesWholeHandAndDecisionNeverWaits() {
        var board = board("DEAL", List.of(), false);
        var fresh = new PokerTabletop(null, board, true, Spring.NONE, 200);
        assertEquals(DEAL, fresh.motion().orElseThrow().kind());
        var refresh = new PokerTabletop(fresh, board, true, Spring.NONE, 400);
        assertSame(fresh.motion().get(), refresh.motion().orElseThrow());
        assertFalse(fresh.continuesMotionOf(null));
        assertTrue(refresh.continuesMotionOf(fresh));
        assertFalse(next(refresh, "CALL", 1101).continuesMotionOf(refresh));
        assertFalse(next(refresh, "DEAL", 2200).continuesMotionOf(refresh));
        assertTrue(MatchHud.visibleCards(view(board), TableAnimation.sample(fresh.motion(), 300)).isEmpty());
        var partial = MatchHud.visibleCards(view(board), TableAnimation.sample(refresh.motion(), 1100));
        assertFalse(partial.isEmpty());
        assertTrue(partial.size() < HAND.size());
        assertTrue(next(refresh, "CALL", 1101).motion().isEmpty());
        var joined = new PokerTabletop(null, board, 1100);
        assertTrue(joined.motion().isEmpty());
        assertEquals(HAND, MatchHud.visibleCards(view(board), TableAnimation.sample(joined.motion(), 1100)));
    }

    @Test
    public void biddingKeepsItsOriginAndTheThreeBottomCardsJoinTheSortedHandTogether() {
        var bid = next(next(null, "ROB", 0), "SHOW_BID", 100);
        assertEquals(BID, bid.motion().orElseThrow().kind());
        assertEquals(7, bid.motion().get().seat());
        assertEquals(8, next(bid, "SHOW_BID", 700).previousCandidate());
        var lord = next(bid, "LANDLORD", 1100);
        assertEquals(LANDLORD, lord.motion().orElseThrow().kind());
        var reveal = next(lord, "REVEAL", 2100);
        var view = view(reveal.board());
        var motion = reveal.motion().orElseThrow();
        assertEquals(3000, motion.duration());
        var original = HAND.stream().filter(card -> !BOTTOM.contains(card)).toList();
        for (int offset : List.of(0, 449, 1050, 2099, 2100, 2699, 2700, 2999, 3000, 3100)) {
            var refreshed = next(reveal, "REVEAL", 2100 + offset);
            assertSame(motion, refreshed.motion().orElseThrow());
            var frame = TableAnimation.sample(refreshed.motion(), 2100 + offset);
            assertEquals(offset < 2700 ? original : HAND, MatchHud.visibleCards(view, frame));
            assertEquals(offset >= 2700 && offset < 3000, frame.bottomArrived());
            if (offset >= 2700) {
                assertEquals(DoudizhuRenderer.Bottom.NONE, DoudizhuRenderer.bottomState(refreshed, frame));
            }
        }
        var choice = next(reveal, "DOUBLE", 5100);
        assertTrue(choice.motion().isEmpty());
        var doubles = next(choice, "SHOW_DOUBLES", 6000);
        assertEquals(DOUBLES, doubles.motion().orElseThrow().kind());
        assertTrue(MatchHud.pulse(TableAnimation.sample(doubles.motion(), 6350)) > 1);
    }

    @Test
    public void restoreDuringRevealUsesTheWholeHandWithoutAnotherFlight() {
        var reveal = next(next(null, "LANDLORD", 0), "REVEAL", 1000);
        var paused = new PokerTabletop(reveal, board("REVEAL", List.of(), true), 2000);
        for (var last : List.of(paused, next(paused, "REVEAL", 2100), next(null, "REVEAL", 2100))) {
            assertTrue(last.motion().isEmpty());
            assertEquals(HAND, MatchHud.visibleCards(view(last.board()), TableAnimation.sample(last.motion(), 2100)));
        }
    }

    @Test
    public void bombUsesTheLongerClockOnlyWhenPlayContinues() {
        var turn = next(null, "LEAD", 0);
        var quad = List.of("hearts_3", "diamonds_3", "clubs_3", "spades_3").stream().map(PokerCard::fromId).toList();
        var durations = Map.of(quad.subList(0, 1), 1000, quad, 2000, ROCKET, 2000);
        durations.forEach((hand, duration) -> {
            var play = new PokerTabletop(turn, board("PLAY_PAUSE", hand, false), 500);
            var end = new PokerTabletop(turn, board("FINISH", hand, false), 500);
            assertEquals(duration.intValue(), play.motion().orElseThrow().duration());
            assertEquals(2000, end.motion().orElseThrow().duration());
        });
    }

    @Test
    public void lastRocketAndCounterSpringUseOneFinishWindowAndDoNotReplay() {
        var previous = next(null, "FOLLOW", 0);
        var board = board("FINISH", ROCKET, false);
        var out = new FriendlyByteBuf(Unpooled.buffer());
        try {
            var packet = new DoudizhuTableUpdate(board.dimension(), board.center(), Optional.of(board), false, Spring.COUNTER_SPRING);
            PokerCodec.writeTable(packet, out);
            var decoded = PokerCodec.readTable(out);
            assertEquals(packet, decoded);
            assertFalse(out.isReadable());
            var scene = new PokerTabletop(previous, decoded.board().orElseThrow(), false, decoded.spring(), 200);
            var motion = scene.motion().orElseThrow();
            assertEquals(PLAY, motion.kind());
            assertEquals(Spring.COUNTER_SPRING, motion.spring());
            assertEquals(2000, motion.duration());
            assertEquals(ROCKET, motion.cards());
            assertTrue(motion.active(2199));
            assertFalse(motion.active(2200));
            assertSame(motion, new PokerTabletop(scene, board, 600).motion().orElseThrow());
            assertTrue(new PokerTabletop(null, board, false, decoded.spring(), 600).motion().isEmpty());
            var paused = new PokerTabletop(scene, board("FINISH", ROCKET, true), 900);
            assertTrue(paused.motion().isEmpty());
            assertTrue(new PokerTabletop(paused, board, 1000).motion().isEmpty());
        } finally {
            out.release();
        }
    }

    @Test
    public void rocketClearsAtTheLeaderWithoutReplayingOnNextTick() {
        var lead = next(null, "LEAD", 0);
        var play = new PokerTabletop(lead, board("PLAY_PAUSE", ROCKET, false), 1);
        assertEquals(2000, play.motion().orElseThrow().duration());
        var clear = next(play, "LEAD", 2001);
        assertEquals(CLEAR, clear.motion().orElseThrow().kind());
        assertEquals(7, clear.motion().get().seat());
        assertEquals(ROCKET, clear.motion().get().cards());
        assertTrue(next(clear, "LEAD", 3501).motion().isEmpty());
    }
}
