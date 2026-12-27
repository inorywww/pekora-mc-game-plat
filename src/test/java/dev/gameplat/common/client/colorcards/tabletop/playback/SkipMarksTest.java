package dev.gameplat.common.client.colorcards.tabletop.playback;

import dev.gameplat.common.client.colorcards.tabletop.playback.SkipMarks.Mark;
import dev.gameplat.common.game.colorcards.view.ColorCardsTabletop;
import dev.gameplat.common.game.colorcards.view.ColorCardsTabletop.Hand;
import dev.gameplat.common.game.colorcards.view.ColorCardsTabletop.Phase;
import dev.gameplat.engine.games.colorcards.event.CardEffect;
import dev.gameplat.engine.games.colorcards.event.PublicAction;
import dev.gameplat.engine.games.colorcards.view.PublicPiles;
import dev.gameplat.engine.games.colorcards.view.PublicTurn;
import org.junit.Test;

import java.util.List;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.UUID;
import java.util.stream.IntStream;

import static dev.gameplat.engine.games.colorcards.card.CardColor.BLUE;
import static dev.gameplat.engine.games.colorcards.card.CardKind.SKIP;
import static org.junit.Assert.*;

public class SkipMarksTest {
    private static final UUID TABLE = new UUID(3, 1);
    private static final UUID ROUND = new UUID(3, 2);
    private static final List<Hand> PAIR = List.of(new Hand(20, 0, Optional.empty(), 5),
            new Hand(10, 7, Optional.empty(), 5));
    private static final List<Hand> EIGHT = IntStream.of(0, 4, 1, 5, 2, 6, 3, 7)
            .mapToObj(c -> new Hand(10 + c, c, Optional.empty(), 5)).toList();
    private static final PublicAction SKIP_TEN = skip(20, 10);

    private static PublicAction skip(int source, int target) {
        return new PublicAction(List.of(new PublicAction.Played(source, BLUE, SKIP, -1),
                new CardEffect.Skipped(source, target)));
    }

    private static ColorCardsTabletop view(List<Hand> hands, int turn, boolean clockwise, int transition) {
        return new ColorCardsTabletop(TABLE, ROUND, Phase.PLAYING, new PublicPiles(70, 2, SKIP, -1, BLUE, false),
                hands, Optional.of(new PublicTurn(turn, false, clockwise, 0, Optional.empty(), transition)));
    }

    private static TabletopPlayback playing(ColorCardsTabletop before) {
        var playback = new TabletopPlayback();
        playback.receive(before, List.of(), 0);
        return playback;
    }

    @Test
    public void imprintFollowsTheStampThenStaysTwoSecondsWithoutExtendingTheTurn() {
        var board = view(PAIR, 20, true, 0);
        var playback = playing(board);
        var transition = view(PAIR, 10, true, 2000);
        playback.receive(transition, List.of(SKIP_TEN), 0);
        assertTrue(playback.skipMarks(619).isEmpty());
        assertEquals(10, playback.scene(620).stampedSeat());
        var ink = List.of(new Mark(7, 1));
        assertEquals(ink, playback.skipMarks(620));
        assertFalse(playback.hasMotion(1100));
        assertEquals(-1, playback.scene(1100).stampedSeat());
        playback.receive(transition, List.of(), 1200);
        assertEquals(ink, playback.skipMarks(1999));
        playback.receive(board, List.of(), 2000);
        assertEquals(ink, playback.skipMarks(2700));
        assertEquals(List.of(new Mark(7, .5f)), playback.skipMarks(2900));
        assertTrue(playback.skipMarks(3100).isEmpty());
    }

    @Test
    public void compressedCuesAndEarlyTransitionCompletionKeepTheOriginalDeadline() {
        var board = view(PAIR, 20, true, 0);
        var playback = playing(board);
        playback.receive(view(PAIR, 10, true, 660), List.of(SKIP_TEN), 0);
        // 飞牌压到 180 ms，木章压到 480 ms，触桌点同步移至 372 ms。
        assertTrue(playback.skipMarks(371).isEmpty());
        assertEquals(10, playback.scene(372).stampedSeat());
        assertEquals(List.of(new Mark(7, 1)), playback.skipMarks(372));
        playback.receive(board, List.of(), 590);
        assertFalse(playback.hasMotion(590));
        assertEquals(List.of(new Mark(7, .5f)), playback.skipMarks(2460));
        assertTrue(playback.skipMarks(2660).isEmpty());
    }

