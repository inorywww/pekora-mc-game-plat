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
        // 一次完成跨牌堆补摸，余牌不足也免除剩余惩罚，不开启摸后选择。
        state.emit(new CardEffect.PenaltyAccepted(seat, state.penalty().amount()));
        state.drawCards(seat, state.penalty().amount(), DrawObserver.Cause.ORDINARY);
        state.clearPenalty();
        advance(false);
    }

    void applyLightning(int seat) {
        // 罚摸完成后才让闪电进入可回收区，随后本席仍可能触发正常自动摸牌。
        state.emit(new LightningEffect.Accepted(seat, state.lightning.power()));
        state.drawCards(seat, state.lightning.power(), DrawObserver.Cause.LIGHTNING);
        state.lightning.expire();
        resumeTurn();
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

    // 当前席位已判定过闪电，仅为自动推进到的新席位判定。
    void resumeTurn() {
        // 被跳过的席位仍要先处理闪电。跨请求或读档后，从当前方向还原出牌席。
        if (state.turns.current().skipped() && state.response() == PenaltyResponse.NONE) {
            state.emit(new CardEffect.Skipped(state.turns.previousSeat(), state.turns.current().seat()));
        }
        // 自动摸牌算一次有效行动，重新计算僵局；连续多席用循环推进，避免递归。
        while (state.turns.seekDecision(() -> state.response() != PenaltyResponse.NONE,
                seat -> state.zones.canDraw() || state.hasPlay(seat), this::checkLightning)) {
            int seat = state.turns.current().seat();
            PenaltyResponse source = state.response();
            if (source != PenaltyResponse.NONE || state.hasPlay(seat)) {
                state.decisions.open(seat, state.responseTimeout());
                return;
            }
            state.drawCards(seat, 1, DrawObserver.Cause.FORCED);
            state.turns.advance(false);
            checkLightning();
        }
        state.declareStalemate();
    }
}
