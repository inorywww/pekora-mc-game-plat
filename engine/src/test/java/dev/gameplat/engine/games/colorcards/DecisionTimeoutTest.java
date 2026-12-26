package dev.gameplat.engine.games.colorcards;

import dev.gameplat.engine.games.colorcards.card.Card;
import dev.gameplat.engine.games.colorcards.card.CardColor;
import dev.gameplat.engine.games.colorcards.card.StandardDeck;
import org.junit.Test;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static dev.gameplat.engine.games.colorcards.ColorCardsRound.Result.*;
import static dev.gameplat.engine.games.colorcards.RoundFixture.*;
import static dev.gameplat.engine.games.colorcards.card.CardColor.*;
import static org.junit.Assert.*;

public class DecisionTimeoutTest {
    private static final String TOP = "red/9/1";
    private static final String TWO = "red/draw_two/1";
    private static final String BOLT = "none/lightning/1";
    private static final String SHIELD = "none/shield/1";
    private long now = 12345;

    @Test
    public void deadlineRejectsLatePlayBeforeTickAndDrawsOnlyOnce() {
        var round = timed(() -> now, List.of(A, B), List.of("red/1/1"), TOP, List.of(), "red/2/1");
        var window = round.current().orElseThrow();
        now += 29999;
        assertFalse(round.tick());
        assertEquals(1, round.remainingMillis());
        now++;
        assertEquals(REJECTED, play(round, A, "red/1/1"));
        assertEquals(REJECTED, round.draw(A.playerId(), window));
        assertEquals(7, round.hand(A.seatId()).size());
        now += 60000;
        assertTrue(round.tick());
        assertFalse(round.tick());
        assertEquals("red/2/1", round.hand(A.seatId()).get(7).id());
        assertFalse(round.transitioning());
        assertEquals(B.seatId(), round.current().orElseThrow().seat());
        assertEquals(30000, round.remainingMillis());
        assertEquals(REJECTED, round.draw(A.playerId(), window));
    }

    @Test
    public void lastMillisecondDrawStartsNextNormalTimer() {
        var round = timed(() -> now, List.of(A, B), List.of(), TOP, List.of(), "red/2/1");
        now += 29999;
        assertEquals(KEPT, round.draw(A.playerId(), round.current().orElseThrow()));
        assertEquals(30000, round.remainingMillis());
        assertEquals(8, round.hand(A.seatId()).size());
        assertEquals(TOP, round.top().id());
        assertEquals(B.seatId(), round.current().orElseThrow().seat());
    }

    @Test
    public void bonusTimeoutPassesWithoutDrawing() {
        var round = timed(() -> now, List.of(A, B), List.of("red/reverse/1"), TOP, List.of());
        play(round, A, "red/reverse/1");
        expire(round, 10000);
        assertFalse(round.bonusAvailable());
        assertEquals(6, round.hand(A.seatId()).size());
        assertEquals(B.seatId(), round.turn().seat());
    }

    @Test
    public void openingAttackUsesFifteenSecondsAndDoesNotSpendShield() {
        var round = timed(() -> now, List.of(A, B), List.of(SHIELD), TWO, List.of());
        expire(round, 15000);
        assertEquals(SHIELD, round.hand(A.seatId()).get(0).id());
        assertEquals(9, round.hand(A.seatId()).size());
        assertEquals(0, round.penaltyAmount());
        expire(round, 2000);
        assertEquals(B.seatId(), round.turn().seat());
    }

    @Test
    public void lightningWithShieldTimesOutToDrawAndNormalPlay() {
        var round = timed(() -> now, List.of(A, B), List.of(BOLT, SHIELD), TOP, List.of(RED));
        play(round, A, BOLT);
        expire(round, 2000);
        expire(round, 10000);
        assertEquals(SHIELD, round.hand(B.seatId()).get(0).id());
        assertEquals(9, round.hand(B.seatId()).size());
        expire(round, 2000);
        assertEquals(B.seatId(), round.turn().seat());
        assertEquals(30000, round.remainingMillis());
    }

