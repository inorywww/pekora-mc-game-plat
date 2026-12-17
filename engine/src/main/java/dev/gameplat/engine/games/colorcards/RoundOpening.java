package dev.gameplat.engine.games.colorcards;

import dev.gameplat.engine.games.colorcards.card.Card;
import dev.gameplat.engine.games.colorcards.card.CardKind;
import dev.gameplat.engine.games.colorcards.rules.DrawPenalty;
import dev.gameplat.engine.games.colorcards.rules.TableColors;

import java.util.Optional;
import java.util.UUID;
import java.util.function.LongSupplier;

/** 开局交给回合逻辑的初始状态，牌区和决策窗口由同一局继续使用。 */
record RoundOpening(CardZones zones, RoundDecisions decisions, int firstSeat,
                    TableColors colors, Optional<CardKind> pendingEffect) {
    private static final int HAND_SIZE = 7;

    DrawPenalty resolve(TurnOrder turns) {
        if (pendingEffect.isEmpty()) return DrawPenalty.NONE;
        // 首翻没有出牌者，反转不赠送行动，跳过和摸二直接作用于随机先手。
        DrawPenalty penalty = DrawPenalty.NONE;
        switch (pendingEffect.orElseThrow()) {
            case REVERSE -> turns.reverse();
            case SKIP -> turns.advance(false);
            case DRAW_TWO -> penalty = penalty.add(CardKind.DRAW_TWO);
            case CLEAR_COLOR -> { /* 只提供匹配条件，不移除任何手牌。 */ }
            default -> throw new IllegalStateException("Unexpected opening effect");
        }
        int seat = turns.current().seat();
        PenaltyResponse source = PenaltyResponse.next(false, penalty);
        boolean hasDefense = !source.candidates(zones.hand(seat), penalty, colors).isEmpty();
        decisions.open(seat, DecisionTimeout.forResponse(source, hasDefense));
        return penalty;
    }

    static RoundOpening deal(UUID roundId, RoundSeats seats, RoundRandom random) {
        return deal(roundId, seats, random, DecisionTimeout.MONOTONIC_MILLIS);
    }

    static RoundOpening deal(UUID roundId, RoundSeats seats, RoundRandom random, LongSupplier clockMillis) {
        CardZones zones = new CardZones(random);
        RoundDecisions decisions = new RoundDecisions(roundId, seats, zones, clockMillis);
        int first = random.firstSeat();
        int seat = first;
        for (int pass = 0; pass < HAND_SIZE; pass++) {
            do {
                zones.draw(seat, 1);
                seat = seats.nextClockwise(seat);
            } while (seat != first);
        }

        Card opening = zones.revealOpening();
        Optional<CardKind> pending = Optional.empty();
        if (opening.kind() == CardKind.NUMBER) {
            decisions.open(first);
        } else {
            // 功能首翻先交给专用规则，不能提前允许正常出牌。清空只作为匹配起点。
            pending = Optional.of(opening.kind());
        }
        return new RoundOpening(zones, decisions, first, TableColors.opening(opening), pending);
    }
}
