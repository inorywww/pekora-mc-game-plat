package dev.gameplat.engine.games.colorcards;

import dev.gameplat.engine.games.colorcards.card.Card;
import dev.gameplat.engine.games.colorcards.card.CardKind;
import dev.gameplat.engine.games.colorcards.rules.ColorCards;
import dev.gameplat.engine.games.colorcards.rules.DrawPenalty;
import dev.gameplat.engine.games.colorcards.rules.TableColors;

import java.util.UUID;
import java.util.function.LongSupplier;

/** 开局交给回合逻辑的初始状态，牌区和决策窗口由同一局继续使用。 */
record RoundOpening(CardZones zones, RoundDecisions decisions, int firstSeat,
                    TableColors colors) {
    static final int HAND_SIZE = ColorCards.OPENING_HAND_SIZE;

    static DrawPenalty resolve(CardKind kind, TurnOrder turns) {
        // 首翻没有出牌者，反转不赠送行动，跳过和摸二直接作用于随机先手。
        DrawPenalty penalty = DrawPenalty.NONE;
        switch (kind) {
            case REVERSE -> turns.reverse();
            case SKIP -> turns.advance(false);
            case DRAW_TWO -> penalty = penalty.add(CardKind.DRAW_TWO);
            case NUMBER, CLEAR_COLOR -> { /* 只提供匹配条件，不移除任何手牌。 */ }
            default -> throw new IllegalStateException("Unexpected opening effect");
        }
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
        return new RoundOpening(zones, decisions, first, TableColors.opening(opening));
    }
}
