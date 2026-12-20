package dev.gameplat.engine.games.colorcards;

import dev.gameplat.engine.games.colorcards.card.Card;
import dev.gameplat.engine.games.colorcards.event.PublicAction;
import dev.gameplat.engine.games.colorcards.rules.TableColors;
import org.junit.Test;

import java.util.ArrayList;
import java.util.List;

import static dev.gameplat.engine.games.colorcards.ColorCardsRound.Result.*;
import static dev.gameplat.engine.games.colorcards.RoundFixture.*;
import static dev.gameplat.engine.games.colorcards.card.CardColor.*;
import static org.junit.Assert.*;

public class SpecialPlayTest {
    private static final String WILD = "none/wild/1";
    private static final String FOUR = "none/wild_draw_four/1";
    private static final String SHIELD = "none/shield/1";
    private static final String CLEAR = "red/clear_color/1";

    @Test
    public void wildAllowsEveryColorIncludingOriginalAndOnlyOwnerMayChoose() {
        for (var color : List.of(RED, BLUE, GREEN, YELLOW)) {
            var round = start(List.of(A, B), List.of(WILD, "blue/1/1", "red/0/1", "none/shield/1"));
            var old = round.current().orElseThrow();
            assertEquals(REJECTED, round.chooseColor(A.playerId(), old, color));
            assertEquals(EFFECT_PENDING, play(round, A, WILD));
            var choice = round.current().orElseThrow();
            assertTrue(round.awaitingColor());
            assertEquals(REJECTED, round.chooseColor(A.playerId(), old, color));
            assertEquals(REJECTED, round.chooseColor(B.playerId(), choice, color));
            assertEquals(REJECTED, round.chooseColor(A.playerId(), choice, NONE));
            assertEquals(REJECTED, round.draw(A.playerId(), choice));
            assertEquals(REJECTED, play(round, A, "red/0/1"));
            assertEquals(choice, round.current().orElseThrow());
            assertEquals(PLAYED, round.chooseColor(A.playerId(), choice, color));
            assertEquals(REJECTED, round.chooseColor(A.playerId(), choice, RED));
            assertEquals(new TableColors(color, color), round.colors());
            assertEquals(B.seatId(), round.current().orElseThrow().seat());
            assertTrue(round.pendingEffect().isEmpty());
            assertEquals(WILD, round.top().id());
            assertEquals(color == BLUE ? PLAYED : REJECTED, play(round, B, "blue/1/1"));
            round.verifyOwnership();
        }
    }

    @Test
    public void drawFourKeepsAttackPendingAfterColorChoice() {
        var round = start(List.of(A, B), List.of(FOUR, "none/shield/1"));
        assertEquals(EFFECT_PENDING, play(round, A, FOUR));
        var choice = round.current().orElseThrow();
        assertEquals(EFFECT_PENDING, round.chooseColor(A.playerId(), choice, GREEN));
        assertEquals(new TableColors(GREEN, GREEN), round.colors());
        assertFalse(round.awaitingColor());
        assertEquals(4, round.penaltyAmount());
        assertEquals(B.seatId(), round.current().orElseThrow().seat());
        assertEquals(REJECTED, round.chooseColor(A.playerId(), choice, RED));
    }

    @Test
    public void bonusWildCannotBePassedAfterItIsPlayed() {
        var round = start(List.of(A, B), List.of("red/reverse/1", "blue/1/1", WILD));
        assertEquals(PLAYED, play(round, A, "red/reverse/1"));
        assertEquals(EFFECT_PENDING, play(round, A, WILD));
        var choice = round.current().orElseThrow();
        assertFalse(round.bonusAvailable());
        assertEquals(REJECTED, round.passBonus(A.playerId(), choice));
        assertEquals(PLAYED, round.chooseColor(A.playerId(), choice, BLUE));
        assertEquals(B.seatId(), round.current().orElseThrow().seat());
        assertEquals(2, round.turn().number());
    }

    @Test
    public void shieldAfterWildPreservesChosenLightningColorAndAllowsAnyNextColor() {
        var round = start(List.of(A, B), List.of(WILD, SHIELD, "green/3/1"));
        play(round, A, WILD);
        round.chooseColor(A.playerId(), round.current().orElseThrow(), BLUE);
        assertEquals(PLAYED, play(round, B, SHIELD));
        assertEquals(new TableColors(NONE, BLUE), round.colors());
        assertEquals(SHIELD, round.top().id());
        assertEquals(PLAYED, play(round, A, "green/3/1"));
        assertEquals(new TableColors(GREEN, GREEN), round.colors());
    }

    @Test
    public void clearKeepsOtherColorsAndActionsAndOnlyClearCardStaysOnTop() {
        var round = start(List.of(A, B), List.of(CLEAR, "blue/0/1", "red/skip/1", "blue/1/1",
                "green/5/1", "blue/2/1", SHIELD, "blue/3/1", "red/5/1", "blue/4/1",
                "red/5/2", "blue/5/1", "red/0/1"));
        assertEquals(PLAYED, play(round, A, CLEAR));
        assertEquals(List.of("red/skip/1", "green/5/1", SHIELD),
                round.hand(A.seatId()).stream().map(Card::id).toList());
        assertEquals(CLEAR, round.top().id());
        assertEquals(new TableColors(RED, RED), round.colors());
        assertEquals(B.seatId(), round.current().orElseThrow().seat());
        round.verifyOwnership();
    }

    @Test
    public void clearAnnouncesOnceThenFinalSpecialWinsWithoutChoosing() {
        for (String last : List.of(WILD, FOUR, "none/lightning/1")) {
            var round = start(List.of(A, B), clearHand(last));
            var events = new ArrayList<PublicAction.Event>();
            assertEquals(ANNOUNCE_ONE, round.collect(events, () -> play(round, A, CLEAR)));
            assertEquals(List.of(PublicAction.Played.fromRevealed(A.seatId(), round.top()),
                    new PublicAction.Cleared(A.seatId(), 6), new PublicAction.AnnouncedOne(A.seatId())), events);
            assertEquals(1, round.hand(A.seatId()).size());
            assertEquals(PLAYED, play(round, B, "red/8/1"));
            events.clear();
            assertEquals(WON, round.collect(events, () -> play(round, A, last)));
            assertEquals(List.of(PublicAction.Played.fromRevealed(A.seatId(), round.top()),
                    new PublicAction.RoundEnded(round.winner())), events);
            assertFalse(round.awaitingColor());
            assertTrue(round.current().isEmpty());
            var piles = RoundViews.piles(round);
            assertEquals(round.top().kind(), piles.kind());
            assertFalse(piles.awaitingColor());
            assertEquals(NONE, piles.faceColor());
            round.verifyOwnership();
        }
    }

    @Test
    public void clearCanWinImmediatelyWithoutIntermediateAnnouncement() {
        var round = start(List.of(A, B), clearHand("red/6/1"));
        assertEquals(WON, play(round, A, CLEAR));
        assertEquals(CLEAR, round.top().id());
        assertTrue(round.hand(A.seatId()).isEmpty());
        assertEquals(A.seatId(), round.winner().orElseThrow());
        assertTrue(round.current().isEmpty());
        round.verifyOwnership();
    }

    private static List<String> clearHand(String last) {
        return List.of(CLEAR, "red/8/1", "red/0/1", "blue/1/1", "red/1/1", "blue/2/1",
                "red/2/1", "blue/3/1", "red/3/1", "blue/4/1", "red/4/1", "blue/5/1", last);
    }
}
