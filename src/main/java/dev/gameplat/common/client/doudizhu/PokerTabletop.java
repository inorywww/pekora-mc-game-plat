package dev.gameplat.common.client.doudizhu;

import dev.gameplat.common.game.doudizhu.network.DoudizhuBoard;
import dev.gameplat.common.game.doudizhu.network.DoudizhuBoard.Seat;
import dev.gameplat.engine.games.doudizhu.cards.PokerCard;
import dev.gameplat.engine.games.doudizhu.round.Settlement.Spring;

import javax.annotation.Nullable;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/** 仅缓存已经公开的牌和本地短提示，不依赖私人操作面板。 */
public final class PokerTabletop {
    private static final long PASS_MILLIS = 800;
    private final DoudizhuBoard board;
    private final Map<Integer, Long> passUntil = new HashMap<>();
    private final Map<Integer, List<PokerCard>> plays = new HashMap<>();
    private final int pendingPass;
    private final Optional<PokerMotion> motion;
    private final int previousCandidate;

    public PokerTabletop(@Nullable PokerTabletop before, DoudizhuBoard board, long now) {
        this(before, board, false, Spring.NONE, now);
    }

    public PokerTabletop(@Nullable PokerTabletop before, DoudizhuBoard board, boolean newDeal,
                         Spring spring, long now) {
        this.board = board;
        boolean same = before != null && sameRound(before.board, board);
        motion = PokerMotion.next(same ? before : null, board, newDeal, spring, now);
        boolean continuing = same && !board.paused() && !before.board.paused();
        previousCandidate = !continuing ? -1 : motion.isPresent() && motion.get() == before.motion.orElse(null)
                ? before.previousCandidate : before.board.candidate();
        for (var seat : board.seats()) {
            if (!seat.cards().isEmpty()) {
                plays.put(seat.id(), seat.cards().stream().sorted(PokerCard.HAND_ORDER).toList());
            }
            if (!continuing || !seat.cards().isEmpty()) continue;
            var old = before.board.seats().stream().filter(s -> s.id() == seat.id()).findFirst().orElse(null);
            // 倒计时包不能反复点亮。上次也是过牌时，仅在该席再次结束跟牌决策后重播。
            if (seat.passed() && old != null && (!old.passed() || old.acting() && !seat.acting())) {
                passUntil.put(seat.id(), now + PASS_MILLIS);
            } else if (before.showPass(seat.id(), now)) {
                passUntil.put(seat.id(), before.passUntil.get(seat.id()));
            }
        }
        pendingPass = continuing ? trackPass(before, now) : -1;
    }

    private int trackPass(PokerTabletop before, long now) {
        boolean sameTarget = before.board.target().equals(board.target());
        if ("PLAY_PAUSE".equals(board.phase()) && !board.target().isEmpty()) {
            if (sameTarget) return before.pendingPass;
            // 新目标出现时，下一席可能还保留上一次「不要」。此时不能当成新的过牌。
            var leader = board.seats().stream().filter(s -> s.cards().equals(board.target())).findFirst();
            return leader.flatMap(s -> neighbor(s, -1)).filter(Seat::passed).map(Seat::id).orElse(-1);
        }
        if (before.board.target().isEmpty() || !"PLAY_PAUSE".equals(before.board.phase())) return -1;
        var actor = board.seats().stream().filter(Seat::acting).findFirst().orElse(null);
        if (actor == null) return -1;
        if ("LEAD".equals(board.phase()) && before.board.seats().stream()
                .anyMatch(s -> s.id() == actor.id() && s.cards().equals(before.board.target()))) {
            // 连续过牌后直接清场，领出者的顺时针邻座刚刚过牌。
            neighbor(actor, 1).ifPresent(s -> passUntil.put(s.id(), now + PASS_MILLIS));
            if (before.pendingPass >= 0) passUntil.put(before.pendingPass, now + PASS_MILLIS);
        } else if (sameTarget && "FOLLOW".equals(board.phase()) && before.pendingPass >= 0) {
            // 同一目标仍在，已轮到后继席，才能确定上一席再次过牌。
            neighbor(actor, 1).filter(s -> s.id() == before.pendingPass && s.passed())
                    .ifPresent(s -> passUntil.put(s.id(), now + PASS_MILLIS));
        }
        return -1;
    }

    private Optional<Seat> neighbor(Seat seat, int direction) {
        return board.seats().stream().filter(s -> s.id() != seat.id())
                .min(Comparator.comparingInt(s -> Math.floorMod(direction * (s.chair() - seat.chair()), 4)));
    }

    public DoudizhuBoard board() {
        return board;
    }

    public Optional<PokerMotion> motion() { return motion; }

    int previousCandidate() { return previousCandidate; }

    float passProgress(int seat, long now) {
        var end = passUntil.get(seat);
        return end == null ? 1 : Math.max(0, Math.min(1, 1 - (end - now) / (float) PASS_MILLIS));
    }

    public static boolean sameRound(DoudizhuBoard a, DoudizhuBoard b) {
        return a.dimension().equals(b.dimension()) && a.center().equals(b.center())
                && a.tableId().equals(b.tableId()) && a.roundId().equals(b.roundId());
    }

    boolean showPass(int seat, long now) {
        return now < passUntil.getOrDefault(seat, Long.MIN_VALUE);
    }

    List<PokerCard> cards(int seat) {
        return plays.getOrDefault(seat, List.of());
    }

    boolean bright(DoudizhuBoard.Seat seat) {
        if (!board.target().isEmpty()) return seat.cards().equals(board.target());
        // 王炸和末手立即撤去跟牌目标，展示期间仍以本手为主。
        if ("FINISH".equals(board.phase())) return seat.count() == 0;
        return board.seats().stream().noneMatch(s -> rocket(s.cards())) || rocket(seat.cards());
    }

    private static boolean rocket(List<PokerCard> cards) {
        return cards.size() == 2 && cards.get(0).rank().isJoker() && cards.get(1).rank().isJoker();
    }
}
