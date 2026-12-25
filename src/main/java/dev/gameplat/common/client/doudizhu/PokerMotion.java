package dev.gameplat.common.client.doudizhu;

import dev.gameplat.common.game.doudizhu.network.DoudizhuBoard;
import dev.gameplat.common.game.doudizhu.network.DoudizhuBoard.Seat;
import dev.gameplat.engine.games.doudizhu.cards.PokerCard;
import dev.gameplat.engine.games.doudizhu.round.Settlement.Spring;
import dev.gameplat.engine.games.doudizhu.rules.PlayKind;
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
                                      boolean newDeal, Spring spring, long now) {
        if (board.paused()) return Optional.empty();
        var old = previous == null ? null : previous.board();
        if (newDeal && "DEAL".equals(board.phase()) && (old == null || !"DEAL".equals(old.phase()))) {
            return Optional.of(new PokerMotion(Kind.DEAL, -1, List.of(), Spring.NONE, now, 1500));
        }
        if (old == null || old.paused()) return Optional.empty();
        var event = detect(old, board, spring, now);
        if (event != null) return Optional.of(event);
        // 同阶段的计时、成员上下线或重复快照只沿用原起点，不重播。
        return board.phase().equals(old.phase()) ? previous.motion().filter(m -> m.active(now)) : Optional.empty();
    }

    @Nullable
    private static PokerMotion detect(DoudizhuBoard old, DoudizhuBoard board, Spring spring, long now) {
        boolean changed = !old.phase().equals(board.phase());
        int lord = board.landlord();
        switch (board.phase()) {
            case "REDEAL", "SHOW_BID" -> {
                for (var seat : board.seats()) {
                    if (seat.bid().isEmpty() || old.seats().stream().noneMatch(s -> s.id() == seat.id()
                            && !s.bid().equals(seat.bid()))) continue;
                    int ms = switch (seat.bid()) {
                        case "CALL" -> 800;
                        case "ROB" -> 1000;
                        default -> 600;
                    };
                    return new PokerMotion(Kind.BID, seat.id(), List.of(), Spring.NONE, now, ms);
                }
            }
            case "LANDLORD" -> {
                if (changed) return new PokerMotion(Kind.LANDLORD, lord, List.of(), Spring.NONE, now, 1000);
            }
            case "REVEAL" -> {
                if (changed) return new PokerMotion(Kind.REVEAL, lord, board.bottom(), Spring.NONE, now, 2000);
            }
            case "SHOW_DOUBLES" -> {
                if (changed) return new PokerMotion(Kind.DOUBLES, lord, List.of(), Spring.NONE, now, 1500);
            }
            case "FINISH", "PLAY_PAUSE" -> {
                for (var seat : board.seats()) {
                    if (seat.cards().isEmpty() || old.seats().stream().noneMatch(s -> s.id() == seat.id()
                            && !s.cards().equals(seat.cards()))) continue;
                    var kind = PlayRules.classify(seat.cards()).orElseThrow().kind();
                    boolean finish = "FINISH".equals(board.phase());
                    int ms = finish || kind == PlayKind.BOMB ? 1500 : kind == PlayKind.ROCKET ? 2500 : 600;
                    return new PokerMotion(Kind.PLAY, seat.id(), seat.cards(), finish ? spring : Spring.NONE, now, ms);
                }
            }
            case "LEAD" -> {
                // 王炸和第二家手动过牌后目标已空，按刚获得领出权的席位收牌。
                if (changed) {
                    int leader = board.seats().stream().filter(Seat::acting).mapToInt(Seat::id).findFirst().orElse(-1);
                    for (var seat : old.seats()) {
                        if (leader == seat.id() && !seat.cards().isEmpty()) {
                            return new PokerMotion(Kind.CLEAR, leader, seat.cards(), Spring.NONE, now, 280);
                        }
                    }
                }
            }
        }
        return null;
    }
}
