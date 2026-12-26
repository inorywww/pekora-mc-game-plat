package dev.gameplat.engine.games.doudizhu.round;

import org.junit.Test;

import static dev.gameplat.engine.games.doudizhu.round.Action.*;
import static dev.gameplat.engine.games.doudizhu.round.PlayFlowTest.*;
import static org.junit.Assert.*;

public class RoundTimerTest {
    @Test
    public void biddingAndRevealKeepExistingTimeWithoutExtendingOldSaves() {
        var round = dealt("3", "4", "5");
        checkTimer(round, Phase.DEAL, 1_500, 2_000);
        round.advance(2_000);
        checkTimer(round, Phase.CALL, 10_000, 18_000);
        assertTrue(round.act(0, round.window(), CALL));
        checkTimer(round, Phase.SHOW_BID, 800, 1_000);
        round.advance(1_000);
        checkTimer(round, Phase.ROB, 8_000, 16_000);
        assertTrue(round.act(1, round.window(), DECLINE_ROB));
        checkTimer(round, Phase.SHOW_BID, 600, 1_000);
        round.advance(1_000);
        assertTrue(round.act(2, round.window(), DECLINE_ROB));
        round.advance(1_000 + 1_000);
        checkTimer(round, Phase.REVEAL, 2_000, 3_000);
        round.advance(3_000);
        assertTrue(round.act(0, round.window(), DOUBLE));
        checkTimer(round, Phase.DOUBLE, 8_000, 16_000);
        round.advance(16_000);
        checkTimer(round, Phase.SHOW_DOUBLES, 1_500, 2_000);
    }

    @Test
    public void openingAndLaterLeadsAndEachKindOfPauseUseTheirOwnLimits() {
        // 两家都可跟牌，手动过牌直接交给下一席。随后两次炸弹和王炸也不触发自动过牌。
        var round = fixed("36666", "47777", "5小大");
        checkTimer(round, Phase.LEAD, 45_000, 60_000);
        play(round, 0, "3");
        checkTimer(round, Phase.PLAY_PAUSE, 600, 1_000);
        round.advance(1_000);
        checkTimer(round, Phase.FOLLOW, 25_000, 40_000);
        assertTrue(round.act(1, round.window(), PASS));
        checkTimer(round, Phase.FOLLOW, 25_000, 40_000);
        assertTrue(round.act(2, round.window(), PASS));
        checkTimer(round, Phase.LEAD, 30_000, 45_000);
        play(round, 0, "6666");
        checkTimer(round, Phase.PLAY_PAUSE, 1_500, 2_000);
        round.advance(2_000);
        play(round, 1, "7777");
        round.advance(2_000);
        play(round, 2, "小大");
        checkTimer(round, Phase.PLAY_PAUSE, 2_500, 2_000);
        var legacy = DoudizhuRound.restore(SEATS, withClock(round.snapshot(), Phase.PLAY_PAUSE, 2_500));
        legacy.advance(2_499);
        assertEquals(Phase.PLAY_PAUSE, legacy.phase());
        legacy.advance(1);
        assertEquals(Phase.LEAD, legacy.phase());
        assertEquals(45_000, legacy.remainingMillis());
        assertTrue(legacy.actions(2).contains(PLAY));
    }

    @Test
    public void oldManualPassDisplayFinishesWithoutPassingTwice() {
        var round = fixed("3", "4", "5");
        play(round, 0, "3");
        round.advance(1_000);
        assertTrue(round.act(1, round.window(), PASS));
        var saved = withClock(round.snapshot(), Phase.PLAY_PAUSE, 800);
        var old = DoudizhuRound.restore(SEATS, saved);
        old.advance(799);
        assertEquals(1, old.remainingMillis());
        assertTrue(old.actions(2).isEmpty());
        old.advance(1);
        assertEquals(round.snapshot(), old.snapshot());
    }

    @Test
    public void oldFirstAndSecondAutomaticPassesResumeWithoutReplayingThePreviousMove() {
        var round = fixed("大", "", "");
        play(round, 0, "大");
        // 旧局直接把出牌展示并入第一席 2 秒过牌，连续第二席只另等 1 秒。
        var first = DoudizhuRound.restore(SEATS, withClock(round.snapshot(), Phase.AUTO_PASS, 2_000));
        first.advance(1_999);
        assertEquals(0, first.lastMove().orElseThrow().seat());
        first.advance(1);
        assertEquals(1, first.lastMove().orElseThrow().seat());
        assertEquals(Phase.AUTO_PASS, first.phase());
        // 新开的下一席用新时限，若旧档已经在第二席等待则只走完已存时长。
        assertEquals(3_000, first.remainingMillis());
        var second = DoudizhuRound.restore(SEATS, withClock(first.snapshot(), Phase.AUTO_PASS, 1_000));
        second.advance(999);
        assertEquals(1, second.lastMove().orElseThrow().seat());
        second.advance(1);
        assertEquals(Phase.LEAD, second.phase());
        assertEquals(2, second.lastMove().orElseThrow().seat());
        assertEquals(45_000, second.remainingMillis());
        assertEquals(round.played(), second.played());
    }

    @Test
    public void fourSecondAutoPassSavesAreValidatedBeforeCappingOnlyTheExcess() {
        var round = fixed("大", "", "");
        play(round, 0, "大");
        round.advance(1_000);
        var saved = round.snapshot();
        for (long millis : new long[]{1, 2_500, 3_000, 3_001, 4_000}) {
            var old = DoudizhuRound.restore(SEATS, withClock(saved, Phase.AUTO_PASS, millis));
            long expected = Math.min(3_000, millis);
            assertEquals(expected, old.remainingMillis());
            assertEquals(37_000 + expected, old.publicRemainingMillis());
            assertEquals(withClock(saved, Phase.AUTO_PASS, expected), old.snapshot());
            old.advance(expected - 1);
            assertTrue(old.actions(1).contains(PASS));
            assertFalse(old.act(1, old.window() - 1, PASS));
            old.advance(1);
            assertEquals(1, old.lastMove().orElseThrow().seat());
            assertTrue(old.actions(2).contains(PASS));
            assertEquals(3_000, old.remainingMillis());
        }
        for (long millis : new long[]{0, 4_001}) {
            assertThrows(IllegalArgumentException.class, () ->
                    DoudizhuRound.restore(SEATS, withClock(saved, Phase.AUTO_PASS, millis)));
        }
    }

    private static void checkTimer(DoudizhuRound round, Phase phase, long oldLimit, long limit) {
        assertEquals(phase, round.phase());
        assertEquals(limit, round.remainingMillis());
        var saved = round.snapshot();
        for (long millis : new long[]{1, oldLimit, limit}) {
            var timed = withClock(saved, phase, millis);
            var restored = DoudizhuRound.restore(SEATS, timed);
            restored.renewWindow();
            assertEquals(timed, restored.snapshot());
            restored.advance(millis - 1);
            assertEquals(phase, restored.phase());
            assertEquals(1, restored.remainingMillis());
        }
        for (long millis : new long[]{0, Math.max(limit, oldLimit) + 1}) {
            assertThrows(IllegalArgumentException.class,
                    () -> DoudizhuRound.restore(SEATS, withClock(saved, phase, millis)));
        }
    }

    private static RoundSnapshot withClock(RoundSnapshot s, Phase phase, long millis) {
        return new RoundSnapshot(s.openingSeat(), s.redealSeed(), s.forcedSeat(), s.dealNumber(), phase,
                millis, s.bids(), s.choices(), s.hands(), s.bottom(), s.played(), s.turn());
    }
}
