package dev.gameplat.engine.games.colorcards;

import dev.gameplat.engine.Presence;
import dev.gameplat.engine.games.colorcards.save.ColorCardsSave;
import dev.gameplat.engine.SnapshotException;
import dev.gameplat.engine.games.colorcards.view.ColorCardsView.Action;
import org.junit.Test;

import java.util.List;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.UUID;

import static dev.gameplat.engine.games.colorcards.WheelFixture.*;
import static org.junit.Assert.*;

public class WheelRecoveryTest {
    @Test
    public void pausesInAllFiveWindowsKeepTheSameCardsRandomStreamsAndEvents() throws Exception {
        for (boolean hit : List.of(true, false)) {
            var control = new WheelFixture(0, 8, hit, HAND, 11, 15);
            var interrupted = new WheelFixture(0, 8, hit, HAND, 11, 15);
            assertEquals(control.play(CARD), interrupted.play(CARD));
            for (int duration : List.of(2000, 1000, 1500, 1000, 1000)) {
                int elapsed = duration - 313;
                interrupted.now += elapsed;
                var game = interrupted.game;
                assertTrue(game.updatePresence(B, Presence.OFFLINE));
                assertFalse(game.paused());
                assertTrue(game.updatePresence(A, Presence.AWAY));
                assertTrue(game.paused());
                var frozen = game.exportSnapshot();
                assertEquals(elapsed, frozen.openDecision().orElseThrow().elapsedMillis());
                interrupted.now += 50_000;
                assertFalse(game.tick());
                assertEquals(frozen, game.exportSnapshot());
                interrupted.load(frozen);
                assertEquals(control.step(duration), interrupted.step(duration - elapsed));
                sameDeal(control.game.exportSnapshot(), interrupted.game.exportSnapshot());
            }
            assertEquals(30_000L, interrupted.game.view(B).table().orElseThrow().remainingMillis());
        }
    }

    @Test
    public void oneSecondDealSaveKeepsOnlyTheOriginalRemainderAndNeverRedraws() throws Exception {
        var f = new WheelFixture(0, 8, true);
        f.play(CARD);
        f.spinToStop();
        var dealt = f.game.exportSnapshot();
        var old = withClock(dealt, 700, 1000, 1000);
        var restored = ColorCardsGame.restore(old, () -> f.now);
        var migrated = restored.exportSnapshot();
        assertEquals(1500, migrated.openDecision().orElseThrow().durationMillis());
        assertEquals(1200, restored.publicTurn().orElseThrow().wheel().orElseThrow().elapsedMillis());
        assertEquals(dealt.seats(), migrated.seats());
        assertEquals(dealt.stock(), migrated.stock());
        assertEquals(dealt.wheelSeed(), migrated.wheelSeed());
        f.load(migrated);
        f.step(300);
        assertEquals(13, f.target().size());
        f.step(1000);
        assertEquals(21, f.target().size());
        f.step(1000);
        assertEquals(30_000L, f.game.view(B).table().orElseThrow().remainingMillis());
    }

    @Test
    public void dealMigrationRejectsUnknownDurationsAndInvalidOldClocks() throws Exception {
        var f = new WheelFixture(0, 0, false);
        f.play(CARD);
        f.spinToStop();
        var s = f.game.exportSnapshot();
        for (var bad : List.of(withClock(s, 0, 1250, 1250), withClock(s, 0, 999, 1000),
                withClock(s, -1, 1000, 1000), withClock(s, 1001, 1000, 1000))) {
            assertThrows(SnapshotException.class, () -> ColorCardsGame.restore(bad));
        }
    }

    private static ColorCardsSave withClock(ColorCardsSave s, long elapsed, long limit, long duration) {
        var open = s.openDecision().orElseThrow();
        var clock = new ColorCardsSave.OpenDecision(open.number(), open.seat(), open.timeoutKind(),
                elapsed, limit, duration, open.blocked());
        return new ColorCardsSave(s.formatVersion(), s.roundId(), s.seats(), s.seatHistory(), s.stock(), s.discards(),
                s.topCard(), s.lightningCard(), s.currentColor(), s.lightningColor(), s.turnNumber(), s.actingSeat(),
                s.turnSkipped(), s.clockwise(), s.bonus(), s.penaltyAmount(), s.lightningPower(), s.lightningHit(),
                s.pendingWild(), s.drawnChoice(), s.decisionSequence(), Optional.of(clock), s.shuffleSeed(),
                s.lightningSeed(), s.colorChoiceSeed(), s.stalemate(), s.winner(), s.wheelSeed(), s.pendingWheel());
    }

