package dev.gameplat.common.client.doudizhu;

import dev.gameplat.common.client.ClientTabletops;
import dev.gameplat.common.client.doudizhu.animation.TableAnimation;
import dev.gameplat.common.game.doudizhu.network.DoudizhuBoard;
import dev.gameplat.common.game.doudizhu.network.DoudizhuBoard.Seat;
import dev.gameplat.common.game.doudizhu.network.DoudizhuTableUpdate;
import dev.gameplat.engine.games.doudizhu.cards.PokerCard;
import dev.gameplat.engine.games.doudizhu.cards.Rank;
import dev.gameplat.engine.games.doudizhu.cards.Suit;
import dev.gameplat.engine.games.doudizhu.rules.PlayKind;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import org.junit.After;
import org.junit.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static dev.gameplat.engine.games.doudizhu.cards.PokerCard.fromId;
import static org.junit.Assert.*;

public class PokerTabletopTest {
    private static final ResourceLocation WORLD = ResourceLocation.tryParse("minecraft:overworld");
    private static final List<PokerCard> BOTTOM = PokerCard.deck().subList(0, 3);
    private static final List<PokerCard> TARGET = List.of(fromId("clubs_9"), fromId("clubs_10"),
            fromId("clubs_j"), fromId("clubs_q"), fromId("clubs_k"));
    private static final Seat LEADER = seat(1, 1, TARGET, false, false);
    private static final Seat PASS = seat(0, 0, List.of(), false, true);
    private static final Seat OTHER = seat(2, 3, List.of(), false, false);

    private static Seat seat(int id, int chair, List<PokerCard> cards, boolean acting, boolean passed) {
        return new Seat(id, chair, "Player" + id, 5, acting, false, 1, "", cards, passed, "SEATED");
    }

    private static DoudizhuBoard board(int round, String phase, List<PokerCard> target, Seat... seats) {
        return new DoudizhuBoard(WORLD, BlockPos.ZERO, new UUID(0, 1), new UUID(1, round),
                phase, false, 5, 1, -1, 1, 0, BOTTOM, target, List.of(seats));
    }

    @After
    public void clear() {
        ClientTabletops.clearPoker();
    }

    @Test
    public void onlyTheLastValidPlayIsVisibleEvenWithoutPreviousSnapshots() {
        var earlier = seat(2, 3, List.of(fromId("spades_4"), fromId("spades_5"),
                fromId("spades_6"), fromId("spades_7"), fromId("spades_8")), false, false);
        var scene = new PokerTabletop(null, board(1, "FOLLOW", TARGET, PASS, LEADER, earlier), 0);
        var row = scene.center().orElseThrow();
        assertEquals(1, row.seat());
        assertEquals(LEADER.chair(), row.chair());
        assertEquals(5, row.cards().size());
        assertEquals(fromId("clubs_k"), row.cards().get(0));
        assertFalse(scene.showPass(0, 0));

        var rocket = seat(0, 0, List.of(fromId("small_joker"), fromId("big_joker")), false, false);
        var pause = new PokerTabletop(scene, board(1, "PLAY_PAUSE", List.of(), rocket, LEADER, earlier), 1);
        assertEquals(0, pause.center().orElseThrow().seat());
        assertEquals(pause.center(), new PokerTabletop(null, pause.board(), 5).center());
        var finisher = new Seat(0, 0, "A", 0, false, false, 1, "", List.of(fromId("clubs_2")), false, "SEATED");
        var finish = new PokerTabletop(null, board(1, "FINISH", List.of(), finisher, LEADER, earlier), 2);
        assertEquals(finisher.cards(), finish.center().orElseThrow().cards());
        var rematch = new PokerTabletop(finish, board(2, "DEAL", List.of(), PASS, LEADER, OTHER), 3);
        assertTrue(rematch.center().isEmpty());
        assertTrue(rematch.motion().isEmpty());
    }

