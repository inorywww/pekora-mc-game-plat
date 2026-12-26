package dev.gameplat.engine.games.colorcards;

import dev.gameplat.engine.games.colorcards.card.Card;
import dev.gameplat.engine.games.colorcards.card.CardColor;
import dev.gameplat.engine.games.colorcards.card.StandardDeck;
import dev.gameplat.engine.room.GameRoom.Member;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.function.LongSupplier;

final class RoundFixture {
    private RoundFixture() {}

    static final Member A = new Member(new UUID(0, 1), 0, 2);
    static final Member B = new Member(new UUID(0, 2), 1, 0);
    static final Member C = new Member(new UUID(0, 3), 3, 1);
    static final Member D = new Member(new UUID(0, 4), 2, 3);

    static ColorCardsRound.Result play(ColorCardsRound round, Member actor, String... ids) {
        return round.play(actor.playerId(), round.current().orElseThrow(), List.of(ids));
    }

    // 按实际发牌顺序指定前几张，自动补足起手牌，避免手动维护整副牌序。
    static ColorCardsRound start(List<Member> members, List<String> prefix, String... draws) {
        return withOpening(members, prefix, "red/9/1", draws);
    }

    static ColorCardsRound withOpening(List<Member> members, List<String> prefix, String opening, String... draws) {
        return scripted(members, prefix, opening, List.of(), draws);
    }

    static ColorCardsRound scripted(List<Member> members, List<String> prefix, String opening,
                                    List<CardColor> strikes, String... draws) {
        return timed(DecisionTimeout.MONOTONIC_MILLIS, members, prefix, opening, strikes, draws);
    }

    // 已进入回合的规则测试统一走真实准备流程，保留调用方时钟的原点。
    static ColorCardsRound prepared(UUID id, RoundSeats seats, RoundRandom random, LongSupplier clock) {
        long[] offset = {-DecisionTimeout.PREPARING.millis};
        var round = new ColorCardsRound(id, seats, random, () -> clock.getAsLong() + offset[0]);
        offset[0] = 0;
        if (!round.tick()) throw new AssertionError("Preparation did not finish");
        return round;
    }

    static ColorCardsRound timed(LongSupplier clock, List<Member> members, List<String> prefix,
                                 String opening, List<CardColor> strikes, String... draws) {
        return timed(StandardDeck.CURRENT, clock, members, prefix, opening, strikes, draws);
    }

    static ColorCardsRound timed(StandardDeck deck, LongSupplier clock, List<Member> members,
                                 List<String> prefix, String opening, List<CardColor> strikes, String... draws) {
        var seats = new RoundSeats(members);
        List<String> rest = new ArrayList<>(deck.contents().stream().map(Card::id).toList());
        var order = new ArrayList<>(prefix);
        rest.removeAll(prefix);
        rest.removeAll(List.of(draws));
        rest.remove(opening);
        while (order.size() < members.size() * 7) order.add(rest.remove(0));
        order.add(opening);
        order.addAll(List.of(draws));
        order.addAll(rest);
        var random = RoundRandom.scripted(42, seats.clockwise(), order, A.seatId(), strikes, deck);
        return prepared(new UUID(1, 1), seats, random, clock);
    }

    // 规则断言需要观察连续事件的最终结果时，逐个走过真实过渡，不跳过 tick。
    static final class Time implements LongSupplier {
        long now;

        public long getAsLong() {
            return now;
        }

        ColorCardsRound start(List<Member> members, List<String> prefix, String... draws) {
            return scripted(members, prefix, "red/9/1", List.of(), draws);
        }

        ColorCardsRound scripted(List<Member> members, List<String> prefix, String opening,
                                 List<CardColor> strikes, String... draws) {
            return timed(this, members, prefix, opening, strikes, draws);
        }

        ColorCardsRound withOpening(List<Member> members, List<String> prefix, String opening, String... draws) {
            return scripted(members, prefix, opening, List.of(), draws);
        }

        ColorCardsRound.Result play(ColorCardsRound round, Member actor, String... ids) {
            var result = RoundFixture.play(round, actor, ids);
            finish(round);
            return result;
        }

        void finish(ColorCardsRound round) {
            int count = 0;
            while (round.transitioning() || round.automatic()) {
                if (++count > 256 || round.paused()) throw new AssertionError("Transition did not finish");
                now += round.remainingMillis();
                if (!round.tick()) throw new AssertionError("Transition did not advance");
                round.verifyOwnership();
            }
        }
    }
}
