package dev.gameplat.engine.games.colorcards;

import java.util.List;
import java.util.OptionalInt;
import java.util.UUID;

/** 每局只有一次正式结果。以唯一对局 ID 作为结算去重键，不持有任何手牌。 */
public record Settlement(UUID roundId, List<Entry> entries) {
    public enum Outcome { WIN, LOSS, DRAW }

    public record Entry(int seat, UUID player, Outcome outcome, int remaining) {}

    public Settlement {
        entries = List.copyOf(entries);
    }

    static Settlement finish(UUID id, List<ColorCardsView.Seat> seats, OptionalInt winner) {
        return new Settlement(id, seats.stream().map(seat -> {
            Outcome result = winner.isEmpty() ? Outcome.DRAW
                    : winner.getAsInt() == seat.seat() ? Outcome.WIN : Outcome.LOSS;
            return new Entry(seat.seat(), seat.player(), result, seat.remaining());
        }).toList());
    }
}
