package dev.gameplat.engine.games.colorcards;

import dev.gameplat.engine.games.colorcards.TurnPacing.Hold;
import dev.gameplat.engine.games.colorcards.card.CardColor;
import dev.gameplat.engine.games.colorcards.event.CardEffect;
import dev.gameplat.engine.games.colorcards.event.LightningEffect;

/** 只在进入新席位时判雷。读档迁移、自动摸牌与主动操作共用这里的推进顺序。 */
final class TurnProgression {
    private final RoundState state;

    TurnProgression(RoundState state) {
        this.state = state;
    }

    void afterBlocked(int count) {
        if (state.turns.allBlocked(count)) state.declareStalemate();
        else enterSeat(false, count, 0);
    }

    void applyPenalty(int seat, boolean manual, int lead, Hold prior) {
        int amount = state.penalty().amount();
        state.emit(new CardEffect.PenaltyAccepted(seat, amount));
        int flight = drawFlight(seat, amount, DrawObserver.Cause.ORDINARY);
        state.clearPenalty();
        finishSeat(prior.then(TurnPacing.penalty(amount, manual, flight)).after(lead));
    }

    private int drawFlight(int seat, int amount, DrawObserver.Cause cause) {
        int stock = state.zones.stockSize();
        int received = state.drawCards(seat, amount, cause);
        return TurnPacing.flight(stock, received);
    }

    void applyLightning(int seat) {
        resumeTurn(0, 0, drawLightning(seat));
    }

    private Hold drawLightning(int seat) {
        state.emit(new LightningEffect.Accepted(seat, state.lightning.power()));
        int flight = drawFlight(seat, state.lightning.power(), DrawObserver.Cause.LIGHTNING);
        // 摸完再回收汽水，避免本次罚摸抽回正在生效的牌。
        state.lightning.expire();
        return new Hold(800 + flight, false);
    }

    void afterShield() {
        resumeTurn(0, TurnPacing.PLAY, TurnPacing.SHIELD);
    }

    void finishSeat(int millis) {
        state.decisions.transition(state.turns.current().seat(), DecisionTimeout.ADVANCE, millis, 0);
    }

    void advance(boolean skipNext) {
        advance(skipNext, 0);
    }

    void advance(boolean skipNext, int lead) {
        enterSeat(skipNext, 0, lead);
    }

    private void enterSeat(boolean skipNext, int blocked, int lead) {
        state.turns.advance(skipNext);
        checkLightning();
        Hold check = TurnPacing.NONE;
        if (state.lightning.power() > 0) {
            check = state.lightning.hit() ? TurnPacing.SODA_CHECK : TurnPacing.SODA_MISS;
        }
        resumeTurn(blocked, lead, check);
    }

    private void checkLightning() {
        if (state.lightning.power() == 0) return;
        int seat = state.turns.current().seat();
        // 已按最新方向进入本席，此时才能确定来源。奖励出牌和选色期间不传递。
        state.emit(new LightningEffect.Passed(state.turns.previousSeat(), seat, state.turns.clockwise(), state.lightning.power()));
        CardColor target = state.colors().lightning();
        CardColor rolled = state.lightning.check(target);
        state.emit(new LightningEffect.Checked(seat, target, rolled, state.lightning.power()));
    }

    void resumeTurn() {
        resumeTurn(0, 0, TurnPacing.NONE);
    }

    // 同席只设一次过渡，已处理的判定和罚摸不在到期时重放。
    private void resumeTurn(int blocked, int lead, Hold hold) {
        int seat = state.turns.current().seat();
        var options = state.responseOptions();
        if (options.source() == PenaltyResponse.LIGHTNING && !options.hasDefense()) {
            hold = hold.then(drawLightning(seat));
            options = state.responseOptions();
            blocked = 0;
        }
        if (options.source() == PenaltyResponse.ORDINARY && !options.hasDefense()) {
            applyPenalty(seat, false, lead, hold);
        } else if (options.source() != PenaltyResponse.NONE) {
            // 新摸到的反制牌立即可用，不能被尚未播完的动画扣掉时限。
            state.decisions.open(seat, DecisionTimeout.forResponse(options));
        } else if (state.turns.current().skipped()) {
            state.emit(new CardEffect.Skipped(state.turns.previousSeat(), seat));
            finishSeat(hold.then(TurnPacing.SKIP).after(lead));
        } else if (state.hasPlay(seat)) {
            if (hold.millis() == 0) state.decisions.open(seat);
            else state.decisions.transition(seat, DecisionTimeout.RESUME_TURN, hold.after(lead), 0);
        } else if (state.zones.canDraw()) {
            int flight = drawFlight(seat, 1, DrawObserver.Cause.FORCED);
            finishSeat(hold.then(TurnPacing.autoDraw(flight)).after(lead));
        } else {
            state.decisions.transition(seat, DecisionTimeout.BLOCKED,
                    hold.then(TurnPacing.AUTO_DRAW).after(lead), state.turns.blockedCount(blocked, false));
        }
    }
}
