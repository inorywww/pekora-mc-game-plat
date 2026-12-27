package dev.gameplat.engine.games.colorcards;

import dev.gameplat.engine.CardTiming;
import dev.gameplat.engine.games.colorcards.card.CardColor;
import dev.gameplat.engine.games.colorcards.card.StandardDeck;
import dev.gameplat.engine.games.colorcards.event.CardEffect;
import dev.gameplat.engine.games.colorcards.event.LightningEffect;
import dev.gameplat.engine.games.colorcards.rules.Wheel;
import dev.gameplat.engine.games.colorcards.save.ColorCardsSave.PendingWheel;

/** 进入新席位时才判汽水。公开效果结束后续接原席，不重放已发生的事件。 */
final class TurnProgression {
    private final RoundState state;

    TurnProgression(RoundState state) {
        this.state = state;
    }

    void afterBlocked(int count) {
        if (state.turns.allBlocked(count)) state.declareStalemate();
        else enterSeat(false, count);
    }

    void passEmpty(int seat) {
        state.emit(new CardEffect.TurnPassed(seat, false));
        afterBlocked(state.turns.blockedCount(state.decisions.blocked(), false));
    }

    void passBonus(int seat) {
        state.emit(new CardEffect.TurnPassed(seat, true));
        advance(false);
    }

    void draw(int seat, DrawObserver.Cause cause) {
        state.drawCards(seat, 1, cause);
        // 单张摸牌与放弃只在客户端展示，不阻塞下一席操作。
        advance(false);
    }

    void applyPenalty(int seat) {
        int amount = state.penalty().amount();
        state.emit(new CardEffect.PenaltyAccepted(seat, amount));
        state.drawCards(seat, amount, DrawObserver.Cause.ORDINARY);
        state.clearPenalty();
        finishSeat();
    }

    void applyLightning(int seat) {
        drawLightning(seat);
        afterEffect(0);
    }

    private void drawLightning(int seat) {
        state.emit(new LightningEffect.Accepted(seat, state.lightning.power()));
        state.drawCards(seat, state.lightning.power(), DrawObserver.Cause.LIGHTNING);
        // 摸完再回收汽水，避免本次罚摸抽回正在生效的牌。
        state.lightning.expire();
    }

    void finishSeat() {
        state.decisions.transition(state.turns.current().seat(), DecisionTimeout.ADVANCE, CardTiming.EFFECT_MS, 0);
    }

    void advance(boolean skipNext) {
        enterSeat(skipNext, 0);
    }

    private void enterSeat(boolean skipNext, int blocked) {
        state.turns.advance(skipNext);
        if (state.lightning.power() == 0) {
            resumeTurn(blocked);
            return;
        }
        passLightning();
        checkLightning();
        // 直接命中后瓶子已回到弃牌区，即使本次一张都没摸到，也能打破连续空过。
        afterEffect(state.lightning.power() == 0 ? 0 : blocked);
    }

    private void passLightning() {
        state.emit(new LightningEffect.Passed(state.turns.previousSeat(), state.turns.current().seat(),
                state.turns.clockwise(), state.lightning.power()));
    }

    private CardColor checkLightning() {
        int seat = state.turns.current().seat();
        CardColor target = state.colors().lightning();
        CardColor rolled = state.lightning.check(target);
        state.emit(new LightningEffect.Checked(seat, target, rolled, state.lightning.power()));
        // 转盘版先把汽水罚牌发到手中。普通惩罚的反制候选要包括这些新牌。
        if (state.zones.deck == StandardDeck.WHEEL && state.lightning.hit()) drawLightning(seat);
        return rolled;
    }

    void startWheel() {
        int target = state.turns.nextSeat();
        state.wheel = new PendingWheel(target, state.random.nextWheelSector(), CardColor.NONE, state.lightning.power());
        state.emit(new CardEffect.WheelStarted(state.turns.current().seat(), target));
        waitFor(DecisionTimeout.WHEEL_SPIN);
    }

    void brakeWheel() {
        // 同步最后一秒的减速轨迹。沿用已抽定的格号，不提前改变牌区或推进闪电。
        waitFor(DecisionTimeout.WHEEL_BRAKE);
    }

    void stopWheel() {
        var wheel = state.wheel;
        state.emit(new CardEffect.WheelStopped(wheel.target(), wheel.sector()));
        int amount = Wheel.amount(wheel.sector());
        if (amount > 0) state.drawCards(wheel.target(), amount, DrawObserver.Cause.WHEEL);
        waitFor(DecisionTimeout.WHEEL_DEAL);
    }

    void afterWheelDraw() {
        // 第一批落地后才把回合交给下家，避免提早移动汽水或触发判色。
        state.turns.advance(false);
        if (state.wheel.power() == 0) {
            finishWheel();
        } else {
            passLightning();
            waitFor(DecisionTimeout.WHEEL_PASS);
        }
    }

    void resolveWheelSoda() {
        var wheel = state.wheel;
        CardColor rolled = checkLightning();
        state.wheel = new PendingWheel(wheel.target(), wheel.sector(), rolled, wheel.power());
        waitFor(DecisionTimeout.WHEEL_SODA);
    }

    void finishWheel() {
        state.wheel = null;
        resumeTurn(0);
    }

    private void waitFor(DecisionTimeout phase) {
        state.decisions.transition(state.turns.current().seat(), phase, Math.toIntExact(phase.millis), 0);
    }

    // 汽水未中、已接受或已抵消时，可与公开的跳过合并。涉及手牌的下一次响应独立开窗。
    void afterEffect(int blocked) {
        if (state.turns.current().skipped() && state.response() == PenaltyResponse.NONE) {
            skip();
        } else {
            state.decisions.transition(state.turns.current().seat(), DecisionTimeout.AFTER_EFFECT,
                    CardTiming.EFFECT_MS, blocked);
        }
    }

    private void skip() {
        int seat = state.turns.current().seat();
        state.emit(new CardEffect.Skipped(state.turns.previousSeat(), seat));
        state.decisions.open(seat, DecisionTimeout.AUTO_SKIP);
    }

    void resumeTurn(int blocked) {
        int seat = state.turns.current().seat();
        var options = state.responseOptions();
        if (options.source() != PenaltyResponse.NONE) {
            state.decisions.open(seat, DecisionTimeout.forResponse(options));
        } else if (state.turns.current().skipped()) {
            skip();
        } else if (state.hasPlay(seat)) {
            state.decisions.open(seat);
        } else {
            // 不提前摸牌或增加空过计数，等待本人确认或这个席位的自动期限。
            state.decisions.openForcedTurn(seat, state.zones.canDraw() ? 0 : blocked);
        }
    }
}
