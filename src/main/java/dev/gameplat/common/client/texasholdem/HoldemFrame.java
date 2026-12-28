package dev.gameplat.common.client.texasholdem;

import dev.gameplat.common.client.effect.EffectFrame;
import dev.gameplat.common.client.texasholdem.showdown.ShowdownMotion;
import dev.gameplat.common.game.texasholdem.network.HoldemMotion;
import dev.gameplat.common.game.texasholdem.network.HoldemState;
import dev.gameplat.common.game.texasholdem.network.HoldemTime;
import net.minecraft.Util;

import java.util.Map;

import static dev.gameplat.engine.games.texasholdem.HandResult.PAYOUT_MILLIS;
import static dev.gameplat.engine.games.texasholdem.HandResult.PANEL_MILLIS;

/** 每次按最近一次服务端采样定位，不累加帧差，也不排队重播落后的阶段。 */
record HoldemFrame(HoldemMotion motion, int boardSize, long elapsed, long remainingMillis,
                   int pool, float payout) {
    record Sample(HoldemTime time, long received) {
        HoldemFrame at(HoldemState state, long now) {
            long delta = state.paused() ? 0 : Math.max(0, now - received);
            long remaining = Math.max(0, time.remaining() - delta);
            var result = state.view().result().orElse(null);
            long shown = result == null ? 0 : result.displayMillis() - remaining;
            // 用服务端剩余时间定位当前池，晚到的包和暂停恢复不从第一池重播。
            int size = state.view().board().size();
            boolean pending = time.elapsed() + delta < state.motion().displayMillis(size)
                    && (state.motion().fromBoard() < size || state.motion().sweepEnd() > 0);
            int index = -1;
            float payout = 0;
            if (result != null && !pending) {
                while (index + 1 < result.pools().size() && shown >= result.payoutStartMillis(index + 1)) index++;
                if (index >= 0) payout = progress(shown - result.payoutStartMillis(index), PAYOUT_MILLIS);
            }
            return new HoldemFrame(state.motion(), size, time.elapsed() + delta, remaining, index, payout);
        }
    }

    static HoldemFrame of(HoldemState state) {
        return HoldemClient.sample(state).at(state, EffectFrame.time(Util.getMillis()));
    }

    private static float progress(long elapsed, int duration) {
        return Math.max(0f, Math.min(1f, (float) elapsed / duration));
    }

    ShowdownMotion timeline(HoldemState state) {
        var result = state.view().result().orElseThrow();
        int shown = (int) (result.displayMillis() - remainingMillis);
        // 末把到账后停在亮牌框，等服务端发出正式成绩；已结束的暂停存档直接显示。
        int open = state.view().score().isPresent()
                ? state.paused() ? PANEL_MILLIS : (int) Math.min(PANEL_MILLIS, elapsed)
                : result.readingMillis() == 0 ? (int) Math.min(-1, -remainingMillis)
                : (int) (result.readingMillis() + PANEL_MILLIS - remainingMillis);
        return new ShowdownMotion.At(shown, open, state.view().showdown().isEmpty());
    }

    float panelProgress(HoldemState state) {
        return state.view().result().isEmpty() ? 0 : progress(timeline(state).opening(), PANEL_MILLIS);
    }

    float showdownFlip(HoldemState state, int seatId, int pass) {
        if (!state.view().showdown().containsKey(seatId)) return 0;
        // 全下补牌前已摊开，河牌派发及成绩包均不得重翻。
        if (state.view().score().isPresent()) return 1;
        if (state.view().result().isEmpty() || motion.fromBoard() < boardSize) {
            if (!swept()) return 1;
            return ShowdownMotion.ease((int) Math.min(1000, elapsed) - 370 - pass * 45
                    - (seatId == state.self() ? 0 : 65), 360);
        }
        return timeline(state).turn(seatId == state.self(), pass);
    }

    float separation(HoldemState state, int poolIndex) {
        var result = state.view().result().orElseThrow();
        return ShowdownMotion.ease(timeline(state).afterBet() - result.payoutStartMillis(poolIndex) + 640, 640);
    }

    float dealt() { return motion.dealing() ? progress(elapsed, 800) : 1; }
    int pusher() { return motion.pusher(); }
    int added() { return motion.added(); }
    float pushed() { return added() == 0 ? 1 : progress(elapsed, motion.pushEnd()); }
    int refundSeat() { return motion.refundSeat(); }
    int refundAmount() { return motion.refundAmount(); }
    float refunded() { return refundAmount() == 0 ? 1 : progress(elapsed - motion.pushEnd(), 260); }
    Map<Integer, Integer> collecting() { return motion.collecting(); }
    boolean swept() { return !collecting().isEmpty(); }
    float collected() { return swept() ? progress(elapsed - motion.refundEnd(), 330) : 1; }

    float flip(int index) {
        if (index >= boardSize) return -1;
        if (index < motion.fromBoard()) return 1;
        long offset = elapsed - motion.flipStart(index);
        return offset < 0 ? -1 : progress(offset, 300);
    }

    // 翻牌以三张为一组。转牌、河牌翻入时，整排平移半个牌距，连发也不预占后续牌位。
    double boardX(int index) {
        double count = Math.max(motion.fromBoard(), Math.min(3, boardSize));
        for (int i = (int) count; i < boardSize; i++) {
            float t = Math.max(0, flip(i));
            count += t * t * (3 - 2 * t);
        }
        return (index - (count - 1) * .5) * .32;
    }

    int visibleCards() {
        int count = motion.fromBoard();
        while (count < boardSize && flip(count) >= .5f) count++;
        return count;
    }
}
