package dev.gameplat.common.client.colorcards.ring;

import dev.gameplat.common.client.ClientColorCards;
import dev.gameplat.common.client.colorcards.DecisionSamples;
import dev.gameplat.common.game.colorcards.network.update.ColorCardsUpdate.Panel;
import dev.gameplat.common.game.colorcards.view.ColorCardsSnapshot;
import dev.gameplat.engine.games.colorcards.PublicTimer;
import dev.gameplat.engine.games.colorcards.card.Card;
import dev.gameplat.engine.games.colorcards.card.CardKind;
import dev.gameplat.engine.games.colorcards.rules.TableColors;
import dev.gameplat.engine.games.colorcards.view.ColorCardsView.Action;
import dev.gameplat.engine.games.colorcards.view.ColorCardsView.Personal;
import dev.gameplat.engine.games.colorcards.view.ColorCardsView.Table;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import org.junit.After;
import org.junit.Test;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static dev.gameplat.engine.games.colorcards.card.CardColor.RED;
import static org.junit.Assert.*;

public class TurnProgressTest {
    private static final UUID PLAYER = new UUID(544, 1);

    private void receive(PublicTimer timer, long remaining, boolean paused, Panel panel, long now) {
        var table = new Table(new Card(RED, CardKind.NUMBER, 1, 1), new TableColors(RED, RED),
                80, 8, true, 0, 0, false, remaining, paused, timer);
        var view = new ColorCardsSnapshot(ResourceLocation.tryParse("minecraft:overworld"), BlockPos.ZERO,
                new UUID(544, 2), new UUID(544, 3), List.of(new ColorCardsSnapshot.SeatEntry(8, PLAYER, "A", 5)),
                Optional.of(table), Optional.of(new Personal(8, List.of(), Optional.empty())),
                Optional.empty(), 0, Optional.empty());
        ClientColorCards.replace(Optional.of(view), panel, now);
    }

    private void check(long now, long millis, float fraction) {
        var progress = ClientColorCards.progress(now).orElseThrow();
        assertEquals(8, progress.seat());
        assertEquals(millis, progress.remainingMillis());
        assertEquals(fraction, progress.fraction(), .0001f);
    }

    @After
    public void clear() {
        ClientColorCards.disconnect();
    }

    @Test
    public void highlightSurvivesTransitionWithoutStartingTheNextClock() {
        receive(PublicTimer.PREPARING, 2000, false, Panel.OPEN, 0);
        assertFalse(TurnProgress.highlight(ClientColorCards.current().orElseThrow().table().orElseThrow()));
        receive(PublicTimer.NONE, 0, false, Panel.KEEP, 2000);
        assertTrue(TurnProgress.highlight(ClientColorCards.current().orElseThrow().table().orElseThrow()));
        assertTrue(ClientColorCards.progress(3599).isEmpty());
        receive(new PublicTimer(2, 30000), 30000, false, Panel.KEEP, 3600);
        check(3600, 30000, 1f);
    }

    @Test
    public void privateThreeSecondBarUsesTheElapsedPartOfThePublicTimer() {
        var hand = List.of(DecisionSamples.card("blue/1/1"));
        for (var action : List.of(Action.DRAW, Action.PASS_EMPTY, Action.PASS_BONUS,
                Action.ACCEPT_PENALTY, Action.ACCEPT_LIGHTNING)) {
            var me = DecisionSamples.view(action, 0, 0, true, 1, hand, List.of());
            var otherSeat = new ColorCardsSnapshot(me.dimension(), me.center(), me.tableId(), me.roundId(),
                    me.seats(), me.table(), Optional.of(new Personal(8, hand, Optional.empty())),
                    Optional.empty(), 0, Optional.empty());
            var table = me.table().orElseThrow();
            var publicProgress = TurnProgress.sample(table, 700, 2200).orElseThrow();
            assertSame(publicProgress, publicProgress.forViewer(otherSeat));
            assertTrue(publicProgress.personalBar(otherSeat).isEmpty());
            var bar = publicProgress.personalBar(me).orElseThrow();
            assertTrue(bar.automatic());
            assertEquals(1500, bar.remainingMillis());
            assertEquals(.5f, bar.fraction(), 0);
            assertEquals(table.timer().durationMillis() - 1500, publicProgress.remainingMillis());
            assertEquals(1500, publicProgress.forViewer(me).remainingMillis());
            assertEquals(.5f, publicProgress.forViewer(me).fraction(), .0001f);
            assertEquals(1, TurnProgress.sample(table, 700, 3699).orElseThrow().forViewer(me).remainingMillis());
            assertEquals(0, TurnProgress.sample(table, 700, 3700).orElseThrow().forViewer(me).remainingMillis());
        }
    }

    @Test
    public void skipConfirmationSharesThePublicTwoSecondsAndNeverShowsAThird() {
        var me = DecisionSamples.view(Action.CONFIRM_SKIP, 0, 0, true, 4,
                List.of(DecisionSamples.card("red/1/1")), List.of());
        var table = me.table().orElseThrow();
        var halfway = TurnProgress.sample(table, 240, 1240).orElseThrow().personalBar(me).orElseThrow();
        assertTrue(halfway.automatic());
        assertEquals(1000, halfway.remainingMillis());
        assertEquals(.5f, halfway.fraction(), 0);
        assertEquals(0, TurnProgress.sample(table, 240, 2240).orElseThrow().forViewer(me).remainingMillis());
    }

