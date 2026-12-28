package dev.gameplat.common.client.texasholdem;

import dev.gameplat.common.game.texasholdem.network.HoldemState;
import dev.gameplat.engine.games.texasholdem.HoldemView.Seat;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/** 最后一手的分池展示结束后，直接按服务端锁定的最终金额排整场名次。 */
final class HoldemScores {
    private HoldemScores() {}

    record Row(Seat seat, int rank, String name, int balance, int net, boolean self) {}

    static List<Row> rows(HoldemState state) {
        var result = state.view().score().orElseThrow();
        var seats = state.view().seats().stream()
                .sorted(Comparator.comparingInt((Seat seat) -> result.balances().get(seat.seatId())).reversed()
                        .thenComparing(seat -> HoldemRing.scoreName(state, seat.seatId()))
                        .thenComparingInt(Seat::chairIndex))
                .toList();
        var rows = new ArrayList<Row>();
        int rank = 0;
        for (var seat : seats) {
            int id = seat.seatId();
            int balance = result.balances().get(id);
            if (rows.isEmpty() || rows.get(rows.size() - 1).balance() != balance) rank = rows.size() + 1;
            rows.add(new Row(seat, rank, HoldemRing.scoreName(state, id), balance, result.net().get(id),
                    id == state.self()));
        }
        return List.copyOf(rows);
    }

    static boolean ranked(HoldemState state) {
        return state.drivers().computers().isEmpty() && state.drivers().maids().isEmpty();
    }
}
