package dev.gameplat.engine.games.doudizhu.ai;

import dev.gameplat.engine.games.doudizhu.cards.PokerCard;
import dev.gameplat.engine.games.doudizhu.round.Action;
import dev.gameplat.engine.games.doudizhu.round.DoudizhuRound.Bid;
import dev.gameplat.engine.games.doudizhu.round.DoudizhuRound.Move;
import dev.gameplat.engine.games.doudizhu.round.Phase;
import dev.gameplat.engine.games.doudizhu.rules.PlayPattern;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.Set;

/** 本席手牌和公开桌面。played 为已出牌，moves 只保留本轮各席最近的出牌或过牌。 */
public record DoudizhuInput(int seat, List<PokerCard> hand, Phase phase, Set<Action> actions,
                            List<Integer> counterclockwise, Map<Integer, Integer> handSizes,
                            int dealNumber, List<Bid> bids, OptionalInt candidate, OptionalInt landlord,
                            int bidMultiplier, List<PokerCard> bottom, Map<Integer, Boolean> doubles,
                            int bombs, List<PokerCard> played, Map<Integer, Move> moves,
                            OptionalInt leader, Optional<PlayPattern> target, List<PokerCard> targetCards) {
    public DoudizhuInput {
        hand = List.copyOf(hand);
        actions = Set.copyOf(actions);
        counterclockwise = List.copyOf(counterclockwise);
        handSizes = Map.copyOf(handSizes);
        bids = List.copyOf(bids);
        bottom = List.copyOf(bottom);
        doubles = Map.copyOf(doubles);
        played = List.copyOf(played);
        moves = Map.copyOf(moves);
        targetCards = List.copyOf(targetCards);
    }
}
