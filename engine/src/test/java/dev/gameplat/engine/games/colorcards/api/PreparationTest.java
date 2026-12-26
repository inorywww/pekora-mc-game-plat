package dev.gameplat.engine.games.colorcards.api;

import dev.gameplat.engine.games.colorcards.ColorCardsGame;
import dev.gameplat.engine.games.colorcards.RoundRandom;
import dev.gameplat.engine.games.colorcards.card.StandardDeck;
import dev.gameplat.engine.games.colorcards.event.CardEffect.PenaltyAccepted;
import dev.gameplat.engine.games.colorcards.event.PublicAction.Drew;
import dev.gameplat.engine.games.colorcards.view.ColorCardsView.Token;
import dev.gameplat.engine.room.GameRoom.Member;
import org.junit.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static dev.gameplat.engine.games.colorcards.view.ColorCardsView.Action.*;
import static org.junit.Assert.*;

public class PreparationTest {
    private static final UUID A = new UUID(0, 1);
    private static final UUID B = new UUID(0, 2);
    private long now;

    private ColorCardsGame start(String first, String top) {
        now = 0;
        var ids = new ArrayList<String>();
        for (int n = 0; n < 7; n++) {
            ids.add(n == 0 ? first : "blue/" + n + "/1");
            ids.add("red/" + n + "/1");
        }
        ids.add(top);
        for (var card : StandardDeck.CURRENT.contents()) if (!ids.contains(card.id())) ids.add(card.id());
        var random = RoundRandom.scripted(42, List.of(8, 3), ids, 8, List.of(), StandardDeck.CURRENT);
        return ColorCardsGame.start(List.of(new Member(A, 0, 8), new Member(B, 2, 3)), random, () -> now);
    }

    @Test
    public void preparationIsNotPlayableEvenWithTheInternalWindowNumber() {
        var game = start("red/7/1", "red/9/1");
        assertTrue(game.preparing());
        var snapshot = game.exportSnapshot();
        var token = new Token(snapshot.roundId(), snapshot.decisionSequence(), 8);
        for (long time : List.of(0L, 1999L, 2000L)) {
            now = time;
            assertTrue(game.view(A).personal().orElseThrow().decision().isEmpty());
            assertTrue(game.view(B).personal().orElseThrow().decision().isEmpty());
            assertFalse(game.play(A, token, List.of("red/7/1")).accepted());
            assertFalse(game.act(A, token, DRAW).accepted());
            if (time < 2000) assertFalse(game.tick());
        }
        assertTrue(game.tick());
        assertFalse(game.preparing());
        assertFalse(game.tick());
        assertEquals(30000, game.view(A).table().orElseThrow().remainingMillis());
        assertFalse(game.act(A, token, DRAW).accepted());
        var real = game.view(A).personal().orElseThrow().decision().orElseThrow().token();
        assertTrue(game.play(A, real, List.of("red/7/1")).accepted());
    }

    @Test
    public void lateTickDoesNotConsumeTheFirstResponseDeadline() {
        for (boolean defended : List.of(true, false)) {
            var game = start(defended ? "none/shield/1" : "blue/0/1", "red/draw_two/1");
            assertEquals(0, game.view(null).table().orElseThrow().penalty());
            now = 60000;
            var events = game.tickWithEvents().action().events();
            assertFalse(game.preparing());
            if (!defended) {
                assertTrue(events.isEmpty());
                assertEquals(15_000L, game.view(B).table().orElseThrow().remainingMillis());
                assertTrue(game.view(A).personal().orElseThrow().decision().orElseThrow().automatic());
                assertEquals(7, game.view(A).personal().orElseThrow().hand().size());
                now += 3000;
                assertEquals(List.of(new PenaltyAccepted(8, 2), new Drew(8, 2)), game.tickWithEvents().action().events());
                assertEquals(9, game.view(A).personal().orElseThrow().hand().size());
                assertTrue(game.view(A).personal().orElseThrow().decision().isEmpty());
                now += 2000;
                assertTrue(game.tick());
                assertEquals(30_000L, game.view(B).table().orElseThrow().remainingMillis());
                assertFalse(game.tick());
                continue;
            }
            assertTrue(events.isEmpty());
            var view = game.view(A);
            var decision = view.personal().orElseThrow().decision().orElseThrow();
            assertTrue(decision.actions().contains(ACCEPT_PENALTY));
            assertEquals(2, view.table().orElseThrow().penalty());
            long duration = 15000;
            assertEquals(duration, view.table().orElseThrow().remainingMillis());
            now += duration - 1;
            assertFalse(game.tick());
            now++;
            assertTrue(game.tick());
            assertEquals(9, game.view(A).personal().orElseThrow().hand().size());
            assertFalse(game.tick());
        }
    }

    @Test
    public void skipAndReverseResolveOnceWithoutBonus() {
        for (boolean skip : List.of(true, false)) {
            var game = start("red/7/1", skip ? "red/skip/1" : "red/reverse/1");
            now = 1999;
            assertFalse(game.tick());
            var initial = game.view(null).table().orElseThrow();
            assertTrue(initial.clockwise());
            assertEquals(8, initial.actingSeat());
            now++;
            assertTrue(game.tick());
            assertFalse(game.tick());
            if (skip) {
                assertEquals(8, game.view(A).table().orElseThrow().actingSeat());
                now += 2250;
                assertTrue(game.tick());
            }
            var view = game.view(skip ? B : A);
            assertEquals(skip, view.table().orElseThrow().clockwise());
            assertEquals(skip ? 3 : 8, view.table().orElseThrow().actingSeat());
            assertFalse(view.personal().orElseThrow().decision().orElseThrow().actions().contains(PASS_BONUS));
        }
    }

    @Test
    public void blockedStarterWaitsFullThreeSecondsAfterPreparation() {
        var game = start("blue/0/1", "red/9/1");
        now = 1999;
        assertFalse(game.tickWithEvents().advanced());
        assertEquals(7, game.view(A).personal().orElseThrow().hand().size());
        now++;
        var result = game.tickWithEvents();
        assertTrue(result.advanced());
        assertTrue(result.action().events().isEmpty());
        assertEquals(7, game.view(A).personal().orElseThrow().hand().size());
        assertTrue(game.view(B).personal().orElseThrow().decision().isEmpty());
        now += 2999;
        assertFalse(game.tick());
        now++;
        assertEquals(List.of(new Drew(8, 1)), game.tickWithEvents().action().events());
        assertEquals(8, game.view(A).personal().orElseThrow().hand().size());
        assertEquals(30000, game.view(B).table().orElseThrow().remainingMillis());
        assertTrue(game.view(B).personal().orElseThrow().decision().isPresent());
        assertFalse(game.tick());
    }
}
