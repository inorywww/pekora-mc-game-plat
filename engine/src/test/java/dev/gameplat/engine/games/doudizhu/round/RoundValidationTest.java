package dev.gameplat.engine.games.doudizhu.round;

import dev.gameplat.engine.games.doudizhu.DoudizhuSeats;
import dev.gameplat.engine.games.doudizhu.cards.PokerCard;
import dev.gameplat.engine.games.doudizhu.round.DoudizhuRound.Bid;
import dev.gameplat.engine.games.doudizhu.round.DoudizhuRound.Move;
import dev.gameplat.engine.games.doudizhu.round.RoundSnapshot.Turn;
import dev.gameplat.engine.room.GameRoom.Member;
import org.junit.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.junit.Assert.*;

public class RoundValidationTest {
    private static final DoudizhuSeats SEATS = new DoudizhuSeats(List.of(new Member(UUID.randomUUID(), 3, 0),
            new Member(UUID.randomUUID(), 1, 1), new Member(UUID.randomUUID(), 0, 2)));
    private static final PokerCard THREE = PokerCard.fromId("spades_3");
    private static final PokerCard FOUR = PokerCard.fromId("spades_4");
    private static final PokerCard OTHER_FOUR = PokerCard.fromId("hearts_4");

    @Test
    public void farmerCannotUseLandlordBottomOrMoreCardsThanPlayed() {
        var valid = follow(List.of(THREE), List.of(FOUR));
        var restored = DoudizhuRound.restore(SEATS, valid);
        assertEquals(List.of(FOUR), restored.targetCards());
        assertEquals(1, restored.leader().orElseThrow());
        var wrongBottom = new ArrayList<>(valid.bottom());
        wrongBottom.set(0, FOUR);
        invalid(copy(valid, wrongBottom, valid.played(), valid.turn().orElseThrow()));

        var pair = follow(List.of(THREE, PokerCard.fromId("hearts_3")), List.of(FOUR, OTHER_FOUR));
        assertEquals(2, DoudizhuRound.restore(SEATS, pair).targetCards().size());
        // 已出区与两手组合各自完整，伪造的农民余牌数却只允许他打过一张。
        invalid(snapshot(pair.played(), 3, 1, pair.turn().orElseThrow()));
    }

    @Test
    public void activeTargetMustMatchLastEffectivePlayEvenAfterAPass() {
        var target = new Move(0, List.of(FOUR));
        var pass = new Move(1, List.of());
        var turn = new Turn(2, 0, 0, false, Map.of(0, 2, 1, 0, 2, 0), target.cards(),
                Map.of(0, target, 1, pass), Optional.of(pass));
        var valid = snapshot(List.of(THREE, FOUR), 2, 0, turn);
        assertEquals(target.cards(), DoudizhuRound.restore(SEATS, valid).targetCards());
        invalid(copy(valid, valid.bottom(), List.of(FOUR, THREE), turn));
        var stale = new Turn(2, 0, 0, false, turn.playCounts(), List.of(THREE), turn.moves(), turn.lastMove());
        invalid(copy(valid, valid.bottom(), valid.played(), stale));
        invalid(follow(List.of(FOUR), List.of(THREE)));
    }

    @Test
    public void cannotClaimAnExtraBombThatOnlyFailsWhenTheLastFourArePlayed() {
        // 已出六组同点四张，地主用 16 张出了六手，农民用八张出了一手。
        // 若误计六炸，地主剩余四张 9 再炸即超出结算可接受的五加一炸。
        var turn = new Turn(0, 0, 6, false, Map.of(0, 6, 1, 1, 2, 0), List.of(), Map.of(),
                Optional.of(new Move(2, List.of())));
        var bad = snapshot(PokerCard.deck().subList(0, 24), 16, 8, turn);
        assertEquals(1, bad.hands().get(0).stream().map(PokerCard::rank).distinct().count());
        assertThrows(IllegalArgumentException.class, () -> Settlement.calculate(0, 0, 1,
                Map.of(0, false, 1, false, 2, false), 7, false, Map.of(0, 7, 1, 1, 2, 0)));
        invalid(bad);
    }

    @Test
    public void visibleBombCannotDisappearFromTheMultiplier() {
        var bomb = new Move(0, PokerCard.deck().subList(0, 4));
        var turn = new Turn(1, 0, 1, false, Map.of(0, 1, 1, 0, 2, 0), bomb.cards(),
                Map.of(0, bomb), Optional.of(bomb));
        var valid = snapshot(bomb.cards(), 4, 0, turn);
        assertEquals(1, DoudizhuRound.restore(SEATS, valid).bombs());
        var missing = new Turn(1, 0, 0, false, turn.playCounts(), bomb.cards(), turn.moves(), turn.lastMove());
        invalid(copy(valid, valid.bottom(), valid.played(), missing));
    }

    private static RoundSnapshot follow(List<PokerCard> first, List<PokerCard> second) {
        var played = new ArrayList<>(first);
        played.addAll(second);
        var response = new Move(1, second);
        var turn = new Turn(2, 1, 0, false, Map.of(0, 1, 1, 1, 2, 0), second,
                Map.of(0, new Move(0, first), 1, response), Optional.of(response));
        return snapshot(played, first.size(), second.size(), turn);
    }

    private static RoundSnapshot snapshot(List<PokerCard> played, int landlordUsed, int farmerUsed, Turn turn) {
        var remaining = new ArrayList<>(PokerCard.deck());
        remaining.removeAll(played);
        int first = 20 - landlordUsed, second = first + 17 - farmerUsed;
        var hands = Map.of(0, sorted(remaining.subList(0, first)), 1, sorted(remaining.subList(first, second)),
                2, sorted(remaining.subList(second, remaining.size())));
        return new RoundSnapshot(0, 15, 1, 1, turn.targetCards().isEmpty() ? Phase.LEAD : Phase.FOLLOW, 100,
                List.of(new Bid(0, Action.CALL), new Bid(1, Action.DECLINE_ROB), new Bid(2, Action.DECLINE_ROB)),
                Map.of(), hands, hands.get(0).subList(0, 3), played, Optional.of(turn));
    }

    private static List<PokerCard> sorted(List<PokerCard> cards) {
        return cards.stream().sorted(PokerCard.HAND_ORDER).toList();
    }

    private static RoundSnapshot copy(RoundSnapshot base, List<PokerCard> bottom, List<PokerCard> played, Turn turn) {
        return new RoundSnapshot(base.openingSeat(), base.redealSeed(), base.forcedSeat(), base.dealNumber(),
                base.phase(), base.remainingMillis(), base.bids(), base.choices(), base.hands(), bottom, played,
                Optional.of(turn));
    }

    private static void invalid(RoundSnapshot saved) {
        assertThrows(IllegalArgumentException.class, () -> DoudizhuRound.restore(SEATS, saved));
    }
}
