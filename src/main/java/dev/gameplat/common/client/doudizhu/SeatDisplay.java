package dev.gameplat.common.client.doudizhu;

import dev.gameplat.common.game.doudizhu.network.DoudizhuBoard;
import dev.gameplat.common.game.doudizhu.network.DoudizhuBoard.Seat;
import dev.gameplat.engine.games.doudizhu.round.Settlement;
import dev.gameplat.engine.games.doudizhu.round.Settlement.Share;

import java.util.Comparator;
import java.util.List;
import java.util.OptionalInt;

/** 仅用公开数据驱动头像、接替确认与实时分值。秘密选择期间连部分分值也不显示。 */
final class SeatDisplay {
    private SeatDisplay() {}

    static List<Seat> relative(DoudizhuBoard board, int self) {
        int chair = board.seats().stream().filter(s -> s.id() == self).findFirst().orElseThrow().chair();
        return board.seats().stream().sorted(Comparator.comparingInt(s -> Math.floorMod(chair - s.chair(), 4))).toList();
    }

    static OptionalInt amount(DoudizhuBoard board, int seat) {
        var seats = board.seats();
        if (board.landlord() < 0 || seats.size() != 3 || seats.stream().anyMatch(s -> s.doubled() < 1)) {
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
