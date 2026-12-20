package dev.gameplat.engine.games.colorcards;

import dev.gameplat.engine.games.colorcards.card.CardColor;
import dev.gameplat.engine.games.colorcards.event.CardEffect;
import dev.gameplat.engine.games.colorcards.event.LightningEffect;

/** 只在进入新席位时判雷。读档迁移、自动摸牌与主动操作共用这里的推进顺序。 */
final class TurnProgression {
    private final RoundState state;

    TurnProgression(RoundState state) {
        this.state = state;
    }

    void applyPenalty(int seat) {
        drawPenalty(seat);
        advance(false);
    }

    private void drawPenalty(int seat) {
        // 一次完成跨牌堆补摸，余牌不足也免除剩余惩罚，不开启摸后选择。
        state.emit(new CardEffect.PenaltyAccepted(seat, state.penalty().amount()));
        state.drawCards(seat, state.penalty().amount(), DrawObserver.Cause.ORDINARY);
        state.clearPenalty();
    }

    void applyLightning(int seat) {
        drawLightning(seat);
        resumeTurn();
    }

    private void drawLightning(int seat) {
        // 罚摸完成后才让闪电进入可回收区，随后本席仍可能触发正常自动摸牌。
        state.emit(new LightningEffect.Accepted(seat, state.lightning.power()));
        state.drawCards(seat, state.lightning.power(), DrawObserver.Cause.LIGHTNING);
        state.lightning.expire();
    }

    void advance(boolean skipNext) {
        state.turns.advance(skipNext);
        checkLightning();
        resumeTurn();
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

    private boolean seekDecision() {
        // 被跳过的席位仍要先处理闪电。跨请求或读档后，从当前方向还原出牌席。
        if (state.turns.current().skipped() && state.response() == PenaltyResponse.NONE) {
            state.emit(new CardEffect.Skipped(state.turns.previousSeat(), state.turns.current().seat()));
        }
        return state.turns.seekDecision(() -> state.response() != PenaltyResponse.NONE,
                seat -> state.zones.canDraw() || state.hasPlay(seat), this::checkLightning);
    }

    // 当前席位已判定过闪电，仅为自动推进到的新席位判定。
    void resumeTurn() {
        while (seekDecision()) {
            int seat = state.turns.current().seat();
            var options = state.responseOptions();
            if (options.source() == PenaltyResponse.LIGHTNING && !options.hasDefense()) {
                // 闪电不消耗回合。留在本席，按罚摸后的手牌重新判断反制或执行跳过。
                drawLightning(seat);
                continue;
            }
            // 普通罚摸和自动摸牌均消耗本席回合，不创建中间令牌。
            if (options.source() == PenaltyResponse.ORDINARY && !options.hasDefense()) {
                drawPenalty(seat);
            } else if (options.source() != PenaltyResponse.NONE || state.hasPlay(seat)) {
                state.decisions.open(seat, DecisionTimeout.forResponse(options));
                return;
            } else {
                state.drawCards(seat, 1, DrawObserver.Cause.FORCED);
            }
            state.turns.advance(false);
            checkLightning();
        }
        state.declareStalemate();
    }
}
