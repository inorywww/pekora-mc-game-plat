package dev.gameplat.engine.games.texasholdem;

import java.util.List;

/** 只投影当前公开牌和接收者自己的底牌。局外人没有底牌。 */
public record HoldemView(int handNumber, int handLimit, int dealer, int smallBlind, int bigBlind,
                         int pot, List<Seat> seats, List<HoldemCard> board, List<HoldemCard> ownCards) {
    public record Seat(int seatId, int chairIndex, int balance, int invested, int paidThisRound, boolean folded) {}

    public HoldemView {
        seats = List.copyOf(seats);
        board = List.copyOf(board);
        ownCards = List.copyOf(ownCards);
    }
}
