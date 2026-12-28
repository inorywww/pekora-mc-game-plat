package dev.gameplat.engine.games.texasholdem;

import dev.gameplat.engine.games.texasholdem.settlement.MatchScore;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/** 局外人只有公开桌面。本人底牌、同时亮牌、本手结果和成绩单分别按接收者投影。 */
public record HoldemView(int handNumber, int handLimit, int dealer, int smallBlind, int bigBlind,
                         int pot, List<Seat> seats, List<HoldemCard> board, List<HoldemCard> ownCards,
                         Map<Integer, List<HoldemCard>> showdown, Optional<HandResult> result,
                         Optional<MatchScore> score) {
    public record Seat(int seatId, int chairIndex, int balance, int invested, int paidThisRound, boolean folded) {}

    public HoldemView {
        seats = List.copyOf(seats);
        board = List.copyOf(board);
        ownCards = List.copyOf(ownCards);
        var shown = new HashMap<Integer, List<HoldemCard>>();
        showdown.forEach((seat, cards) -> shown.put(seat, List.copyOf(cards)));
        showdown = Map.copyOf(shown);
    }
}
