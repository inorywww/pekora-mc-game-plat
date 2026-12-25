package dev.gameplat.engine.games.colorcards;

import dev.gameplat.engine.games.colorcards.ColorCardsRound.Result;
import dev.gameplat.engine.games.colorcards.card.Card;
import dev.gameplat.engine.games.colorcards.card.CardColor;
import dev.gameplat.engine.games.colorcards.card.CardKind;
import dev.gameplat.engine.games.colorcards.event.CardEffect;
import dev.gameplat.engine.games.colorcards.event.CardEffect.ShieldUse;
import dev.gameplat.engine.games.colorcards.event.PublicAction;

import java.util.List;

/** 只处理已通过决策校验的出牌。胜负和报单依据整次移牌后的手牌数判断。 */
final class RoundEffects {
    private final RoundState state;
    private final TurnProgression flow;

    RoundEffects(RoundState state, TurnProgression flow) {
        this.state = state;
        this.flow = flow;
    }

    Result play(int seat, List<Card> cards) {
        int before = state.zones.handSize(seat);
        state.zones.beginPlay(seat, cards);
        // 只投影已通过校验的提交序列。清空附带的数字牌从未公开，不能从弃牌区反推。
        for (Card card : cards) state.emit(PublicAction.Played.fromRevealed(seat, card));
        Card last = cards.get(cards.size() - 1);
        if (state.lightning.hit()) {
            // 防御闪电不替换桌面顶牌，也不影响同回合的普通惩罚。
            state.zones.discard(last);
            state.lightning.expire();
            Result result = finishHandChange(seat, before);
            if (result != Result.WON) {
                state.emit(new CardEffect.Shielded(seat, ShieldUse.LIGHTNING));
                flow.afterShield();
            }
            return result;
        }
        // 非收尾的闪电仍在结算区，后续放到场上，不能同时成为弃牌堆顶。
        if (last.kind() != CardKind.LIGHTNING || before == cards.size()) {
            cards.forEach(state.zones::settleOnTop);
        }
        if (last.color() != CardColor.NONE || last.kind() == CardKind.SHIELD) {
            state.applyFace(last);
        }
        // 清空和附带弃牌只算一次操作，避免中途报单后又立即获胜。
        if (last.kind() == CardKind.CLEAR_COLOR) {
            state.zones.discardNumbers(seat, last.color());
            state.emit(new PublicAction.Cleared(seat, before - state.zones.handSize(seat)));
        }

        // 必须先判断整手出完，最后一张万能牌无需选色，攻击也不再传给下家。
        Result result = finishHandChange(seat, before);
        if (result == Result.WON) {
            // 只有刚盖顶的万能牌未选色。用护盾挡闪电获胜走上方分支，保留原顶牌的指定色。
            if (last.kind() == CardKind.WILD || last.kind() == CardKind.WILD_DRAW_FOUR) {
                state.clearUnchosenColor();
            }
            return result;
        }
        int flight = TurnPacing.PLAY + TurnPacing.INTERVAL * (cards.size() - 1);
        if (last.kind() == CardKind.CLEAR_COLOR) flight += TurnPacing.clearLead(before - state.zones.handSize(seat));
        return resolvePlay(seat, last, result, flight);
    }

    private Result resolvePlay(int seat, Card last, Result result, int flight) {
        switch (last.kind()) {
            case REVERSE -> {
                state.turns.reverse();
                state.emit(new CardEffect.Reversed(seat, state.turns.nextSeat(), state.turns.clockwise(), state.penalty().active()));
                // 防御反转只改变方向并传回惩罚，双人奖励仅限主动出牌。
                if (!state.penalty().active() && state.turns.grantBonus() && state.hasPlay(seat)) {
                    state.decisions.open(seat, DecisionTimeout.BONUS);
                    state.emit(new CardEffect.BonusGranted(seat));
                } else if (state.penalty().active()) {
                    sendPenalty(last.kind());
                } else flow.advance(false, flight);
            }
            case DRAW_TWO -> startAttack(last.kind());
            // 防御跳过消耗自己的回合，不能再越过下一位响应者。
            case SKIP -> {
                if (state.penalty().active()) sendPenalty(last.kind());
                else flow.advance(true, flight);
            }
            case SHIELD -> {
                state.emit(new CardEffect.Shielded(seat, state.penalty().active() ? ShieldUse.ORDINARY : ShieldUse.ACTIVE));
                boolean defended = state.penalty().active();
                state.clearPenalty();
                if (defended) flow.finishSeat(TurnPacing.SHIELD.after(flight));
                else flow.advance(false, flight);
            }
            case NUMBER, CLEAR_COLOR -> flow.advance(false, flight);
            case LIGHTNING -> {
                state.placeLightning(last);
                flow.advance(false, flight);
            }
            case WILD, WILD_DRAW_FOUR -> {
                state.awaitColor(seat, last);
                return result == Result.ANNOUNCE_ONE ? result : Result.EFFECT_PENDING;
            }
        }
        return (state.lightning.hit() || state.penalty().active()) && result != Result.ANNOUNCE_ONE ? Result.EFFECT_PENDING : result;
    }

    Result applyColor(CardColor choice) {
        CardKind kind = state.chooseColor(choice);
        // 选色前仍是出牌者的决策，选定后才向下家交付整笔攻击。
        if (kind == CardKind.WILD_DRAW_FOUR) {
            startAttack(kind);
            return state.response() == PenaltyResponse.NONE ? Result.PLAYED : Result.EFFECT_PENDING;
        }
        flow.advance(false, 400);
        return Result.PLAYED;
    }

    private void startAttack(CardKind kind) {
        state.addPenalty(kind);
        sendPenalty(kind);
    }

    private void sendPenalty(CardKind via) {
        state.emit(new CardEffect.PenaltySent(state.turns.current().seat(), state.turns.nextSeat(), via, state.penalty().amount()));
        flow.advance(false, via == CardKind.WILD_DRAW_FOUR ? 400 : TurnPacing.PLAY);
    }

    private Result finishHandChange(int seat, int before) {
        int remaining = state.zones.handSize(seat);
        if (remaining == 0) {
            state.declareWinner(seat);
            return Result.WON;
        }
        if (before >= 2 && remaining == 1) {
            state.emit(new PublicAction.AnnouncedOne(seat));
            return Result.ANNOUNCE_ONE;
        }
        return Result.PLAYED;
    }
}