    @Test
    public void expiredPrivateDecisionStaysAtZeroUntilTheServerAdvances() {
        var mine = waitingForTick(3, false);
        var progress = TurnProgress.sample(mine.table().orElseThrow(), 3000, 3000).orElseThrow();
        assertEquals(27_000, progress.remainingMillis());
        assertEquals(0, progress.forViewer(mine).remainingMillis());
        assertEquals(0f, progress.forViewer(mine).fraction(), 0f);
        assertSame(progress, progress.forViewer(waitingForTick(8, false)));
        assertSame(progress, progress.forViewer(waitingForTick(0, false)));

        var paused = waitingForTick(3, true);
        var frozen = TurnProgress.sample(paused.table().orElseThrow(), 3000, 9000).orElseThrow();
        assertSame(frozen, frozen.forViewer(paused));
        assertTrue(frozen.personalBar(paused).isEmpty());
        assertTrue(progress.personalBar(mine).isEmpty());
    }

    @Test
    public void lastThreeSecondsDoNotMoveManualChoicesToTheAutomaticBar() {
        var hand = List.of(DecisionSamples.card("red/1/1"));
        for (var action : List.of(Action.CHOOSE_COLOR, Action.DRAW, Action.PASS_BONUS,
                Action.ACCEPT_PENALTY, Action.ACCEPT_LIGHTNING)) {
            var mine = DecisionSamples.view(action, 0, 0, true, 1, hand,
                    action == Action.CHOOSE_COLOR ? List.of() : hand);
            var table = mine.table().orElseThrow();
            var bar = TurnProgress.sample(table, 0, table.remainingMillis() - 1999)
                    .orElseThrow().personalBar(mine).orElseThrow();
            assertFalse(bar.automatic());
            assertEquals(1999L, bar.remainingMillis());
            assertEquals(234, bar.top(240, 130));
        }
    }

    private static ColorCardsSnapshot waitingForTick(int viewerSeat, boolean paused) {
        var hand = List.of(DecisionSamples.card("blue/1/1"));
        var base = DecisionSamples.view(Action.DRAW, 0, 0, true, 1, hand, List.of());
        var t = base.table().orElseThrow();
        var table = new Table(t.top(), t.colors(), t.stockSize(), t.actingSeat(), t.clockwise(),
                t.penalty(), t.lightningPower(), t.lightningHit(), 27_000, paused, t.timer());
        return new ColorCardsSnapshot(base.dimension(), base.center(), base.tableId(), base.roundId(),
                base.seats(), Optional.of(table), viewerSeat == 0 ? Optional.empty()
                        : Optional.of(new Personal(viewerSeat, hand, Optional.empty())),
                Optional.empty(), 0, Optional.empty());
    }

    @Test
    public void interpolateEveryDurationWithoutActiveDecision() {
        for (long duration : List.of(30000L, 15000L, 10000L)) {
            receive(new PublicTimer(1, duration), duration, false, Panel.OPEN, 100);
            check(90, duration, 1f);
            check(100 + duration / 2, duration / 2, .5f);
            check(100 + duration * 2, 0, 0f);
            assertEquals(duration, ClientColorCards.current().orElseThrow().table().orElseThrow().remainingMillis());
        }
    }

    @Test
    public void serverCloseAndReopenUseFreshServerTimeEvenOnSameSeat() {
        var timer = new PublicTimer(1, 10000);
        receive(timer, 10000, false, Panel.OPEN, 0);
        receive(timer, 10000, false, Panel.CLOSE, 0);
        check(500, 9500, .95f);
        receive(timer, 8800, false, Panel.KEEP, 1000);
        assertTrue(ClientColorCards.expanded());
        check(1100, 8700, .87f);
        receive(timer, 8000, false, Panel.OPEN, 2000);
        assertTrue(ClientColorCards.expanded());
        check(2200, 7800, .78f);
        receive(new PublicTimer(2, 10000), 10000, false, Panel.KEEP, 2250);
        check(2300, 9950, .995f);
    }

    @Test
    public void graceShortensTheNumeratorAndPauseFreezesIt() {
        var timer = new PublicTimer(5, 30000);
        receive(timer, 5000, false, Panel.OPEN, 0);
        check(500, 4500, .15f);
        receive(timer, 4500, true, Panel.KEEP, 500);
        check(60500, 4500, .15f);
        receive(timer, 29500, false, Panel.KEEP, 60500);
        check(61000, 29000, 29f / 30);
    }

    @Test
    public void preparationClosedWindowAndDisconnectClearProgress() {
        receive(PublicTimer.PREPARING, 1500, false, Panel.OPEN, 0);
        assertTrue(ClientColorCards.progress(50).isEmpty());
        receive(PublicTimer.NONE, 0, true, Panel.KEEP, 500);
        assertTrue(ClientColorCards.progress(700).isEmpty());
        receive(new PublicTimer(1, 10000), 10000, false, Panel.OPEN, 1000);
        ClientColorCards.disconnect();
        assertTrue(ClientColorCards.progress(1100).isEmpty());
    }
}