    // 重新归位要撤销旧令牌，序号可变。牌序、回合、判定与计时均应和未中断的一局相同。
    private static void sameDeal(ColorCardsSave a, ColorCardsSave b) {
        assertEquals(a.seats(), b.seats());
        assertEquals(a.stock(), b.stock());
        assertEquals(a.discards(), b.discards());
        assertEquals(a.topCard(), b.topCard());
        assertEquals(a.shuffleSeed(), b.shuffleSeed());
        assertEquals(a.lightningSeed(), b.lightningSeed());
        assertEquals(a.wheelSeed(), b.wheelSeed());
        assertEquals(a.pendingWheel(), b.pendingWheel());
        assertEquals(a.lightningCard(), b.lightningCard());
        assertEquals(a.lightningPower(), b.lightningPower());
        assertEquals(a.actingSeat(), b.actingSeat());
        assertEquals(a.turnNumber(), b.turnNumber());
        var expected = a.openDecision().orElseThrow();
        var actual = b.openDecision().orElseThrow();
        assertEquals(expected.timeoutKind(), actual.timeoutKind());
        assertEquals(expected.durationMillis(), actual.durationMillis());
        assertEquals(expected.elapsedMillis(), actual.elapsedMillis());
        assertEquals(expected.limitMillis(), actual.limitMillis());
    }

    @Test
    public void offlineTargetCanBeReplacedBetweenDrawsWithoutChangingTheLandingTime() throws Exception {
        var f = new WheelFixture(0, 8, true);
        f.play(CARD);
        assertTrue(f.game.updatePresence(B, Presence.OFFLINE));
        assertFalse(f.game.paused());
        f.spinToStop();
        assertTrue(f.game.view(B).personal().isEmpty());
        assertEquals(13, f.game.exportSnapshot().seats().get(1).hand().size());
        f.step(1500);
        f.now += 614;
        UUID replacement = new UUID(7, 99);
        assertFalse(f.game.takeOverSeat(0, replacement, false));
        assertTrue(f.game.takeOverSeat(0, replacement, true));
        var personal = f.game.view(replacement).personal().orElseThrow();
        assertEquals(13, personal.hand().size());
        assertTrue(personal.decision().isEmpty());
        f.step(386);
        f.step(1000);
        assertTrue(f.game.view(B).personal().isEmpty());
        assertEquals(21, f.game.view(replacement).personal().orElseThrow().hand().size());
        var token = f.decision(replacement).token();
        assertFalse(f.game.act(B, token, Action.DRAW).accepted());
        assertTrue(f.game.act(replacement, token, Action.DRAW).accepted());
    }

    @Test
    public void aDirectSodaHitRestoresDuringTheEffectAfterAnEmptyPass() throws Exception {
        var f = new WheelFixture(0, 5, true, HAND, 0, 0);
        var s = f.game.exportSnapshot();
        // B 只有绿牌，红九盖顶，牌堆和弃牌都空。B 空过后汽水命中 A，瓶子成为唯一可摸的牌。
        f.load(new ColorCardsSave(3, s.roundId(), s.seats(), s.seatHistory(), s.stock(), s.discards(),
                s.topCard(), s.lightningCard(), s.currentColor(), s.lightningColor(), 19, 0,
                false, true, false, 0, 5, false, Optional.empty(), Optional.empty(), 26,
                Optional.of(new ColorCardsSave.OpenDecision(26, 0, "auto_normal", 0, 30_000, 30_000)),
                s.shuffleSeed(), s.lightningSeed(), s.colorChoiceSeed(), false, OptionalInt.empty(),
                s.wheelSeed(), Optional.empty()));
        assertTrue(f.game.act(B, f.decision(B).token(), Action.PASS_EMPTY).accepted());
        var afterHit = f.game.exportSnapshot();
        assertEquals(List.of(SODA), afterHit.discards());
        f.load(afterHit);
        assertEquals(0, afterHit.openDecision().orElseThrow().blocked());
        f.step(2000);
        assertTrue(f.game.act(A, f.decision(A).token(), Action.DRAW).accepted());
        assertTrue(f.game.exportSnapshot().seats().get(0).hand().contains(SODA));
    }

    @Test
    public void saveAtDeadlineAppliesOnlyThePendingBatchOnce() throws Exception {
        var f = new WheelFixture(0, 8, true);
        f.play(CARD);
        for (int duration : List.of(2000, 1000, 1500, 1000, 1000)) {
            f.now += duration;
            f.load(f.game.exportSnapshot());
            assertTrue(f.game.tick());
            assertFalse(f.game.tick());
        }
        assertEquals(21, f.target().size());
        assertEquals(30_000, f.game.view(B).table().orElseThrow().remainingMillis());
    }
}
