package dev.gameplat.common.client.texasholdem;

import dev.gameplat.common.game.texasholdem.network.HoldemAction;
import dev.gameplat.common.game.texasholdem.network.HoldemAction.Kind;
import dev.gameplat.common.game.texasholdem.network.HoldemState;
import net.minecraft.network.chat.Component;

import java.util.List;

import static dev.gameplat.common.client.texasholdem.HoldemHud.text;

/** 只读公开快照。切换操作人、重开界面或悬停时，不另起一套通知计时。 */
record HoldemFeed(List<HoldemAction> rows, long elapsed) {
    static final int HISTORY_ROWS = 4;

    static HoldemFeed at(HoldemFrame frame) {
        var rows = frame.motion().actions();
        int end = rows.size();
        // 开手盲注与桌面推出同步；三张翻牌由服务端一次写入。
        while (end > 0 && rows.get(end - 1).at() > frame.elapsed()) end--;
        return new HoldemFeed(rows.subList(Math.max(0, end - HISTORY_ROWS), end), frame.elapsed());
    }

    /** 先截取最近两个可通知的动作，再判断寿命。后来的短通知结束时不能复活被替掉的梭哈。 */
    HoldemAction notice(int offset) {
        for (int i = rows.size() - 1; i >= 0; i--) {
            var e = rows.get(i);
            if (e.seat() >= 0 && e.kind() != Kind.REFUND && offset-- == 0) return e;
        }
        return null;
    }

    float opacity(HoldemAction e) {
        long age = elapsed - e.at();
        int life = e.allIn() ? 3000 : 2500;
        return Math.max(0, Math.min(1, Math.min(age / 200f, (life - age) / 300f)));
    }

    float rise(HoldemAction latest) {
        float t = Math.max(0, Math.min(1, (elapsed - latest.at()) / 200f));
        return t * t * (3 - 2 * t);
    }

    static int debit(HoldemFrame frame, int seat) {
        var rows = frame.motion().actions();
        for (int i = rows.size() - 1; i >= 0; i--) {
            var e = rows.get(i);
            if (seat != e.seat() || e.at() > frame.elapsed()) continue;
            return frame.elapsed() - e.at() < 1540 ? e.paid() : 0;
        }
        return 0;
    }

    static Component who(HoldemState s, int seat) {
        if (seat < 0) return text("feed.system");
        return s.self() == seat ? text("feed.you") : Component.literal(HoldemRing.scoreName(s, seat));
    }

    static Component action(HoldemAction e) {
        return switch (e.kind()) {
            case SMALL_BLIND -> text("feed.small", e.paid());
            case BIG_BLIND -> text("feed.big", e.paid());
            case BET -> text("feed.bet", e.amount());
            case RAISE -> text("feed.raise", e.amount());
            case CALL -> text("call", e.paid());
            case ALL_IN -> text("all_in", e.amount());
            case ALL_IN_CALL -> text("all_in_call", e.paid());
            case FOLD, CHECK -> {
                String prefix = switch (e.source()) {
                    case TIMEOUT -> "feed.timeout_";
                    case MANAGED -> "feed.managed_";
                    default -> "";
                };
                yield text(prefix + (e.kind() == Kind.FOLD ? "fold" : "check"));
            }
            case REFUND -> text("feed.refund", e.amount());
            case FLOP -> text("feed.flop");
            case TURN -> text("feed.turn");
            case RIVER -> text("feed.river");
        };
    }

    static Component next(int cards) {
        return text(switch (cards) {
            case 3 -> "feed.next_flop";
            case 4 -> "feed.next_turn";
            default -> "feed.next_river";
        });
    }

    static Component stage(HoldemFrame f) {
        var motion = f.motion();
        if (motion.dealing()) {
            long age = f.elapsed() - motion.dealStart();
            if (age < 0) return text("feed.opening");
            if (age < motion.dealDuration() / 2) return text("feed.first");
            return text(age < motion.dealDuration() ? "feed.second" : "feed.inspect");
        }
        if (motion.fromBoard() < f.boardSize()) {
            if (f.visibleCards() == f.boardSize()) return actionForBoard(f.boardSize());
            if (f.elapsed() >= motion.flipStart(motion.fromBoard())) return next(f.boardSize());
            return text(f.swept() ? "feed.collect" : "feed.checks", next(f.boardSize()));
        }
        return null;
    }

    static Component ending(HoldemState s, HoldemFrame f) {
        if (s.paused() || f.motion().foldRefund()) return null;
        if (f.refundAmount() > 0 && f.elapsed() < f.motion().refundEnd() + 1200L) {
            return text(f.refundLanding() < 1 ? "feed.returning" : "feed.returned",
                    who(s, f.refundSeat()), f.refundAmount());
        }
        if (s.view().result().isPresent()) {
            return !f.motion().runout() && !s.view().showdown().isEmpty() && f.elapsed() < 1800
                    ? text("feed.compare") : null;
        }
        if (f.motion().fromBoard() == f.boardSize()) return text("feed.reveal");
        if (f.visibleCards() < f.boardSize()) return next(f.boardSize());
        return f.boardSize() == 5 ? text("feed.watch") : actionForBoard(f.boardSize());
    }

    private static Component actionForBoard(int count) {
        return text(count == 3 ? "feed.flop" : count == 4 ? "feed.turn" : "feed.river");
    }
}
