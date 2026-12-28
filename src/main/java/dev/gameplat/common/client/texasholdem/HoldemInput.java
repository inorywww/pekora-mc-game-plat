package dev.gameplat.common.client.texasholdem;

import dev.gameplat.common.game.texasholdem.network.HoldemState;
import dev.gameplat.engine.games.texasholdem.betting.BetDecision;

/** 每次决定重新选择金额。整秒倒数刷新不撤销编辑，换席、换决定和管理授权变化会撤销。 */
final class HoldemInput {
    private HoldemState shown;
    private BetDecision.Action raise;
    private int target;
    private boolean allIn;

    boolean matches(HoldemState next) {
        if (shown == null || next == null) return false;
        return shown.self() == next.self() && shown.tableId().equals(next.tableId())
                && shown.roundId().equals(next.roundId()) && shown.token() == next.token()
                && shown.revision() == next.revision() && shown.confirming() == next.confirming()
                && shown.canClear() == next.canClear() && shown.canResume() == next.canResume()
                && shown.decision().equals(next.decision()) && shown.view().equals(next.view());
    }

    void sync(HoldemState next) {
        if (!matches(next)) {
            raise = null;
            target = 0;
            allIn = false;
        }
        shown = next;
    }

    void edit(BetDecision.Action action) {
        raise = action;
        target = shown.decision().orElseThrow().amounts().minRaiseTo();
    }

    BetDecision.Action raise() { return raise; }
    boolean allIn() { return allIn; }
    int target() { return target; }

    void select(int value) {
        if (shown.decision().orElseThrow().accepts(raise, value)) target = value;
    }

    void confirmAllIn() { allIn = true; }

    boolean back() {
        if (allIn) allIn = false;
        else if (raise != null) raise = null;
        else return false;
        return true;
    }
}
