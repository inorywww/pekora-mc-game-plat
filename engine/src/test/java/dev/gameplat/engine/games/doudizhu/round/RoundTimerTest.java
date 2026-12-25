package dev.gameplat.engine.games.doudizhu.round;

import org.junit.Test;

import static dev.gameplat.engine.games.doudizhu.round.Action.*;
import static dev.gameplat.engine.games.doudizhu.round.PlayFlowTest.*;
import static org.junit.Assert.*;

public class RoundTimerTest {
    @Test
    public void biddingAndRevealKeepExistingTimeWithoutExtendingOldSaves() {
        var round = dealt("3", "4", "5");
        round.advance(1_500);
        checkTimer(round, Phase.CALL, 10_000, 18_000);
        assertTrue(round.act(0, round.window(), CALL));
        round.advance(800);
        checkTimer(round, Phase.ROB, 8_000, 16_000);
        assertTrue(round.act(1, round.window(), DECLINE_ROB));
        round.advance(600);
        assertTrue(round.act(2, round.window(), DECLINE_ROB));
        round.advance(600 + 1_000);
        checkTimer(round, Phase.REVEAL, 2_000, 3_000);
        round.advance(3_000);
        assertTrue(round.act(0, round.window(), DOUBLE));
        checkTimer(round, Phase.DOUBLE, 8_000, 16_000);
    }

    @Test
    public void openingAndLaterLeadsAndEachKindOfPauseUseTheirOwnLimits() {
        // 两家都可跟牌，保留手动过牌展示。随后两次炸弹和王炸也不触发自动过牌。
        var round = fixed("36666", "47777", "5小大");
        checkTimer(round, Phase.LEAD, 45_000, 60_000);
        play(round, 0, "3");
        checkTimer(round, Phase.PLAY_PAUSE, 600, 1_000);
        round.advance(1_000);
        checkTimer(round, Phase.FOLLOW, 25_000, 40_000);
        assertTrue(round.act(1, round.window(), PASS));
        checkTimer(round, Phase.PLAY_PAUSE, 800, 1_000);
        round.advance(1_000);
        assertTrue(round.act(2, round.window(), PASS));
        round.advance(1_000);
        checkTimer(round, Phase.LEAD, 30_000, 45_000);
        play(round, 0, "6666");
        checkTimer(round, Phase.PLAY_PAUSE, 1_500, 2_000);
        round.advance(2_000);
        play(round, 1, "7777");
        round.advance(2_000);
        play(round, 2, "小大");
        checkTimer(round, Phase.PLAY_PAUSE, 2_500, 2_500);
    }

    private static void checkTimer(DoudizhuRound round, Phase phase, long oldLimit, long limit) {
        assertEquals(phase, round.phase());
        assertEquals(limit, round.remainingMillis());
        var saved = round.snapshot();
        for (long millis : new long[]{1, oldLimit, limit}) {
            var timed = withTime(saved, millis);
            var restored = DoudizhuRound.restore(SEATS, timed);
            restored.renewWindow();
            assertEquals(timed, restored.snapshot());
            restored.advance(millis - 1);
            assertEquals(phase, restored.phase());
            assertEquals(1, restored.remainingMillis());
        }
        for (long millis : new long[]{0, limit + 1}) {
            assertThrows(IllegalArgumentException.class, () -> DoudizhuRound.restore(SEATS, withTime(saved, millis)));
        }
    }

    private static RoundSnapshot withTime(RoundSnapshot s, long millis) {
        return new RoundSnapshot(s.openingSeat(), s.redealSeed(), s.forcedSeat(), s.dealNumber(), s.phase(),
                millis, s.bids(), s.choices(), s.hands(), s.bottom(), s.played(), s.turn());
    }
}