    @Test
    public void reversedSkipsUseTwoDifferentCornerSeatsAndExpireIndependentlyEvenIfFramesAreMissed() {
        var playback = playing(view(EIGHT, 10, false, 0));
        playback.receive(view(EIGHT, 12, false, 0), List.of(skip(10, 17), skip(13, 16)), 0);
        assertEquals(List.of(new Mark(7, 1), new Mark(6, 1)), playback.skipMarks(2300));
        assertEquals(List.of(new Mark(6, 1)), playback.skipMarks(3100));
        playback.receive(view(EIGHT, 16, true, 0), List.of(), 3150);
        assertTrue(playback.skipMarks(3150).isEmpty());
    }

    @Test
    public void secondStampReplacesTheFirstAtContactWithoutBlankFramesOrDoubleInk() {
        var board = view(PAIR, 20, true, 0);
        var playback = playing(board);
        playback.receive(board, List.of(SKIP_TEN), 0);
        playback.receive(board, List.of(SKIP_TEN), 2300);
        assertEquals(List.of(new Mark(7, .5f)), playback.skipMarks(2900));
        assertEquals(List.of(new Mark(7, 1)), playback.skipMarks(3100));
        assertTrue(playback.skipMarks(5400).isEmpty());
    }

    @Test
    public void onlyResolvedSkipsCreateInkAndALaterActionByThatSeatCancelsIt() {
        var board = view(PAIR, 20, true, 0);
        var played = new PublicAction.Played(20, BLUE, SKIP, -1);
        var playback = playing(board);
        playback.receive(board, List.of(new PublicAction(List.of(played))), 0);
        assertTrue(playback.skipMarks(800).isEmpty());
        playback.receive(board, List.of(new PublicAction(List.of(played,
                new CardEffect.PenaltySent(20, 10, SKIP, 2)))), 900);
        assertTrue(playback.skipMarks(2000).isEmpty());
        var pass = new PublicAction(List.of(new CardEffect.TurnPassed(10, false)));
        playback.receive(board, List.of(SKIP_TEN, pass), 2300);
        assertTrue(playback.skipMarks(3400).isEmpty());
        playback.receive(board, List.of(SKIP_TEN), 3500);
        assertFalse(playback.skipMarks(4600).isEmpty());
        playback.receive(board, List.of(pass), 4750);
        assertTrue(playback.skipMarks(4750).isEmpty());
    }

    @Test
    public void pausedInterruptedSettledAndReplacedRoundsCannotReplayInk() {
        var board = view(PAIR, 20, true, 0);
        for (long at : new long[]{500, 1200}) {
            var playback = playing(board);
            playback.receive(board, List.of(SKIP_TEN), 0);
            playback.interrupt();
            playback.receive(board, List.of(SKIP_TEN), at);
            assertTrue(playback.skipMarks(at + 1200).isEmpty());
            playback = playing(board);
            playback.receive(board, List.of(SKIP_TEN), 0);
            playback.receive(new ColorCardsTabletop(TABLE, ROUND, Phase.PAUSED, board.piles(), PAIR, board.turn()),
                    List.of(), at);
            playback.receive(board, List.of(), at + 100);
            assertTrue(playback.skipMarks(at + 200).isEmpty());
            playback = playing(board);
            playback.receive(board, List.of(SKIP_TEN), 0);
            playback.receive(new ColorCardsTabletop(TABLE, new UUID(3, 3), Phase.PLAYING, board.piles(), PAIR,
                    board.turn()), List.of(), at);
            assertTrue(playback.skipMarks(at + 200).isEmpty());
            playback = playing(board);
            playback.receive(board, List.of(SKIP_TEN), 0);
            playback.receive(new ColorCardsTabletop(TABLE, ROUND, Phase.SETTLED, board.piles(), PAIR, Optional.empty()),
                    List.of(new PublicAction(List.of(new PublicAction.Played(20, BLUE, SKIP, -1),
                            new PublicAction.RoundEnded(OptionalInt.of(20))))), at);
            assertTrue(playback.skipMarks(at + 200).isEmpty());
        }
    }
}
