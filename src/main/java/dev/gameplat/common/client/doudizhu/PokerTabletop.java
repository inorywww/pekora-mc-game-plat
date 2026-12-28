package dev.gameplat.common.client.doudizhu;

import dev.gameplat.common.client.animation.LastCardEvent;
import dev.gameplat.common.client.doudizhu.animation.TableAnimation;
import dev.gameplat.common.client.effect.LastCardMarker;
import dev.gameplat.common.game.doudizhu.network.DoudizhuBoard;
import dev.gameplat.common.game.doudizhu.network.DoudizhuBoard.Seat;
import dev.gameplat.engine.games.doudizhu.Doudizhu;
import dev.gameplat.engine.games.doudizhu.cards.PokerCard;
import dev.gameplat.engine.games.doudizhu.cards.PokerDeal;
import dev.gameplat.engine.games.doudizhu.round.Settlement.Spring;

import javax.annotation.Nullable;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static dev.gameplat.engine.games.doudizhu.round.RoundTiming.PASS_MS;

/** 仅缓存已经公开的牌和本地短提示，不依赖私人操作面板。 */
public final class PokerTabletop {
    private final DoudizhuBoard board;
    private final Map<Integer, Long> passUntil = new HashMap<>();
    private final Optional<CenterPlay> center;
    private final int pendingPass;
    private final Optional<PokerMotion> motion;
    private final int previousCandidate;
    private final Map<Integer, LastCardEvent<String>> lastPlays = new HashMap<>();

    public PokerTabletop(@Nullable PokerTabletop before, DoudizhuBoard board, long now) {
        this(before, board, false, Spring.NONE, now);
    }

    public PokerTabletop(@Nullable PokerTabletop before, DoudizhuBoard board, boolean newDeal,
                         Spring spring, long now) {
        this.board = board;
        boolean same = before != null && sameRound(before.board, board);
        center = centerPlay(board);
        motion = PokerMotion.next(same ? before : null, board, center, newDeal, spring, now);
        boolean continuing = same && !board.paused() && !before.board.paused();
        if (continuing) trackLastCards(before);
        previousCandidate = !continuing ? -1 : continuesMotionOf(before)
                ? before.previousCandidate : before.board.candidate();
        for (var seat : board.seats()) {
            if (!continuing || !seat.cards().isEmpty()) continue;
            var old = before.board.seats().stream().filter(s -> s.id() == seat.id()).findFirst().orElse(null);
            // 倒计时包不能反复点亮。上次也是过牌时，仅在该席再次结束跟牌决策后重播。
            if (seat.passed() && old != null && (!old.passed() || old.acting() && !seat.acting())) {
                passUntil.put(seat.id(), now + PASS_MS);
            } else if (before.showPass(seat.id(), now)) {
                passUntil.put(seat.id(), before.passUntil.get(seat.id()));
            }
        }
        pendingPass = continuing ? trackPass(before, now) : -1;
    }

    // 出牌动画通常先于通知结束。按席保留原出牌时刻，跟牌或另一人报单不截断前一席。
    private void trackLastCards(PokerTabletop before) {
        var play = motion.orElse(null);
        for (var seat : board.seats()) {
            if (seat.count() != 1) continue;
            var old = before.board.seats().stream().filter(s -> s.id() == seat.id()).findFirst().orElse(null);
            if (old == null || old.chair() != seat.chair() || !old.name().equals(seat.name())
                    || !old.presence().equals(seat.presence()) || old.maid() != seat.maid()
                    || !old.managedPlayer().equals(seat.managedPlayer())) continue;
            if (old.count() > 1 && play != null && play.kind() == PokerMotion.Kind.PLAY
                    && play.seat() == seat.id() && "PLAY_PAUSE".equals(board.phase())) {
                lastPlays.put(seat.id(), new LastCardEvent<>(seat.chair(), seat.name(), play.started(),
                        play.started() + TableAnimation.PLAY_ARRIVAL_MS));
            } else if (old.count() == 1 && before.lastPlays.containsKey(seat.id())) {
                lastPlays.put(seat.id(), before.lastPlays.get(seat.id()));
            }
        }
    }

    long lastCardAge(Seat seat, long seatedSince, long now) {
        var play = lastPlays.get(seat.id());
        if (board.paused() || play == null || !play.matches(seat.chair(), seat.name())) return LastCardMarker.STEADY;
        return play.age(now, seatedSince);
    }

