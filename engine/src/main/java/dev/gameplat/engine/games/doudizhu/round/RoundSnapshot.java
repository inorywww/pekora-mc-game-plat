package dev.gameplat.engine.games.doudizhu.round;

import dev.gameplat.engine.games.doudizhu.cards.PokerCard;
import dev.gameplat.engine.games.doudizhu.round.DoudizhuRound.Bid;
import dev.gameplat.engine.games.doudizhu.round.DoudizhuRound.Move;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/** 仅供服务端存档。保留未公开选择及后续随机结果，操作窗口重载时重新起号。 */
public record RoundSnapshot(int openingSeat, long redealSeed, int forcedSeat, int dealNumber, Phase phase,
                            long remainingMillis, List<Bid> bids, Map<Integer, Boolean> choices,
                            Map<Integer, List<PokerCard>> hands, List<PokerCard> bottom, List<PokerCard> played,
                            Optional<Turn> turn) {
    public RoundSnapshot {
        bids = List.copyOf(bids);
        choices = Map.copyOf(choices);
        var copy = new HashMap<Integer, List<PokerCard>>();
        hands.forEach((seat, cards) -> copy.put(seat, List.copyOf(cards)));
        hands = Map.copyOf(copy);
        bottom = List.copyOf(bottom);
        played = List.copyOf(played);
    }

    public record Turn(int actor, int leader, int bombs, boolean rocketPlayed, Map<Integer, Integer> playCounts,
                       List<PokerCard> targetCards, Map<Integer, Move> moves, Optional<Move> lastMove) {
        public Turn {
            playCounts = Map.copyOf(playCounts);
            targetCards = List.copyOf(targetCards);
            moves = Map.copyOf(moves);
        }
    }
}
