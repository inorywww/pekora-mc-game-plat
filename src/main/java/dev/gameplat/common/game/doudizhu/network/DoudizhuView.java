package dev.gameplat.common.game.doudizhu.network;

import dev.gameplat.engine.games.doudizhu.cards.PokerCard;
import dev.gameplat.engine.games.doudizhu.round.Action;
import dev.gameplat.engine.games.doudizhu.round.Settlement;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/** 本人操作视图。管理或替补确认时 self 为 -1，不附带手牌和结算。 */
public record DoudizhuView(DoudizhuBoard board, int self, List<PokerCard> hand, Set<Action> actions,
                           long window, long revision, boolean canResume, boolean canYield,
                           boolean canClear, List<Integer> replacements, Optional<Result> result) {
    /** 只有最终结算的本人视图携带明细。公共倍数、炸弹总数和个人加倍已在公开桌面。 */
    public record Result(Map<Integer, Integer> points, int bid, boolean rocket, Settlement.Spring spring) {
        public Result {
            points = Map.copyOf(points);
        }

        public static Result from(Settlement settlement) {
            return new Result(settlement.points(), settlement.bidMultiplier(),
                    settlement.rocketPlayed(), settlement.spring());
        }
    }

    public Map<Integer, Integer> points() {
        return result.map(Result::points).orElse(Map.of());
    }
}