    private int trackPass(PokerTabletop before, long now) {
        // 第二家过牌后立即清场。从刚结束的跟牌席位恢复最后一个「不要」提示。
        if ("FOLLOW".equals(before.board.phase()) && "LEAD".equals(board.phase())) {
            before.board.seats().stream().filter(Seat::acting).findFirst()
                    .ifPresent(s -> passUntil.put(s.id(), now + PASS_MS));
            return -1;
        }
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
            neighbor(actor, 1).ifPresent(s -> passUntil.put(s.id(), now + PASS_MS));
            if (before.pendingPass >= 0) passUntil.put(before.pendingPass, now + PASS_MS);
        } else if (sameTarget && "FOLLOW".equals(board.phase()) && before.pendingPass >= 0) {
            // 同一目标仍在，已轮到后继席，才能确定上一席再次过牌。
            neighbor(actor, 1).filter(s -> s.id() == before.pendingPass && s.passed())
                    .ifPresent(s -> passUntil.put(s.id(), now + PASS_MS));
        }
        return -1;
    }

    private Optional<Seat> neighbor(Seat seat, int direction) {
        return board.seats().stream().filter(s -> s.id() != seat.id())
                .min(Comparator.comparingInt(s -> direction > 0
                        ? Doudizhu.CHAIRS.clockwiseSteps(seat.chair(), s.chair())
                        : Doudizhu.CHAIRS.clockwiseSteps(s.chair(), seat.chair())));
    }

    public DoudizhuBoard board() {
        return board;
    }

    public Optional<PokerMotion> motion() { return motion; }

    /** 同一动画对象仅更新快照。两边都没有动画时仍需通知声轨中断。 */
    public boolean continuesMotionOf(@Nullable PokerTabletop before) {
        return before != null && motion.isPresent() && motion.get() == before.motion.orElse(null);
    }

    int previousCandidate() { return previousCandidate; }

    float passProgress(int seat, long now) {
        var end = passUntil.get(seat);
        return end == null ? 1 : Math.max(0, Math.min(1, 1 - (end - now) / (float) PASS_MS));
    }

    public static boolean sameRound(DoudizhuBoard a, DoudizhuBoard b) {
        return a.dimension().equals(b.dimension()) && a.center().equals(b.center())
                && a.tableId().equals(b.tableId()) && a.roundId().equals(b.roundId());
    }

    boolean showPass(int seat, long now) {
        return now < passUntil.getOrDefault(seat, Long.MIN_VALUE);
    }

    record CenterPlay(int seat, int chair, List<PokerCard> cards) {}

    Optional<CenterPlay> center() { return center; }

    static List<PokerCard> hudCards(DoudizhuBoard board, Optional<PokerTabletop> scene) {
        return switch (board.phase()) {
            case "REVEAL", "DOUBLE", "SHOW_DOUBLES" -> board.bottom();
            // 重连时也能区分首手与重新领出，后者不能重新亮底。
            case "LEAD" -> board.seats().stream().anyMatch(s ->
                    s.id() == board.landlord() && s.count() == PokerDeal.MAX_HAND_SIZE)
                    ? board.bottom() : List.of();
            case "PLAY_PAUSE", "FOLLOW", "FINISH" -> {
                // 两个同步包可能先后到达。只复用同一快照的桌心牌，否则从当前视图恢复。
                var play = scene.filter(s -> s.board.equals(board)).map(PokerTabletop::center)
                        .orElseGet(() -> centerPlay(board));
                yield play.map(CenterPlay::cards).orElse(List.of());
            }
            default -> List.of();
        };
    }

    private static Optional<CenterPlay> centerPlay(DoudizhuBoard board) {
        return lastPlay(board).map(s -> new CenterPlay(s.id(), s.chair(),
                s.cards().stream().sorted(PokerCard.HAND_ORDER).toList()));
    }

    // 只从当前公开快照恢复，不依赖曾经在场。旧席位仍可能保留上一手记录。
    private static Optional<Seat> lastPlay(DoudizhuBoard board) {
        var played = board.seats().stream().filter(s -> !s.cards().isEmpty()).toList();
        if ("FINISH".equals(board.phase())) return played.stream().filter(s -> s.count() == 0).findFirst();
        boolean pause = "PLAY_PAUSE".equals(board.phase());
        if (!pause && !"FOLLOW".equals(board.phase())) return Optional.empty();
        if (!board.target().isEmpty()) {
            return played.stream().filter(s -> s.cards().equals(board.target())).findFirst();
        }
        if (!pause) return Optional.empty();
        // 两家过牌只剩领出者，王炸则会撤掉目标但可能还留着其他席的牌。
        return played.size() == 1 ? Optional.of(played.get(0))
                : played.stream().filter(s -> rocket(s.cards())).findFirst();
    }

    private static boolean rocket(List<PokerCard> cards) {
        return cards.size() == 2 && cards.get(0).rank().isJoker() && cards.get(1).rank().isJoker();
    }
}
