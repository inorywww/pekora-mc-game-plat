package dev.gameplat.common.client.texasholdem;

import dev.gameplat.common.client.input.ScreenPresses;
import dev.gameplat.common.game.texasholdem.network.HoldemRequest;
import dev.gameplat.common.game.texasholdem.network.HoldemState;
import dev.gameplat.engine.games.texasholdem.betting.BetDecision;
import dev.gameplat.engine.games.texasholdem.betting.BetDecision.Action;

import java.util.Optional;

import static dev.gameplat.engine.games.texasholdem.betting.BetDecision.Action.*;

/** 每次决定重新选择金额。整秒倒数刷新不撤销编辑，换席、换决定和管理授权变化会撤销。 */
final class HoldemInput {
    record Slots(Action left, Action middle, Action right) {}

    static Slots slots(BetDecision decision) {
        var legal = decision.actions();
        // 只够跟注时的全下占跟注位，短码主动加注的全下占加注位。
        Action middle = legal.contains(CHECK) ? CHECK : legal.contains(CALL) ? CALL : ALL_IN;
        Action right = legal.contains(BET) ? BET : legal.contains(RAISE) ? RAISE
                : middle != ALL_IN && legal.contains(ALL_IN) ? ALL_IN : null;
        return new Slots(legal.contains(FOLD) ? FOLD : null, middle, right);
    }

    private HoldemState shown;
    private Action raise;
    private HoldemAmount amount;
    private boolean menu;
    private boolean allIn;
    private boolean readySubmitted;
    private long blockUntil;

    boolean matches(HoldemState next) {
        if (shown == null || next == null) return false;
        return shown.self() == next.self() && shown.tableId().equals(next.tableId())
                && shown.dimension().equals(next.dimension()) && shown.center().equals(next.center())
                && shown.roundId().equals(next.roundId()) && shown.token() == next.token()
                && shown.revision() == next.revision() && shown.confirming() == next.confirming()
                && shown.confirmingReplacement() == next.confirmingReplacement()
                && shown.needsMaidReplacement() == next.needsMaidReplacement()
                && shown.ready().total() == next.ready().total() && shown.ready().self() == next.ready().self()
                && shown.canClear() == next.canClear() && shown.canResume() == next.canResume()
                && shown.decision().equals(next.decision()) && shown.view().equals(next.view());
    }

    void sync(HoldemState next) {
        if (!matches(next)) {
            raise = null;
            amount = null;
            menu = false;
            allIn = false;
            readySubmitted = false;
        }
        shown = next;
    }

    void edit(Action action) {
        var decision = shown.decision().orElseThrow();
        if ((action != BET && action != RAISE) || !decision.actions().contains(action)) return;
        raise = action;
        amount = new HoldemAmount(decision.amounts());
    }

    Action raise() { return raise; }
    boolean allIn() { return allIn; }
    HoldemAmount amount() { return amount; }
    int target() { return amount == null ? 0 : amount.target(); }

    void select(int value) {
        if (shown.decision().orElseThrow().accepts(raise, value)) amount.pick(value);
    }

    void confirmAllIn() {
        if (shown.decision().orElseThrow().actions().contains(ALL_IN)) allIn = true;
    }

    boolean menu() { return menu; }

    void openMenu() {
        if (shown == null || shown.self() < 0 || !shown.canClear() || shown.managementDialog()
                || shown.view().score().isPresent() || allIn || submitted()) return;
        if (amount != null) amount.endDrag();
        menu = true;
    }

    boolean back() {
        if (menu) menu = false;
        else if (allIn) allIn = false;
        else if (raise != null) {
            raise = null;
            amount = null;
        } else return false;
        return true;
    }

    boolean submitted() { return readySubmitted || HoldemClient.SUBMISSION.pending(shown); }

    Optional<HoldemRequest> ready(HoldemState live, long now) {
        if (!acceptsClick(now) || !matches(live) || menu || live.managementDialog() || live.paused()
                || live.ready().total() == 0 || live.ready().self() || live.token() == 0) return Optional.empty();
        readySubmitted = true;
        guardClick(now);
        return Optional.of(HoldemRequest.ready(live));
    }

    void guardClick(long now) { blockUntil = now + ScreenPresses.DOUBLE_CLICK_MS; }
    boolean acceptsClick(long now) {
        return !readySubmitted && now >= blockUntil && !HoldemClient.SUBMISSION.blocks(shown, now);
    }

    Optional<HoldemRequest> submit(HoldemState live, Action action, int target, long now) {
        if (menu || !acceptsClick(now) || !matches(live) || live.managementDialog() || live.token() == 0
                || live.decision().isEmpty()
                || allIn != (action == ALL_IN) || !live.decision().orElseThrow().accepts(action, target)) {
            return Optional.empty();
        }
        if (amount != null && target != amount.target()) return Optional.empty();
        if (!allIn && (raise != null || action == BET || action == RAISE) && action != raise) {
            return Optional.empty();
        }
        var request = HoldemRequest.bet(live, action, target);
        HoldemClient.SUBMISSION.begin(live, request, now);
        // 提交期间回到统一的操作行，拒绝后必须重新选金额、重新确认梭哈。
        raise = null;
        amount = null;
        allIn = false;
        guardClick(now);
        return Optional.of(request);
    }
}
