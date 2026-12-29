package dev.gameplat.common.client.texasholdem;

import dev.gameplat.common.client.effect.EffectFrame;
import dev.gameplat.common.client.texasholdem.showdown.ShowdownMotion;
import dev.gameplat.common.game.texasholdem.network.HoldemAction;
import dev.gameplat.common.game.texasholdem.network.HoldemMotion;
import dev.gameplat.common.game.texasholdem.network.HoldemState;
import dev.gameplat.common.game.texasholdem.network.HoldemTime;
import dev.gameplat.engine.games.texasholdem.HandResult;
import net.minecraft.Util;

import java.util.Map;

import static dev.gameplat.engine.games.texasholdem.HandResult.PAYOUT_MILLIS;
import static dev.gameplat.engine.games.texasholdem.HandResult.PANEL_MILLIS;

/** 每次按最近一次服务端采样定位，不累加帧差，也不排队重播落后的阶段。 */
record HoldemFrame(HoldemMotion motion, int boardSize, long elapsed, long remainingMillis,
                   int pool, float payout, int sweepStart) {
    HoldemFrame(HoldemMotion motion, int boardSize, long elapsed, long remainingMillis,
                int pool, float payout) {
        this(motion, boardSize, elapsed, remainingMillis, pool, payout, motion.sweepStart());
    }

    record Sample(HoldemTime time, long received) {
        HoldemFrame at(HoldemState state, long now) {
            long delta = state.paused() ? 0 : Math.max(0, now - received);
            long remaining = Math.max(0, time.remaining() - delta);
            var result = state.view().result().orElse(null);
            long shown = result == null ? 0 : result.displayMillis() - remaining;
            // 用服务端剩余时间定位当前池，晚到的包和暂停恢复不从第一池重播。
            int size = state.view().board().size();
            var motion = state.motion();
            int sweepStart = motion.sweepStart();
            if (motion.sweepEnd() > 0 && motion.refundAmount() == 0 && !motion.runout() && state.view().seats().stream()
                    .filter(seat -> !seat.folded()).limit(2).count() == 1) {
                // 有人刚梭哈就收池时，先让出在途筹码的时间，不能挤掉第一个奖池的分配。
                sweepStart = Math.min(sweepStart, Math.max(0, HandResult.FOLD_PAYOUT_MILLIS
                        - (motion.sweepEnd() - motion.sweepStart())));
            }
            boolean pending = motion.fromBoard() < size && time.elapsed() + delta < motion.displayMillis(size);
            int index = -1;
            float payout = 0;
            if (result != null && !pending) {
                while (index + 1 < result.pools().size() && shown >= result.payoutStartMillis(index + 1)) index++;
                if (index >= 0) payout = progress(shown - result.payoutStartMillis(index), PAYOUT_MILLIS);
            }
            return new HoldemFrame(motion, size, time.elapsed() + delta, remaining, index, payout, sweepStart);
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

    int activePool(HoldemState state) {
        var result = state.view().result().orElse(null);
        return result == null ? -1 : result.poolAt(result.displayMillis() - remainingMillis);
    }

    float panelProgress(HoldemState state) {
        return state.view().result().isEmpty() ? 0 : progress(timeline(state).opening(), PANEL_MILLIS);
    }

    float showdownFlip(HoldemState state, int seatId, int pass) {
        if (!state.view().showdown().containsKey(seatId)) return 0;
        // 全下补牌前已摊开，河牌派发及成绩包均不得重翻。
        if (state.view().score().isPresent()) return 1;
        if (motion.runout() || state.view().result().isEmpty() || motion.fromBoard() < boardSize) {
            // 补牌包不重建亮牌动画。锁定的首包既可能无人再跟，也可能是盲注即全下。
            if (!swept() || motion.fromBoard() < boardSize || state.view().result().isPresent()) return 1;
            long age = elapsed - motion.revealStart();
            return ShowdownMotion.ease((int) Math.min(700, age), 640);
        }
        var result = state.view().result().orElseThrow();
        if (result.revealed()) return 1;
        return new ShowdownMotion.At(timeline(state).afterBet() - result.refundMillis(), -1, false)
                .turn(seatId == state.self(), pass);
    }

    float separation(HoldemState state, int poolIndex) {
        var result = state.view().result().orElseThrow();
        return ShowdownMotion.ease(timeline(state).afterBet() - result.payoutStartMillis(poolIndex) + 640, 640);
    }

    float dealt() {
        return motion.dealing() ? progress(elapsed - motion.dealStart(), motion.dealDuration()) : 1;
    }

    // 单挑时两张到手仅隔 375 ms，第一张须在第二张到达前落定。
    static final int HOLE_FLIP_MILLIS = 360;

    /** 庄家左侧第一张编号为零。本人底牌到达座位才翻，顺序与世界发牌相同。 */
    static int holeFlipStart(HoldemState state, int pass) {
        var view = state.view();
        int order = HoldemFelt.order(view, state.self(), pass);
        return state.motion().dealStart() + (int) Math.ceil(
                (order + 5.) * state.motion().dealDuration() / (2 * view.seats().size() + 4));
    }

    float holeFlip(HoldemState state, int pass) {
        if (!motion.dealing()) return 1;
        long age = elapsed - holeFlipStart(state, pass);
        return age < 0 ? -1 : ShowdownMotion.ease((int) Math.min(HOLE_FLIP_MILLIS, age), HOLE_FLIP_MILLIS);
    }

    float dealerTravel() {
        return motion.dealing() ? progress(elapsed, 480) : 1;
    }

    float fold(int seat) {
        for (var action : motion.actions()) {
            if (action.seat() == seat && action.kind() == HoldemAction.Kind.FOLD) {
                return progress(elapsed - action.at(), action.duration());
            }
        }
        return 1;
    }

    int pusher() { return motion.pusher(); }
    int added() { return motion.added(); }
    float pushed() { return added() == 0 ? 1 : progress(elapsed, motion.pushEnd()); }
    float pushed(HoldemAction action) {
        int duration = action.duration();
        if (swept()) duration = Math.min(duration, sweepStart - action.at());
        // 未跟到的部分必须先到座前，再沿原路退还。
        if (action.seat() == refundSeat() && refundAmount() > 0) {
            duration = Math.min(duration, motion.refundStart() - action.at());
        }
        return duration <= 0 ? 1 : progress(elapsed - action.at(), duration);
    }

    int refundSeat() { return motion.refundSeat(); }
    int refundAmount() { return motion.refundAmount(); }

    // 梭哈跟注尚未推完时先保留公共牌，不能让退款页打断一次提前出现的亮牌。
    boolean waitingForRefund() { return refundAmount() > 0 && elapsed < motion.refundStart(); }
    boolean refunding() { return !waitingForRefund() && elapsed < motion.refundEnd(); }

    // 两种退回共用落点。弃牌获胜落稳后直接收池，比牌前保留退款说明。
    private static final int REFUND_HIGHLIGHT = 200;
    private static final int REFUND_LANDING = 200;
    private static final int REFUND_TRAVEL = HandResult.REFUND_ARRIVAL_MILLIS - REFUND_HIGHLIGHT - REFUND_LANDING;

    float refundTravel() {
        return refundAmount() == 0 ? 1
                : progress(elapsed - motion.refundStart() - REFUND_HIGHLIGHT, REFUND_TRAVEL);
    }

    float refundLanding() {
        long age = elapsed - motion.refundStart() - REFUND_HIGHLIGHT - REFUND_TRAVEL;
        return refundAmount() == 0 ? 1 : ShowdownMotion.ease((int) Math.min(age, REFUND_LANDING), REFUND_LANDING);
    }

    Map<Integer, Integer> collecting() { return motion.collecting(); }
    boolean swept() { return !collecting().isEmpty(); }
    float collected() {
        return swept() ? progress(elapsed - sweepStart, motion.sweepEnd() - motion.sweepStart()) : 1;
    }

    float flip(int index) {
        if (index >= boardSize) return -1;
        if (index < motion.fromBoard()) return 1;
        long offset = elapsed - motion.flipStart(index);
        return offset < 0 ? -1 : progress(offset, motion.flipDuration());
    }

    // 翻牌以三张为一组。转牌、河牌翻入时，整排平移半个牌距，连发也不预占后续牌位。
    private double boardMiddle() {
        double count = Math.max(motion.fromBoard(), Math.min(3, boardSize));
        for (int i = (int) count; i < boardSize; i++) {
            float t = Math.max(0, flip(i));
            count += t * t * (3 - 2 * t);
        }
        return (count - 1) * .5;
    }

    double boardX(int index) {
        return (index - boardMiddle()) * .32;
    }

    // 顶部框宽度固定，河牌出现前先平移前四张，给完整牌背留位。桌面仍在翻转时横移。
    double hudBoardMiddle() {
        if (boardSize != 5 || motion.fromBoard() == 5) return boardMiddle();
        int lead = motion.flipDuration() / 2;
        long until = motion.flipStart(4) - elapsed;
        if (until <= 0) return 2;
        double middle = boardMiddle();
        return middle + (2 - middle) * ShowdownMotion.ease(lead - (int) until, lead);
    }

    int visibleCards() {
        int count = motion.fromBoard();
        while (count < boardSize && flip(count) >= .5f) count++;
        return count;
    }
}