    @Test
    public void longestStraightAndTwentyCardAirplaneUseTheSameRowOnJoinAndDuringFlight() {
        var lead = new PokerTabletop(null, board(1, "LEAD", List.of(), PASS,
                seat(1, 1, List.of(), true, false), OTHER), 0);
        var straight = PokerCard.deck().stream().filter(c -> c.rank().compareTo(Rank.ACE) <= 0
                && c.suit() == Suit.CLUBS).toList();
        var play = new PokerTabletop(lead, board(1, "PLAY_PAUSE", straight,
                PASS, seat(1, 1, straight, false, false), OTHER), 100);
        assertEquals(12, play.center().orElseThrow().cards().size());
        assertEquals(PlayKind.STRAIGHT, TableAnimation.sample(play.motion(), 150).pattern().kind());
        assertEquals(play.center(), new PokerTabletop(null, play.board(), 200).center());
        var cards = new ArrayList<PokerCard>();
        for (var rank : List.of(Rank.SEVEN, Rank.EIGHT, Rank.NINE, Rank.TEN)) {
            cards.addAll(PokerCard.deck().stream().filter(c -> c.rank() == rank).limit(3).toList());
        }
        for (var rank : List.of(Rank.THREE, Rank.FOUR, Rank.FIVE, Rank.TWO)) {
            cards.addAll(PokerCard.deck().stream().filter(c -> c.rank() == rank).limit(2).toList());
        }
        var last = new Seat(1, 1, "A", 0, false, false, 1, "", cards, false, "SEATED");
        var finish = new PokerTabletop(lead, board(1, "FINISH", List.of(), PASS, last, OTHER), 100);
        assertEquals(PlayKind.AIRPLANE_PAIRS, TableAnimation.sample(finish.motion(), 150).pattern().kind());
        assertEquals(20, finish.center().orElseThrow().cards().size());
        assertEquals(finish.center().get().cards(), finish.motion().orElseThrow().cards());
        var rejoined = new PokerTabletop(null, finish.board(), 600);
        assertEquals(finish.center(), rejoined.center());
        assertTrue(rejoined.motion().isEmpty());
    }

    @Test
    public void manualPassesKeepOnlyTheLeaderUntilClearAndNeverReplayTheSlide() {
        var first = new PokerTabletop(null, board(1, "PLAY_PAUSE", TARGET, PASS, LEADER, OTHER), 0);
        var choice = new PokerTabletop(first, board(1, "FOLLOW", TARGET, PASS, LEADER,
                seat(2, 3, List.of(), true, false)), 1000);
        var both = board(1, "PLAY_PAUSE", List.of(), PASS, LEADER, seat(2, 3, List.of(), false, true));
        var second = new PokerTabletop(choice, both, 1100);
        assertTrue(first.center().isPresent());
        assertEquals(first.center(), second.center());
        assertEquals(first.center(), new PokerTabletop(null, both, 1200).center());
        assertTrue(second.motion().isEmpty());
        var next = new PokerTabletop(second, board(1, "LEAD", List.of(),
                PASS, seat(1, 1, List.of(), true, false), OTHER), 2100);
        assertTrue(next.center().isEmpty());
        assertEquals(PokerMotion.Kind.CLEAR, next.motion().orElseThrow().kind());
        assertEquals(first.center().orElseThrow().cards(), TableAnimation.sample(next.motion(), 2200).gathered());
        assertTrue(TableAnimation.sample(next.motion(), 2380).gathered().isEmpty());
    }

    @Test
    public void passExpiresWithoutReplayingOnClockRefreshAndRematchDropsIt() {
        var deciding = seat(0, 0, List.of(), true, false);
        var start = new PokerTabletop(null, board(1, "FOLLOW", TARGET, deciding, LEADER, OTHER), 0);
        var pause = new PokerTabletop(start, board(1, "PLAY_PAUSE", TARGET, PASS, LEADER, OTHER), 100);
        assertTrue(pause.showPass(0, 100));
        var refresh = new PokerTabletop(pause, pause.board(), 500);
        assertTrue(refresh.showPass(0, 1099));
        assertFalse(refresh.showPass(0, 1100));
        var frame = TableAnimation.sample(refresh.motion(), 600);
        var cue = DoudizhuRenderer.feedback(refresh, PASS, frame, 600).orElseThrow();
        assertTrue(cue.pass());
        assertEquals(.5f, cue.time(), .001);
        assertEquals(MatchHud.text("pass"), cue.label());
        assertTrue(DoudizhuRenderer.feedback(refresh, PASS, frame, 1100).isEmpty());
        var rematch = new PokerTabletop(pause, board(2, "FOLLOW", TARGET, PASS, LEADER, OTHER), 500);
        assertFalse(rematch.showPass(0, 500));
    }

