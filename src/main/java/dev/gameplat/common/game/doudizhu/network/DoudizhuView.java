package dev.gameplat.common.game.doudizhu.network;

import dev.gameplat.engine.games.doudizhu.cards.PokerCard;
import dev.gameplat.engine.games.doudizhu.round.Action;
import dev.gameplat.engine.games.doudizhu.round.Settlement;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/** 本人操作视图。管理或替补确认时 self 为 -1，不附带手牌、女仆实体标识和结算。 */
public record DoudizhuView(DoudizhuBoard board, int self, List<PokerCard> hand, Set<Action> actions,
                           long window, long revision, boolean canResume, boolean canYield,
                           boolean canClear, List<Integer> replacements, Optional<Result> result,
                           boolean needsMaidReplacement, Map<Integer, UUID> maidIds) {
    public DoudizhuView {
        maidIds = self < 0 ? Map.of() : Map.copyOf(maidIds);
    }

    public DoudizhuView(DoudizhuBoard board, int self, List<PokerCard> hand, Set<Action> actions,
                         long window, long revision, boolean canResume, boolean canYield,
                         boolean canClear, List<Integer> replacements, Optional<Result> result,
                         boolean needsMaidReplacement) {
        this(board, self, hand, actions, window, revision, canResume, canYield, canClear, replacements, result,
                needsMaidReplacement, Map.of());
    }

    public DoudizhuView(DoudizhuBoard board, int self, List<PokerCard> hand, Set<Action> actions,
                         long window, long revision, boolean canResume, boolean canYield,
                         boolean canClear, List<Integer> replacements, Optional<Result> result) {
        this(board, self, hand, actions, window, revision, canResume, canYield, canClear, replacements, result, false);
    }

    /** 只按当前桌面与逻辑席取实体标识。女仆被电脑接替后不能沿用旧参赛者 UUID。 */
    public Optional<UUID> maidId(DoudizhuBoard.Seat seat) {
        if (!seat.maid() || seat.managedPlayer().isPresent() || !"SEATED".equals(seat.presence())
                || !board.seats().contains(seat)) return Optional.empty();
        return Optional.ofNullable(maidIds.get(seat.id()));
    }

    public boolean timedDecision() {
        return self >= 0 && window > 0 && !board.paused() && board.seconds() > 0
                && !actions.isEmpty() && result.isEmpty();
    }

    /** 仅本席能结合自己的授权动作与公开行动席识别自动等待，不另发自动标记。 */
    public boolean automaticPass() {
        if (!timedDecision() || hand.isEmpty() || actions.size() != 1 || !actions.contains(Action.PASS)
                || !"FOLLOW".equals(board.phase())) return false;
        for (var seat : board.seats()) {
            if (seat.id() == self) return seat.acting() && "SEATED".equals(seat.presence());
        }
        return false;
    }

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
