package dev.gameplat.common.client.doudizhu.audio;

import dev.gameplat.common.client.animation.DealEvents;
import dev.gameplat.common.client.doudizhu.PokerMotion;
import dev.gameplat.common.client.doudizhu.PokerTabletop;
import dev.gameplat.common.client.doudizhu.animation.TableAnimation;
import dev.gameplat.common.game.doudizhu.network.DoudizhuView;
import dev.gameplat.engine.games.doudizhu.round.Settlement.Spring;
import dev.gameplat.engine.games.doudizhu.rules.PlayRules;

import javax.annotation.Nullable;
import java.util.ArrayDeque;
import java.util.Optional;

import static dev.gameplat.common.client.doudizhu.audio.PokerCue.*;

/** 时间以毫秒计。只保留公开动效的起点和声音，不延存牌面或个人视图。 */
final class PokerSounds {
    private record Beat(int offset, PokerCue sound) {}

    private final DealEvents deal = new DealEvents();
    private boolean ended;
    private final ArrayDeque<Beat> beats = new ArrayDeque<>();
    private final PokerMotion.Kind kind;
    private final int seat;
    private final long started;
    private final int duration;

    PokerSounds(PokerMotion motion) {
        kind = motion.kind();
        seat = motion.seat();
        started = motion.started();
        duration = motion.duration();
        switch (kind) {
            case PLAY -> PlayRules.classify(motion.cards()).ifPresent(pattern -> {
                Beat play = switch (pattern.kind()) {
                    case AIRPLANE, AIRPLANE_SINGLES, AIRPLANE_PAIRS -> new Beat(duration * 21 / 100, AIRPLANE);
                    case BOMB -> new Beat(duration * 42 / 100, BOMB);
                    case ROCKET -> new Beat(duration * 45 / 100, ROCKET);
                    // 纸声约 94 ms 后触桌，对齐普通牌的 200 ms 落点。
                    default -> new Beat(106, PLACE);
                };
                beats.add(play);
                if (motion.spring() != Spring.NONE) {
                    Beat spring = new Beat(duration / 4, SPRING);
                    if (spring.offset() < play.offset()) beats.addFirst(spring);
                    else beats.addLast(spring);
                }
            });
            default -> { }
        }
    }

    /** 已发声的尾音可以自然结束，但切段后不再消费旧动画的拍点。 */
    boolean continueWith(@Nullable PokerMotion motion) {
        if (motion == null) {
            ended = true;
            return true;
        }
        return !ended && started == motion.started() && kind == motion.kind() && seat == motion.seat();
    }

    /** 跳帧丢弃过时的拍点。静音或资源缺失时也消费掉，不在下一刻补播。 */
    Optional<PokerCue> poll(long now) {
        if (ended) return Optional.empty();
        long elapsed = now - started;
        if (kind == PokerMotion.Kind.DEAL) {
            return deal.poll(TableAnimation.DEAL, elapsed, 180) && elapsed < duration
                    ? Optional.of(DRAW) : Optional.empty();
        }
        while (!beats.isEmpty() && beats.peek().offset() <= elapsed) {
            var beat = beats.remove();
            if (elapsed < duration && elapsed - beat.offset() <= 180) return Optional.of(beat.sound());
        }
        return Optional.empty();
    }

    static boolean continuing(@Nullable DoudizhuView before, @Nullable DoudizhuView next) {
        return before != null && next != null && next.self() >= 0 && before.self() == next.self()
                && PokerTabletop.sameRound(before.board(), next.board())
                && !before.board().paused() && !next.board().paused();
    }

    static Optional<PokerCue> personal(@Nullable DoudizhuView before, @Nullable DoudizhuView next) {
        if (!continuing(before, next) || before.result().isPresent()) return Optional.empty();
        if (next.result().isPresent()) {
            return Optional.ofNullable(next.points().get(next.self())).map(points -> points > 0 ? WIN : END);
        }
        var old = before.board();
        var board = next.board();
        if (!next.actions().isEmpty() && board.seconds() > 0) {
            // 他人离席也会刷新窗口令牌。只在本人获得操作权或切换决策时提示。
            if (before.actions().isEmpty() || !old.phase().equals(board.phase())) return Optional.of(TURN);
            if (old.seconds() > 5 && board.seconds() <= 5) return Optional.of(WARNING);
        }
        for (var seat : board.seats()) {
            if (seat.count() == 1 && old.seats().stream().anyMatch(s -> s.id() == seat.id() && s.count() > 1)) {
                return Optional.of(ANNOUNCE);
            }
        }
        return Optional.empty();
    }
}
