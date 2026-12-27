package dev.gameplat.engine.games.colorcards;

import dev.gameplat.engine.games.colorcards.card.CardKind;
import dev.gameplat.engine.games.colorcards.card.StandardDeck;
import dev.gameplat.engine.games.colorcards.event.CardEffect;
import dev.gameplat.engine.games.colorcards.event.LightningEffect;
import dev.gameplat.engine.games.colorcards.event.PublicAction;
import dev.gameplat.engine.games.colorcards.event.PublicAction.Drew;
import dev.gameplat.engine.games.colorcards.event.PublicAction.Recycled;
import dev.gameplat.engine.games.colorcards.rules.TableColors;
import dev.gameplat.engine.games.colorcards.rules.Wheel;
import dev.gameplat.engine.games.colorcards.view.ColorCardsView.Action;
import dev.gameplat.engine.games.colorcards.view.PublicWheel.Stage;
import org.junit.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.OptionalInt;

import static dev.gameplat.engine.games.colorcards.WheelFixture.*;
import static dev.gameplat.engine.games.colorcards.card.CardColor.*;
import static org.junit.Assert.*;

public class WheelTimingTest {
    @Test
    public void eachSectorBrakesBeforeTheDealAndLeavesAFullTurn() throws Exception {
        int[] amounts = {8, 2, 0, 4, 2, 0, 2, 4};
        assertEquals(amounts.length, Wheel.SECTORS);
        for (int sector = 0; sector < amounts.length; sector++) {
            var f = new WheelFixture(sector, 0, false);
            var before = f.game.exportSnapshot();
            var token = f.decision(A).token();
            assertFalse(f.game.play(A, token, List.of(CARD, REVERSE)).accepted());
            assertEquals(before, f.game.exportSnapshot());
            assertEquals(List.of(new PublicAction.Played(2, NONE, CardKind.WHEEL, -1),
                    new CardEffect.WheelStarted(2, 0)), f.play(CARD));
            var spinning = f.game.exportSnapshot();
            assertEquals(sector, spinning.pendingWheel().orElseThrow().sector());
            assertEquals(before.stock(), spinning.stock());
            assertEquals(before.shuffleSeed(), spinning.shuffleSeed());
            assertEquals(before.lightningSeed(), spinning.lightningSeed());
            assertEquals(before.colorChoiceSeed(), spinning.colorChoiceSeed());
            assertNotEquals(before.wheelSeed(), spinning.wheelSeed());
            assertFalse(f.game.play(A, token, List.of(CARD)).accepted());
            assertEquals(5, f.target().size());
            assertFalse(f.game.view(A).personal().orElseThrow().decision().isPresent());
            assertEquals(CardKind.WHEEL, f.game.publicPiles().kind());
            assertEquals(-1, f.game.publicTurn().orElseThrow().wheel().orElseThrow().sector());
            assertTrue(f.step(2000).isEmpty());
            var brake = f.game.publicTurn().orElseThrow().wheel().orElseThrow();
            assertEquals(Stage.BRAKE, brake.stage());
            assertEquals(sector, brake.sector());
            assertEquals(spinning.stock(), f.game.exportSnapshot().stock());
            assertEquals(spinning.wheelSeed(), f.game.exportSnapshot().wheelSeed());
            assertEquals(5, f.target().size());
            var result = f.step(1000);
            int amount = amounts[sector];
            var stop = new CardEffect.WheelStopped(0, sector);
            assertEquals(amount == 0 ? List.of(stop) : List.of(stop, new Drew(0, amount)), result);
            assertEquals(5 + amount, f.target().size());
            var turn = f.game.publicTurn().orElseThrow();
            assertEquals(1500, turn.transitionMillis());
            assertEquals(Stage.DEAL, turn.wheel().orElseThrow().stage());
            assertTrue(f.step(1500).isEmpty());
            var table = f.game.view(B).table().orElseThrow();
            assertEquals(0, table.actingSeat());
            assertEquals(new TableColors(NONE, RED), table.colors());
            assertEquals(30_000L, table.remainingMillis());
            assertEquals(0, table.penalty());
            assertTrue(f.decision(B).playable().contains(f.target().get(0)));
            assertFalse(f.game.exportSnapshot().pendingWheel().isPresent());
        }
        assertThrows(IllegalArgumentException.class, () -> new CardEffect.WheelStopped(0, -1));
        assertThrows(IllegalArgumentException.class, () -> new CardEffect.WheelStopped(0, 8));
    }

    @Test
    public void twoEightsLandSeparatelyWithNoSodaResponse() throws Exception {
        var f = new WheelFixture(0, 8, true);
        f.play(CARD);
        assertEquals(5, f.target().size());
        assertEquals(List.of(new CardEffect.WheelStopped(0, 0), new Drew(0, 8)), f.spinToStop());
        assertEquals(13, f.target().size());
        assertEquals(2, f.game.publicTurn().orElseThrow().seat());
        assertEquals(List.of(new LightningEffect.Passed(2, 0, true, 8)), f.step(1500));
        assertEquals(13, f.target().size());
        assertEquals(3L, f.game.exportSnapshot().lightningSeed());
        assertEquals(List.of(new LightningEffect.Checked(0, RED, RED, 8),
                new LightningEffect.Accepted(0, 8), new Drew(0, 8)), f.step(1000));
        assertEquals(21, f.target().size());
        assertEquals(0, f.game.exportSnapshot().lightningPower());
        assertTrue(f.game.view(B).personal().orElseThrow().decision().isEmpty());
        assertTrue(f.step(1000).isEmpty());
        assertFalse(f.decision(B).actions().contains(Action.ACCEPT_LIGHTNING));
        assertEquals(30_000L, f.game.view(B).table().orElseThrow().remainingMillis());
    }

