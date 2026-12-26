package dev.gameplat.engine.games.doudizhu.round;

import dev.gameplat.engine.games.doudizhu.DoudizhuSeats;
import dev.gameplat.engine.games.doudizhu.cards.PokerCard;
import dev.gameplat.engine.games.doudizhu.cards.PokerDeal;
import dev.gameplat.engine.room.GameRoom.Member;
import org.junit.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static dev.gameplat.engine.games.doudizhu.round.Action.*;
import static org.junit.Assert.*;

public class PlayFlowTest {
    static final DoudizhuSeats SEATS = new DoudizhuSeats(List.of(
            new Member(new UUID(0, 1), 3, 0),
            new Member(new UUID(0, 2), 2, 1),
            new Member(new UUID(0, 3), 0, 2)));

    @Test
    public void restoredTimersKeepTheRemainingTimeEvenAtTheOldLimits() {
        var round = fixed("3", "4", "5");
        round.advance(15_000);
        var restored = DoudizhuRound.restore(SEATS, round.snapshot());
        phase(restored, Phase.LEAD, 45_000);
        play(restored, 0, "3");
        restored.advance(1_000);
        restored.advance(15_000);
        var follow = DoudizhuRound.restore(SEATS, restored.snapshot());
        phase(follow, Phase.FOLLOW, 25_000);
        follow.advance(24_999);
        phase(follow, Phase.FOLLOW, 1);
        follow.advance(1);
        phase(follow, Phase.FOLLOW, 40_000);
        assertEquals(Set.of(PLAY, PASS), follow.actions(2));
    }

    @Test
    public void rejectedSelectionsDoNotConsumeTimeAndAPasserCanFollowANewTarget() {
        var round = fixed("35", "36", "4");
        long first = round.window();
        round.advance(59_999);
        var three = select(round, 0, "3");
        assertFalse(round.act(0, first, PASS));
        assertFalse(round.act(0, first, PLAY));
        assertFalse(round.play(1, first, select(round, 1, "3")));
        assertFalse(round.play(0, first, select(round, 1, "3")));
        assertFalse(round.play(0, first, List.of(three.get(0), three.get(0))));
        assertFalse(round.play(0, first, select(round, 0, "35")));
        assertFalse(round.play(0, first, List.of()));
        assertTrue(round.played().isEmpty());
        phase(round, Phase.LEAD, 1);
        assertTrue(round.play(0, first, three));
        assertFalse(round.play(0, first, three));
        phase(round, Phase.PLAY_PAUSE, 1_000);
        round.advance(1_000);
        phase(round, Phase.FOLLOW, 40_000);
        assertFalse(round.play(1, round.window(), select(round, 1, "3")));
        assertTrue(round.act(1, round.window(), PASS));
        assertEquals(three, round.targetCards());
        phase(round, Phase.FOLLOW, 40_000);
        play(round, 2, "4");
        round.advance(1_000);
        assertFalse(round.play(0, first, select(round, 0, "5")));
        play(round, 0, "5");
        round.advance(1_000);
        play(round, 1, "6");
        assertEquals(1, round.leader().orElseThrow());
        assertEquals(Map.of(0, 2, 1, 1, 2, 1), round.playCounts());
    }

    @Test
    public void voluntaryAndTimedPassesCloseTheTrickWithoutAnotherWait() {
        var round = fixed("3", "4", "5");
        play(round, 0, "3");
        round.advance(1_000);
        assertTrue(round.act(1, round.window(), PASS));
        phase(round, Phase.FOLLOW, 40_000);
        round.advance(39_999);
        assertEquals(Set.of(PLAY, PASS), round.actions(2));
        round.advance(Long.MAX_VALUE);
        assertEquals(new DoudizhuRound.Move(2, List.of()), round.lastMove().orElseThrow());
        assertTrue(round.target().isEmpty());
        assertTrue(round.targetCards().isEmpty());
        phase(round, Phase.LEAD, 45_000);
        assertEquals(Set.of(PLAY), round.actions(0));
        assertEquals(Map.of(0, 1, 1, 0, 2, 0), round.playCounts());
    }

