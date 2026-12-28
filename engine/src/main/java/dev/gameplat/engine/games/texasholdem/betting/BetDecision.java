package dev.gameplat.engine.games.texasholdem.betting;

import java.util.EnumSet;
import java.util.Set;

/** 属于一席的一次决定。主动用尽余额只能走明确的 ALL_IN，不能借普通跟注或加注绕过。 */
public record BetDecision(long id, int seat, BetOptions amounts) {
    public enum Action { CHECK, FOLD, CALL, BET, RAISE, ALL_IN }

    public Set<Action> actions() {
        var actions = EnumSet.noneOf(Action.class);
        if (amounts.callCost() == 0) {
            actions.add(Action.CHECK);
        } else {
            actions.add(Action.FOLD);
            actions.add(amounts.callCost() == amounts.balance() ? Action.ALL_IN : Action.CALL);
        }
        if (amounts.canRaise()) {
            actions.add(Action.ALL_IN);
            if (amounts.minRaiseTo() < amounts.allInTo()) {
                actions.add(amounts.toMatch() == 0 ? Action.BET : Action.RAISE);
            }
        }
        return Set.copyOf(actions);
    }

    /** 下注、加注、全下传本轮目标，其他动作的金额必须为零。先检查 long 再转换。 */
    public boolean accepts(Action action, long target) {
        if (action == null || !actions().contains(action)) return false;
        return switch (action) {
            case CHECK, FOLD, CALL -> target == 0;
            case BET, RAISE -> target < amounts.allInTo() && amounts.acceptsRaiseTo(target);
            case ALL_IN -> target == amounts.allInTo();
        };
    }
}
