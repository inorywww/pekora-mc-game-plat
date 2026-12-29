package dev.gameplat.common.client.texasholdem;

import dev.gameplat.common.game.texasholdem.network.HoldemState;

import java.util.HashSet;
import java.util.Set;

/** 声音按画面采样，不靠网络包数量计次。掉帧时合并同一时刻的声音，跳过已过期的动作。 */
final class HoldemSounds {
    private final Set<Long> played = new HashSet<>();
    private long last = Long.MIN_VALUE;
    private long decision = -1;
    private int board;
    private int rank;
    private boolean warned;
    private boolean result;
    private boolean joined;
    private String pending;

    private void cue(long key, long age, String sound) {
        if (age >= 0 && played.add(key) && age < 240) pending = sound;
    }

    String table(HoldemFrame frame, long now) {
        var motion = frame.motion();
        long age = frame.elapsed();
        if (motion.dealing()) {
            cue(-1, age - 140, "dealer");
            for (int i = 0; i < motion.seats() * 2; i++) {
                long start = motion.dealStart() + i * motion.dealDuration() / (2 * motion.seats() + 4);
                cue(-2 - i, age - start, "deal");
            }
        }
        for (var action : motion.actions()) {
            String sound = switch (action.kind()) {
                case SMALL_BLIND, BIG_BLIND, CALL -> "call";
                case RAISE -> "raise";
                case BET -> "bet";
                case ALL_IN, ALL_IN_CALL -> "allin";
                case CHECK -> "check";
                case FOLD -> "fold";
                case REFUND -> "refund";
                default -> null;
            };
            if (sound != null) cue(action.id(), age - action.at() - action.duration()
                    * (action.paid() > 0 ? 2 : 0) / 5, sound);
        }
        if (frame.swept()) cue(-20 - motion.fromBoard(), age - frame.sweepStart() - 80, "collect");
        for (int i = motion.fromBoard(); i < frame.boardSize(); i++) {
            cue(-30 - i, age - motion.flipStart(i) - 100, "flip");
        }
        return consume(now);
    }

    String personal(HoldemState s, HoldemFrame frame, long now) {
        if (s.motion().dealing()) {
            for (int pass = 0; pass < 2; pass++) {
                cue(-40 - pass, frame.elapsed() - HoldemFrame.holeFlipStart(s, pass) - 90, "flip");
            }
        }
        int visible = frame.visibleCards();
        if (visible >= 3 && visible != board) {
            var best = HoldemGuide.evaluate(s.view().ownCards(), s.view().board(), visible);
            if (best != null) {
                int next = best.category().ordinal();
                if (joined && next > rank && s.view().seats().stream()
                        .noneMatch(seat -> seat.seatId() == s.self() && seat.folded())) pending = "upgrade";
                rank = next;
            }
            board = visible;
        }
        if (s.decision().isPresent()) {
            var id = s.decision().get().id();
            if (decision != id) {
                decision = id;
                warned = false;
                if (joined || frame.remainingMillis() > 44000) pending = "turn";
            }
            if (!warned && frame.remainingMillis() <= 5000) {
                warned = true;
                if (frame.remainingMillis() > 0) pending = "warning";
            }
        }
        if (s.view().result().isPresent() && frame.panelProgress(s) == 0 && !s.paused()) {
            showdown(s, frame);
        }
        if (!result && frame.panelProgress(s) > 0) {
            result = true;
            var change = s.view().result().orElseThrow().changes().get(s.self());
            if (joined && change != null) pending = change.net() > 0 ? "win" : "end";
        }
        joined = true;
        return consume(now);
    }

    private void showdown(HoldemState state, HoldemFrame frame) {
        var result = state.view().result().orElseThrow();
        int pool = frame.activePool(state);
        if (pool < 0 || state.self() < 0) return;
        int key = -100 - 16 * pool;
        var time = result.timing(pool);
        int shown = frame.timeline(state).afterBet();
        if (time.compareStart() > time.pickStart()) {
            var plan = HoldemClient.settlement(state).comparisons.get(pool);
            cue(key, shown - time.pickStart(), "deal");
            int compare = shown - time.compareStart();
            for (int i = 0; i < plan.first(); i++) cue(key - 1 - i, compare - plan.scan(i), "click");
            cue(key - 6, compare - plan.decision(), "flip");
            if (time.payoutStart() > time.splitStart()) cue(key - 7, shown - time.splitStart() - 1500, "call");
        }
        cue(key - 8, shown - time.payoutStart() - 80, "collect");
        cue(key - 9, shown - time.payoutEnd() + 280, "bet");
    }

    private String consume(long now) {
        var sound = pending;
        pending = null;
        if (sound == null || last != Long.MIN_VALUE && now - last < 85) return null;
        last = now;
        return sound;
    }
}