    @Test
    public void everyAutomaticPassWaitsThreeSecondsAfterThePlay() {
        var round = fixed("小", "", "大");
        play(round, 0, "小");
        phase(round, Phase.PLAY_PAUSE, 1_000);
        round.advance(1_000);
        phase(round, Phase.AUTO_PASS, 3_000);
        round.advance(2_999);
        assertEquals(0, round.lastMove().orElseThrow().seat());
        round.advance(1);
        assertEquals(new DoudizhuRound.Move(1, List.of()), round.lastMove().orElseThrow());
        phase(round, Phase.FOLLOW, 40_000);
        play(round, 2, "大");
        phase(round, Phase.PLAY_PAUSE, 1_000);
        round.advance(1_000);
        phase(round, Phase.AUTO_PASS, 3_000);
        round.advance(3_000);
        phase(round, Phase.AUTO_PASS, 3_000);
        assertEquals(new DoudizhuRound.Move(0, List.of()), round.lastMove().orElseThrow());
        round.advance(2_999);
        assertTrue(round.actions(2).isEmpty());
        round.advance(1);
        phase(round, Phase.LEAD, 45_000);
        assertEquals(Set.of(PLAY), round.actions(2));
        assertTrue(round.target().isEmpty());
    }

    @Test
    public void breakingAPairIsEnoughToKeepTheEntireFollowWindow() {
        var round = fixed("A小", "22", "22大");
        play(round, 0, "A");
        round.advance(1_000);
        phase(round, Phase.FOLLOW, 40_000);
        round.advance(39_999);
        play(round, 1, "2");
        phase(round, Phase.PLAY_PAUSE, 1_000);
        round.advance(1_000);
        phase(round, Phase.FOLLOW, 40_000);
        play(round, 2, "大");
    }

    @Test
    public void bombsCanBeOverbombedAndRocketImmediatelyWinsTheTrick() {
        var round = fixed("3333", "4444", "小大");
        play(round, 0, "3333");
        phase(round, Phase.PLAY_PAUSE, 2_000);
        round.advance(2_000);
        phase(round, Phase.FOLLOW, 40_000);
        play(round, 1, "4444");
        round.advance(2_000);
        phase(round, Phase.FOLLOW, 40_000);
        play(round, 2, "小大");
        phase(round, Phase.PLAY_PAUSE, 2_000);
        assertEquals(3, round.bombs());
        assertTrue(round.rocketPlayed());
        assertTrue(round.target().isEmpty());
        round.advance(2_000);
        phase(round, Phase.LEAD, 45_000);
        assertEquals(Set.of(PLAY), round.actions(2));
    }

    @Test
    public void fourWithTwoDoesNotCountAsABombEvenWithBothJokers() {
        var round = fixed("3333小大", "4444", "");
        play(round, 0, "3333小大");
        assertEquals(0, round.bombs());
        assertFalse(round.rocketPlayed());
        phase(round, Phase.PLAY_PAUSE, 1_000);
    }

    @Test
    public void firstAndLaterTimeoutsPreferFinishingThenSinglesThenSplitting() {
        var round = fixed("333444555666777888小大", "", "");
        var bottom = round.bottom();
        play(round, 0, "333444555666777888");
        round.advance(1_000);
        round.advance(3_000);
        round.advance(3_000);
        phase(round, Phase.LEAD, 45_000);
        round.advance(44_999);
        phase(round, Phase.LEAD, 1);
        round.advance(1);
        var result = finish(round);
        assertTrue(result.rocketPlayed());
        assertEquals(1, result.bombs());
        assertEquals(Settlement.Spring.SPRING, result.spring());
        assertEquals(Map.of(0, 8, 1, -4, 2, -4), result.points());
        assertEquals(bottom, round.bottom());
        assertTrue(round.played().containsAll(bottom));

        round = fixed("333344445555667789小大", "", "");
        var expected = select(round, 0, "8");
        round.advance(59_999);
        phase(round, Phase.LEAD, 1);
        round.advance(1);
        assertEquals(expected, round.played());
        assertTimeout("333344455小大", "4");
        assertTimeout("333344小大", "4");
        assertTimeout("33334444小大", "3");
        assertTimeout("33344455", "33344455");
    }

