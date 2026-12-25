package dev.gameplat.common.client.doudizhu;

import dev.gameplat.common.client.ClientTabletops;
import dev.gameplat.common.game.doudizhu.network.DoudizhuBoard;
import dev.gameplat.common.game.doudizhu.network.DoudizhuBoard.Seat;
import dev.gameplat.common.game.doudizhu.network.DoudizhuTableUpdate;
import dev.gameplat.engine.games.doudizhu.cards.PokerCard;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import org.junit.After;
import org.junit.Test;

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
    public void everyPlayStaysVisibleButOnlyTheLastValidOneIsBright() {
        var earlier = seat(2, 3, List.of(fromId("spades_4"), fromId("spades_5"),
                fromId("spades_6"), fromId("spades_7"), fromId("spades_8")), false, false);
        var scene = new PokerTabletop(null, board(1, "FOLLOW", TARGET, PASS, LEADER, earlier), 0);
        assertTrue(scene.bright(LEADER));
        assertFalse(scene.bright(earlier));
        assertEquals(fromId("clubs_k"), scene.cards(1).get(0));
        assertEquals(5, scene.cards(2).size());
        assertTrue(scene.cards(0).isEmpty());
        assertFalse(scene.showPass(0, 0));

        var rocket = seat(0, 0, List.of(fromId("small_joker"), fromId("big_joker")), false, false);
        var pause = new PokerTabletop(scene, board(1, "PLAY_PAUSE", List.of(), rocket, LEADER, earlier), 1);
        assertTrue(pause.bright(rocket));
        assertFalse(pause.bright(LEADER));
        var finisher = new Seat(0, 0, "A", 0, false, false, 1, "", List.of(fromId("clubs_2")), false, "SEATED");
        var finish = new PokerTabletop(null, board(1, "FINISH", List.of(), finisher, LEADER, earlier), 2);
        assertTrue(finish.bright(finisher));
        assertFalse(finish.bright(LEADER));
    }

    @Test
    public void passExpiresWithoutReplayingOnClockRefreshAndRematchDropsIt() {
        var deciding = seat(0, 0, List.of(), true, false);
        var start = new PokerTabletop(null, board(1, "FOLLOW", TARGET, deciding, LEADER, OTHER), 0);
        var pause = new PokerTabletop(start, board(1, "PLAY_PAUSE", TARGET, PASS, LEADER, OTHER), 100);
        assertTrue(pause.showPass(0, 100));
        var refresh = new PokerTabletop(pause, pause.board(), 500);
        assertTrue(refresh.showPass(0, 899));
        assertFalse(refresh.showPass(0, 900));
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
        assertFalse(skipped.showPass(0, 2900));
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
        assertFalse(next.showPass(2, 3800));
        assertEquals(BOTTOM, next.board().bottom());
        for (var seat : next.board().seats()) assertTrue(next.cards(seat.id()).isEmpty());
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
