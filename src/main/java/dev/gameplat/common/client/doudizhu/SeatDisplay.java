package dev.gameplat.common.client.doudizhu;

import dev.gameplat.common.client.ring.RingLayout;
import dev.gameplat.common.game.doudizhu.network.DoudizhuBoard;
import dev.gameplat.common.game.doudizhu.network.DoudizhuBoard.Seat;
import dev.gameplat.engine.games.doudizhu.Doudizhu;
import dev.gameplat.engine.games.doudizhu.cards.PokerDeal;
import dev.gameplat.engine.games.doudizhu.round.Phase;
import dev.gameplat.engine.games.doudizhu.round.Settlement;
import dev.gameplat.engine.games.doudizhu.round.Settlement.Share;

import java.util.Comparator;
import java.util.List;
import java.util.OptionalInt;

/** 仅用公开数据驱动头像、接替确认与实时分值。秘密选择期间连部分分值也不显示。 */
record SeatDisplay(DoudizhuBoard board, List<Seat> seats, RingLayout layout) {
    static SeatDisplay arrange(DoudizhuBoard board, int self, int width, int height) {
        var seats = relative(board, self);
        var layout = RingLayout.arrange(seats.stream().map(Seat::id).toList(), true,
                RingLayout.Order.COUNTERCLOCKWISE, width, height)
                .fitAbove(MatchLayout.waiting(width, height, height).phaseY());
        return new SeatDisplay(board, seats, layout);
    }

    int hovered(int screenX, int screenY) {
        int x = layout.local(screenX), y = layout.local(screenY);
        int half = layout.faceSize() / 2 + 5;
        for (int i = 0; i < seats.size(); i++) {
            var slot = layout.slots().get(i);
            if (Math.abs(x - slot.x()) <= half && Math.abs(y - slot.y()) <= half) return i;
        }
        return -1;
    }

    String attendance() {
        return seats.stream().filter(s -> "SEATED".equals(s.presence())).count() + "/" + seats.size();
    }

    boolean active(Seat seat) {
        return !board.paused() && seat.acting();
    }

    boolean locked(Seat seat) {
        return "DOUBLE".equals(board.phase()) && seat.chosen();
    }

    // 同时加倍时可有多个行动者。本人用底部决策条，其他人只看公开计时。
    float outerTimer(Seat seat) {
        if (!active(seat) || seat.id() == seats.get(0).id() || board.seconds() <= 0) return 0;
        int limit = limitSeconds(board, seat.count());
        return Math.min(1f, board.seconds() / (float) limit);
    }

    static int limitSeconds(DoudizhuBoard board, int count) {
        return Math.max(1, Phase.valueOf(board.phase()).decisionSeconds(count == PokerDeal.MAX_HAND_SIZE));
    }

    OptionalInt centerAmount() {
        return board.paused() ? OptionalInt.empty() : amount(board, seats.get(0).id());
    }

    List<Seat> breakdown(int hovered) {
        if (hovered != 0 || seats.get(0).id() != board.landlord() || centerAmount().isEmpty()) return List.of();
        return seats.subList(1, seats.size());
    }

    static List<Seat> relative(DoudizhuBoard board, int self) {
        int chair = board.seats().stream().filter(s -> s.id() == self).findFirst().orElseThrow().chair();
        return board.seats().stream().sorted(Comparator.comparingInt(s -> Doudizhu.CHAIRS.clockwiseSteps(s.chair(), chair))).toList();
    }

    static OptionalInt amount(DoudizhuBoard board, int seat) {
        var seats = board.seats();
        if (board.landlord() < 0 || "DOUBLE".equals(board.phase()) || seats.size() != 3
                || seats.stream().anyMatch(s -> s.doubled() < 1)) {
            return OptionalInt.empty();
        }
        int lord = seats.stream().filter(s -> s.id() == board.landlord()).mapToInt(Seat::doubled).findFirst().orElse(0);
        if (lord == 0) return OptionalInt.empty();
        return seats.stream().filter(s -> s.id() != board.landlord())
                .filter(s -> seat == board.landlord() || seat == s.id())
                .mapToInt(s -> Share.of(board.multiplier(), lord, s.doubled()).capped()).reduce(Integer::sum);
    }

    static boolean atCap(DoudizhuBoard board, int seat) {
        return board.seats().stream().anyMatch(s -> s.id() != board.landlord()
                && (seat == board.landlord() || seat == s.id())
                && amount(board, s.id()).orElse(0) == Settlement.SHARE_CAP);
    }
}