    @Test
    public void lastOrdinaryBombCountsBeforeCounterSpringAndNoOneResponds() {
        var round = fixed("7小", "83333444455556666", "大");
        play(round, 0, "7");
        round.advance(1_000);
        play(round, 1, "8");
        round.advance(1_000);
        for (int seat : List.of(2, 0)) {
            assertTrue(round.act(seat, round.window(), PASS));
        }
        for (var bomb : List.of("3333", "4444", "5555", "6666")) {
            phase(round, Phase.LEAD, 45_000);
            play(round, 1, bomb);
            if (round.phase() != Phase.FINISH) {
                round.advance(2_000);
                round.advance(3_000);
                round.advance(3_000);
            }
        }
        var result = finish(round);
        assertEquals(4, result.bombs());
        assertFalse(result.rocketPlayed());
        assertEquals(Map.of(0, 1, 1, 5, 2, 0), result.playCounts());
        assertEquals(Settlement.Spring.COUNTER_SPRING, result.spring());
        assertEquals(Map.of(0, -64, 1, 32, 2, 32), result.points());
    }

    private static Settlement finish(DoudizhuRound round) {
        phase(round, Phase.FINISH, 2_000);
        var result = round.settlement().orElseThrow();
        assertTrue(round.target().isEmpty());
        for (int seat : SEATS.counterclockwise()) assertTrue(round.actions(seat).isEmpty());
        round.advance(1_999);
        phase(round, Phase.FINISH, 1);
        round.advance(1);
        phase(round, Phase.SETTLED, 0);
        round.advance(Long.MAX_VALUE);
        assertSame(result, round.settlement().orElseThrow());
        return result;
    }

    private static void assertTimeout(String hand, String expected) {
        var cards = take(new ArrayList<>(PokerCard.deck()), hand);
        assertEquals(take(new ArrayList<>(cards), expected), PlayState.timeoutLead(cards));
    }

    private static void phase(DoudizhuRound round, Phase phase, long remaining) {
        assertEquals(phase, round.phase());
        assertEquals(remaining, round.remainingMillis());
    }

    static void play(DoudizhuRound round, int seat, String faces) {
        assertTrue(faces, round.play(seat, round.window(), select(round, seat, faces)));
    }

    private static List<PokerCard> select(DoudizhuRound round, int seat, String faces) {
        return take(new ArrayList<>(round.hand(seat)), faces);
    }

    private static List<PokerCard> take(List<PokerCard> pool, String faces) {
        var result = new ArrayList<PokerCard>();
        for (char face : faces.toCharArray()) {
            var card = pool.stream().filter(c -> "3456789TJQKA2小大".charAt(c.rank().ordinal()) == face)
                    .findFirst().orElseThrow(() -> new AssertionError("Missing " + face + " in " + pool));
            pool.remove(card);
            result.add(card);
        }
        return result;
    }

    // 先分配指定点数，再轮流补足三家，最后逆推完整牌序，走真实发牌、叫抢和亮底流程。
    static DoudizhuRound dealt(String landlord, String first, String second) {
        var pool = new ArrayList<>(PokerCard.deck());
        var hands = List.of(take(pool, landlord), take(pool, first), take(pool, second));
        while (!pool.isEmpty()) {
            for (int seat : SEATS.counterclockwise()) {
                if (hands.get(seat).size() < (seat == 0 ? 20 : 17)) hands.get(seat).add(pool.remove(0));
            }
        }
        var deck = new ArrayList<PokerCard>();
        for (int i = 0; i < 17; i++) {
            for (var hand : hands) deck.add(hand.get(i));
        }
        deck.addAll(hands.get(0).subList(17, 20));
        return new DoudizhuRound(SEATS, PokerDeal.fixed(deck, SEATS.counterclockwise()), 0, 83);
    }

    static DoudizhuRound fixed(String landlord, String first, String second) {
        var round = dealt(landlord, first, second);
        for (int seat : SEATS.counterclockwise()) {
            round.advance(Long.MAX_VALUE);
            assertTrue(round.act(seat, round.window(), seat == 0 ? CALL : DECLINE_ROB));
        }
        round.advance(Long.MAX_VALUE);
        for (int seat : SEATS.counterclockwise()) assertTrue(round.act(seat, round.window(), DECLINE_DOUBLE));
        round.advance(Long.MAX_VALUE);
        phase(round, Phase.LEAD, 60_000);
        return round;
    }
}