    @Test
    public void onlyNewlyDrawnDefenseOpensTheOrdinaryTimer() {
        for (boolean newDefense : List.of(false, true)) {
            var round = timed(() -> now, List.of(A, B, C), List.of(BOLT, TWO, "green/0/1"),
                    TOP, List.of(BLUE, RED), newDefense ? SHIELD : "blue/5/1", "green/5/1", "yellow/5/1");
            play(round, A, BOLT);
            expire(round, 2000);
            play(round, B, TWO);
            expire(round, 2000);
            expire(round, 3000);
            expire(round, 2000);
            assertFalse(round.awaitingLightning());
            assertEquals(0, round.lightningPower());
            if (newDefense) {
                assertEquals(PenaltyResponse.ORDINARY, round.response());
                assertEquals(10, round.hand(C.seatId()).size());
                expire(round, 15000);
            } else {
                assertEquals(PenaltyResponse.ORDINARY, round.response());
                expire(round, 3000);
            }
            assertEquals(12, round.hand(C.seatId()).size());
            expire(round, 2000);
            assertEquals(A.seatId(), round.turn().seat());
            round.verifyOwnership();
        }
    }

    @Test
    public void wildTimeoutCountsColoredActionsAndContinuesDrawFourAttack() {
        var round = timed(() -> now, List.of(A, B), List.of(
                "none/wild_draw_four/1", SHIELD, "blue/skip/1", "green/1/1",
                "blue/reverse/1", "green/2/1", "blue/1/1", "green/3/1",
                "red/1/1", "green/4/1", "red/2/1", "green/5/1", "none/wild/1"), TOP, List.of());
        play(round, A, "none/wild_draw_four/1");
        var choice = round.current().orElseThrow();
        now += 10000;
        assertEquals(REJECTED, round.chooseColor(A.playerId(), choice, RED));
        assertTrue(round.tick());
        assertEquals(BLUE, round.colors().current());
        assertEquals(BLUE, round.colors().lightning());
        assertEquals(4, round.penaltyAmount());
        expire(round, 15000);
        assertEquals(11, round.hand(B.seatId()).size());
    }

    @Test
    public void ordinaryWildTimeoutChoosesMajorityAndStartsNextTurn() {
        var round = timed(() -> now, List.of(A, B), List.of(
                "none/wild/1", "red/0/1", "yellow/0/1", "red/1/1", "yellow/1/1", "red/2/1",
                "yellow/2/1", "red/3/1", "yellow/3/1"), TOP, List.of());
        play(round, A, "none/wild/1");
        expire(round, 10000);
        assertEquals(YELLOW, round.colors().current());
        assertEquals(7, round.handSize(B.seatId()));
        expire(round, 3000);
        assertEquals(8, round.handSize(B.seatId()));
        assertEquals(A.seatId(), round.turn().seat());
        assertEquals(30000, round.remainingMillis());
        assertFalse(round.awaitingColor());
    }

    @Test
    public void terminalRoundHasNoTimerOrFurtherTimeout() {
        var round = timed(() -> now, List.of(A, B), List.of(
                "red/clear_color/1", "blue/0/1", "red/0/1", "blue/1/1", "red/1/1", "blue/2/1",
                "red/2/1", "blue/3/1", "red/3/1", "blue/4/1", "red/4/1", "blue/5/1", "red/5/1"),
                TOP, List.of());
        assertEquals(WON, play(round, A, "red/clear_color/1"));
        assertEquals(0, round.remainingMillis());
        now += 60000;
        assertFalse(round.tick());
        assertEquals(A.seatId(), round.winner().orElseThrow());
        round.verifyOwnership();
    }

    @Test
    public void seededTiesUseOnlyLeadersOrAllFourAndDoNotAffectOtherRandomStreams() {
        var deck = StandardDeck.cards();
        var tied = deck.stream().filter(c -> c.color() == GREEN || c.color() == BLUE).toList();
        var colorless = deck.stream().filter(c -> c.color() == NONE).toList();
        assertChoices(tied, Set.of(GREEN, BLUE));
        assertChoices(colorless, Set.of(RED, YELLOW, BLUE, GREEN));
    }

    private void assertChoices(List<Card> hand, Set<CardColor> expected) {
        var random = RoundRandom.seeded(42, List.of(0, 1));
        var replay = RoundRandom.seeded(42, List.of(0, 1));
        var control = RoundRandom.seeded(42, List.of(0, 1));
        Set<CardColor> seen = new HashSet<>();
        for (int i = 0; i < 64; i++) {
            CardColor chosen = random.timeoutColor(hand);
            assertEquals(replay.timeoutColor(hand), chosen);
            seen.add(chosen);
        }
        assertEquals(expected, seen);
        assertEquals(control.reshuffle(hand), random.reshuffle(hand));
        assertEquals(control.nextLightningColor(), random.nextLightningColor());
    }

    private void expire(ColorCardsRound round, long millis) {
        assertEquals(millis, round.remainingMillis());
        now += millis - 1;
        assertFalse(round.tick());
        now++;
        assertTrue(round.tick());
        assertFalse(round.tick());
    }
}
