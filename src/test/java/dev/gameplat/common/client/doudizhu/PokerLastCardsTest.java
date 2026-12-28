package dev.gameplat.common.client.doudizhu;

import dev.gameplat.common.client.doudizhu.animation.TableAnimation;
import dev.gameplat.common.client.effect.LastCardMarker;
import dev.gameplat.common.game.doudizhu.network.DoudizhuBoard;
import dev.gameplat.common.game.doudizhu.network.DoudizhuBoard.Seat;
import dev.gameplat.common.game.doudizhu.network.DoudizhuView;
import dev.gameplat.engine.games.doudizhu.cards.PokerCard;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import org.junit.Test;

import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.junit.Assert.*;

public class PokerLastCardsTest {
    private static final List<PokerCard> PLAY = List.of(PokerCard.fromId("clubs_k"));

    private static DoudizhuBoard board(int round, String phase, int count, boolean paused) {
        var target = phase.equals("LEAD") ? List.<PokerCard>of() : PLAY;
        var actor = new Seat(5, 0, "A", count, false, false, 1, "", target, false, "SEATED",
                Optional.empty(), true);
        var human = new Seat(6, 3, "B", 1, false, false, 1, "", List.of(), false, "SEATED");
        var third = new Seat(7, 2, "C", 2, false, false, 1, "", List.of(), true, "SEATED");
        return new DoudizhuBoard(ResourceLocation.tryParse("minecraft:overworld"), BlockPos.ZERO, new UUID(1, 1),
                new UUID(2, round), phase, paused, 1, 6, -1, 2, 0, List.of(), target, List.of(actor, human, third));
    }

    private static DoudizhuView view(DoudizhuBoard board, int self) {
        return new DoudizhuView(board, self, List.of(), Set.of(), 1, 1, false, false,
                true, List.of(), Optional.empty());
    }

    @Test
    public void waitsForPlayArrivalAndKeepsSimultaneousSeatsIndependent() {
        var old = new PokerTabletop(null, board(1, "LEAD", 2, false), 0);
        var next = board(1, "PLAY_PAUSE", 1, false);
        var scene = new PokerTabletop(old, next, 100);
        var maid = next.seats().get(0);
        long landing = 100 + TableAnimation.PLAY_ARRIVAL_MS;
        assertNull(PokerLastCards.marker(scene, maid, 0, landing - 1));
        assertEquals(new LastCardMarker(0), PokerLastCards.marker(scene, maid, 0, landing));
        assertEquals(LastCardMarker.STEADY, PokerLastCards.marker(scene, next.seats().get(1), 0, 150).age());
        assertNull(PokerLastCards.marker(scene, next.seats().get(2), 0, 150));
        var repeat = new PokerTabletop(scene, next, landing + 40);
        assertEquals(40, PokerLastCards.marker(repeat, maid, 0, landing + 40).age());
        var follow = new PokerTabletop(repeat, board(1, "FOLLOW", 1, false), landing + 500);
        assertTrue(PokerLastCards.marker(follow, maid, 0, landing + 1499).notifying());
        assertFalse(PokerLastCards.marker(follow, maid, 0, landing + 1500).notifying());
        assertNull(PokerLastCards.marker(follow, board(1, "FOLLOW", 0, false).seats().get(0), 0, landing + 600));
        assertEquals(LastCardMarker.STEADY, PokerLastCards.marker(repeat, maid, 150, landing + 40).age());
    }

    @Test
    public void staleSeatCannotDisplayAnotherOperatorsNotice() {
        var before = new PokerTabletop(null, board(1, "LEAD", 2, false), 0);
        var next = board(1, "PLAY_PAUSE", 1, false);
        var scene = new PokerTabletop(before, next, 100);
        var replacement = new Seat(5, 0, "Other", 1, false, false, 1, "", PLAY, false, "SEATED");
        assertEquals(LastCardMarker.STEADY, PokerLastCards.marker(scene, replacement, 0, 400).age());
    }

    @Test
    public void noPopWhenSubscribingResumingOrChangingRounds() {
        var board = board(1, "PLAY_PAUSE", 1, false);
        var first = new PokerTabletop(null, board, 0);
        var paused = new PokerTabletop(first, board(1, "PLAY_PAUSE", 1, true), 60);
        var resumed = new PokerTabletop(paused, board, 120);
        var another = new PokerTabletop(first, board(2, "PLAY_PAUSE", 1, false), 140);
        for (var scene : List.of(first, paused, resumed, another)) {
            assertEquals(LastCardMarker.STEADY, PokerLastCards.marker(scene, board.seats().get(0), 0, 320).age());
        }
    }

    @Test
    public void onlyThisTablesParticipantSeesMarkersUntilEitherChannelFinishes() {
        var board = board(1, "FOLLOW", 1, false);
        assertEquals(3, PokerLastCards.viewerChair(board, view(board, 6)));
        assertEquals(-1, PokerLastCards.viewerChair(board, view(board, -1)));
        assertEquals(-1, PokerLastCards.viewerChair(board, view(board(2, "FOLLOW", 1, false), 6)));
        var finish = board(1, "FINISH", 0, false);
        assertEquals(-1, PokerLastCards.viewerChair(board, view(finish, 6)));
        assertEquals(-1, PokerLastCards.viewerChair(finish, view(board, 6)));
    }
}