    @Test
    public void zeroStillPassesSodaAndMissesDoNotDrawOrExceedEight() throws Exception {
        for (int power : List.of(2, 8)) {
            var f = new WheelFixture(2, power, false);
            f.play(CARD);
            assertEquals(List.of(new CardEffect.WheelStopped(0, 2)), f.spinToStop());
            f.step(1500);
            int raised = Math.min(8, power + 1);
            assertEquals(List.of(new LightningEffect.Checked(0, RED, GREEN, raised)), f.step(1000));
            assertTrue(f.step(1000).isEmpty());
            assertEquals(5, f.target().size());
            assertEquals(raised, f.game.exportSnapshot().lightningPower());
            f.decision(B);
        }
        var hit = new WheelFixture(5, 2, true);
        hit.play(CARD);
        hit.spinToStop();
        hit.step(1500);
        assertTrue(hit.step(1000).contains(new Drew(0, 2)));
        assertEquals(7, hit.target().size());
    }

    @Test
    public void eitherBatchMayRecycleAndOnlyAvailableCardsAreDealt() throws Exception {
        for (int stock : List.of(3, 11, 1)) {
            var f = new WheelFixture(0, 8, true, HAND, stock, stock == 1 ? 1 : 15);
            f.play(CARD);
            var first = f.spinToStop();
            f.step(1500);
            var second = f.step(1000);
            f.step(1000);
            if (stock == 1) {
                assertEquals(List.of(new Drew(0, 1), new Recycled(2), new Drew(0, 2)), first.subList(1, first.size()));
                assertEquals(2, second.size());
                assertEquals(8, f.target().size());
            } else {
                var recycled = stock == 3 ? first.subList(1, first.size()) : second.subList(2, second.size());
                assertEquals(List.of(new Drew(0, 3), new Recycled(16), new Drew(0, 5)), recycled);
                assertEquals(21, f.target().size());
            }
            assertFalse(f.target().stream().anyMatch(c -> c.id().equals(SODA) || c.id().equals(CARD)));
            ColorCardsGame.restore(f.game.exportSnapshot());
        }
    }

    @Test
    public void delayedTickNeverCollapsesTheLandingWindow() throws Exception {
        var f = new WheelFixture(0, 0, false);
        f.play(CARD);
        f.now += 9000;
        assertTrue(f.game.tick());
        assertEquals(5, f.target().size());
        assertFalse(f.game.tick());
        f.now += 9000;
        assertTrue(f.game.tick());
        assertEquals(13, f.target().size());
        assertFalse(f.game.tick());
        assertTrue(f.step(1500).isEmpty());
        assertEquals(30_000, f.game.view(B).table().orElseThrow().remainingMillis());
    }

    @Test
    public void reversedThreeSeatTableTargetsThePreviousOccupiedChair() {
        var a = RoundFixture.A;
        var b = RoundFixture.B;
        var c = RoundFixture.C;
        var time = new RoundFixture.Time();
        var round = RoundFixture.timed(StandardDeck.WHEEL, time, List.of(c, a, b),
                List.of(REVERSE, "red/1/1", CARD), "red/9/1", List.of());
        RoundFixture.play(round, a, REVERSE);
        assertFalse(round.clockwise());
        assertEquals(c.seatId(), round.turn().seat());
        var events = new ArrayList<PublicAction.Event>();
        round.collect(events, () -> RoundFixture.play(round, c, CARD));
        assertTrue(events.contains(new CardEffect.WheelStarted(c.seatId(), b.seatId())));
        time.finish(round);
        assertEquals(b.seatId(), round.turn().seat());
        assertEquals(30_000, round.remainingMillis());
    }

    @Test
    public void reversalBonusCanSpinOnceAndDoesNotGrantAnotherTurn() throws Exception {
        var f = new WheelFixture(0, 0, true);
        f.play(REVERSE);
        assertTrue(f.decision(A).actions().contains(Action.PASS_BONUS));
        f.play(CARD);
        f.load(f.game.exportSnapshot());
        f.spinToStop();
        f.step(1500);
        assertFalse(f.game.exportSnapshot().clockwise());
        assertFalse(f.game.exportSnapshot().bonus());
        assertFalse(f.decision(B).actions().contains(Action.PASS_BONUS));
    }

    @Test
    public void lastCardFinishesWithoutRandomnessPenaltyOrSecondSettlement() throws Exception {
        var f = new WheelFixture(0, 8, true, List.of(CARD), 0, 0);
        var before = f.game.exportSnapshot();
        assertEquals(List.of(new PublicAction.Played(2, NONE, CardKind.WHEEL, -1),
                new PublicAction.RoundEnded(OptionalInt.of(2))), f.play(CARD));
        var ended = f.game.exportSnapshot();
        assertEquals(before.wheelSeed(), ended.wheelSeed());
        assertEquals(before.lightningSeed(), ended.lightningSeed());
        assertEquals(before.stock(), ended.stock());
        assertEquals(TARGET, ended.seats().get(1).hand());
        assertTrue(ended.openDecision().isEmpty());
        assertTrue(ended.pendingWheel().isEmpty());
        var restored = ColorCardsGame.restore(ended);
        assertTrue(restored.tickWithEvents().action().events().isEmpty());
        assertEquals(ended, restored.exportSnapshot());
    }
}