    @Test
    public void retainedPassOnlyReplaysAfterTheNewTargetSkipsThatSeat() {
        var low = List.of(fromId("spades_4"), fromId("spades_5"), fromId("spades_6"),
                fromId("spades_7"), fromId("spades_8"));
        var previous = seat(2, 3, low, false, false);
        var old = new PokerTabletop(null, board(1, "FOLLOW", low,
                PASS, seat(1, 1, List.of(), true, false), previous), 0);
        var pause = new PokerTabletop(old, board(1, "PLAY_PAUSE", TARGET, PASS, LEADER, previous), 100);
        assertFalse(pause.showPass(0, 100));
        var manual = new PokerTabletop(pause, board(1, "FOLLOW", TARGET,
                seat(0, 0, List.of(), true, true), LEADER, previous), 700);
        assertFalse(manual.showPass(0, 700));
        var skipped = new PokerTabletop(pause, board(1, "FOLLOW", TARGET,
                PASS, LEADER, seat(2, 3, low, true, false)), 2100);
        assertTrue(skipped.showPass(0, 2100));
        assertFalse(skipped.showPass(0, 3100));
    }

    @Test
    public void twoDirectPassesNeverDelayFollowingOrRelightingTheLead() {
        var first = new PokerTabletop(null, board(1, "FOLLOW", TARGET,
                seat(0, 0, List.of(), true, false), LEADER, OTHER), 1000);
        var second = new PokerTabletop(first, board(1, "FOLLOW", TARGET,
                PASS, LEADER, seat(2, 3, List.of(), true, false)), 4000);
        assertTrue(second.showPass(0, 4999));
        assertFalse(second.showPass(0, 5000));
        assertFalse(second.showPass(2, 6999));
        var next = new PokerTabletop(second, board(1, "LEAD", List.of(),
                seat(0, 0, List.of(), false, false), seat(1, 1, List.of(), true, false), OTHER), 7000);
        assertTrue(next.center().isEmpty());
        assertTrue(next.showPass(2, 7000));
        assertFalse(next.showPass(0, 7000));
        assertFalse(new PokerTabletop(next, next.board(), 7900).showPass(2, 8000));
    }

    @Test
    public void consecutiveAutomaticPassesClearPlaysAndKeepBottomAcrossAnEmptyChair() {
        var before = new PokerTabletop(null, board(1, "PLAY_PAUSE", TARGET,
                seat(0, 0, List.of(), false, false), LEADER, OTHER), 0);
        var first = new PokerTabletop(before, board(1, "PLAY_PAUSE", TARGET, PASS, LEADER, OTHER), 2000);
        assertTrue(first.showPass(0, 2000));
        var next = new PokerTabletop(first, board(1, "LEAD", List.of(),
                seat(0, 0, List.of(), false, false), seat(1, 1, List.of(), true, false), OTHER), 3000);
        assertFalse(next.showPass(0, 3000));
        assertTrue(next.showPass(2, 3000));
        assertFalse(next.showPass(2, 4000));
        assertEquals(BOTTOM, next.board().bottom());
        assertTrue(next.center().isEmpty());
    }

    @Test
    public void publicIndexChecksLocationReplacesRoundsAndDropsSettledTables() {
        var first = board(1, "FOLLOW", TARGET, PASS, LEADER, OTHER);
        ClientTabletops.receivePoker(new DoudizhuTableUpdate(WORLD, BlockPos.ZERO.above(), Optional.of(first)));
        assertTrue(ClientTabletops.pokerAt(WORLD, BlockPos.ZERO.above()).isEmpty());
        assertTrue(ClientTabletops.pokerAt(WORLD, BlockPos.ZERO).isEmpty());
        for (var snapshot : List.of(first, board(2, "LEAD", List.of()))) {
            ClientTabletops.receivePoker(new DoudizhuTableUpdate(WORLD, BlockPos.ZERO, Optional.of(snapshot)));
            assertEquals(snapshot, ClientTabletops.pokerAt(WORLD, BlockPos.ZERO).orElseThrow().board());
        }
        ClientTabletops.receivePoker(new DoudizhuTableUpdate(WORLD, BlockPos.ZERO,
                Optional.of(board(2, "SETTLED", List.of()))));
        assertTrue(ClientTabletops.pokerAt(WORLD, BlockPos.ZERO).isEmpty());
    }
}
