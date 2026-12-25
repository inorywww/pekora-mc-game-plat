package dev.gameplat.common.client.doudizhu;

import dev.gameplat.common.client.doudizhu.PokerTabletop.CenterPlay;
import dev.gameplat.common.game.doudizhu.network.DoudizhuBoard;
import dev.gameplat.engine.games.doudizhu.cards.PokerCard;
import dev.gameplat.engine.games.doudizhu.round.Action;
import dev.gameplat.engine.games.doudizhu.round.RoundTiming;
import dev.gameplat.engine.games.doudizhu.round.Settlement.Spring;
import dev.gameplat.engine.games.doudizhu.rules.PlayRules;

import javax.annotation.Nullable;
import java.util.List;
import java.util.Optional;

/** 根据相邻的公开桌面识别一次性事件。没有上一帧时只接受服务端明确标记的新发牌。 */
public record PokerMotion(Kind kind, int seat, List<PokerCard> cards, Spring spring, long started, int duration) {
    public enum Kind { DEAL, BID, LANDLORD, REVEAL, DOUBLES, PLAY, CLEAR }

    public PokerMotion {
        cards = List.copyOf(cards);
    }

    public float progress(long now) {
        return Math.min(1, Math.max(0, (now - started) / (float) duration));
    }

    public boolean active(long now) {
        return now >= started && now - started < duration;
    }

    static Optional<PokerMotion> next(@Nullable PokerTabletop previous, DoudizhuBoard board,
                                      Optional<CenterPlay> center, boolean newDeal, Spring spring, long now) {
        if (board.paused()) return Optional.empty();
        var old = previous == null ? null : previous.board();
        if (newDeal && "DEAL".equals(board.phase()) && (old == null || !"DEAL".equals(old.phase()))) {
            return Optional.of(new PokerMotion(Kind.DEAL, -1, List.of(), Spring.NONE, now, RoundTiming.DEAL_MS));
        }
        if (old == null || old.paused()) return Optional.empty();
        var event = detect(previous, board, center, spring, now);
        if (event != null) return Optional.of(event);
        // 同阶段的计时、成员上下线或重复快照只沿用原起点，不重播。
        if (!board.phase().equals(old.phase())) return Optional.empty();
        // 亮底已收牌但下一阶段包尚未到达时，保留起点以区分首次订阅，避免静态底牌闪回。
        return previous.motion().filter(m -> m.kind() == Kind.REVEAL || m.active(now));
    }

    @Nullable
    private static PokerMotion detect(PokerTabletop previous, DoudizhuBoard board, Optional<CenterPlay> center,
                                      Spring spring, long now) {
        var old = previous.board();
        boolean changed = !old.phase().equals(board.phase());
        int lord = board.landlord();
        switch (board.phase()) {
            case "REDEAL", "SHOW_BID" -> {
                for (var seat : board.seats()) {
                    if (seat.bid().isEmpty() || old.seats().stream().noneMatch(s -> s.id() == seat.id()
                            && !s.bid().equals(seat.bid()))) continue;
                    Action bid = switch (seat.bid()) {
                        case "CALL" -> Action.CALL;
                        case "ROB" -> Action.ROB;
                        case "DECLINE_CALL" -> Action.DECLINE_CALL;
                        case "DECLINE_ROB" -> Action.DECLINE_ROB;
                        default -> null;
                    };
                    if (bid != null) return new PokerMotion(Kind.BID, seat.id(), List.of(), Spring.NONE,
                            now, RoundTiming.bidMillis(bid));
                }
            }
            case "LANDLORD" -> {
                if (changed) return new PokerMotion(Kind.LANDLORD, lord, List.of(), Spring.NONE, now, RoundTiming.LANDLORD_MS);
            }
            case "REVEAL" -> {
                if (changed) return new PokerMotion(Kind.REVEAL, lord, board.bottom(), Spring.NONE, now, RoundTiming.REVEAL_MS);
            }
            case "SHOW_DOUBLES" -> {
                if (changed) return new PokerMotion(Kind.DOUBLES, lord, List.of(), Spring.NONE, now, RoundTiming.SHOW_DOUBLES_MS);
            }
            case "FINISH", "PLAY_PAUSE" -> {
                if (center.isEmpty() || center.equals(previous.center())) return null;
                var play = center.get();
                var kind = PlayRules.classify(play.cards()).orElseThrow().kind();
                boolean finish = "FINISH".equals(board.phase());
                int ms = finish ? RoundTiming.FINISH_MS : RoundTiming.playMillis(kind);
                return new PokerMotion(Kind.PLAY, play.seat(), play.cards(), finish ? spring : Spring.NONE, now, ms);
            }
            case "LEAD" -> {
                if (!changed || previous.center().isEmpty()) return null;
                var last = previous.center().get();
                if (board.seats().stream().anyMatch(s -> s.acting() && s.id() == last.seat())) {
                    return new PokerMotion(Kind.CLEAR, last.seat(), last.cards(), Spring.NONE, now, 280);
                }
            }
        }
        return null;
    }
}
