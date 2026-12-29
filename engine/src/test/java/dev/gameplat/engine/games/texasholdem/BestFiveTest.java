package dev.gameplat.engine.games.texasholdem;

import org.junit.Test;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Random;

import static dev.gameplat.engine.games.texasholdem.BestFive.Category.*;
import static org.junit.Assert.*;

public class BestFiveTest {
    private static final String RANKS = "23456789TJQKA";

    @Test
    public void allNineCategoriesCompareInOrder() {
        var ordered = List.of(
                hand(HIGH_CARD, "As Kd Jh 8c 6d 4c 2s", "AKJ86"),
                hand(ONE_PAIR, "2s 2d Jh 8c 6d 4c 3s", "22J86"),
                hand(TWO_PAIR, "2s 2d 3h 3c 6d 4c As", "3322A"),
                hand(THREE_OF_A_KIND, "2s 2d 2h 8c 6d 4c As", "222A8"),
                hand(STRAIGHT, "7s 6d 5h 4c 3d 3c As", "76543"),
                hand(FLUSH, "2s 3s 9s 8s 5s 7s Ad", "98753"),
                hand(FULL_HOUSE, "2s 2d 2h 8c 8d 4c As", "22288"),
                hand(FOUR_OF_A_KIND, "2s 2d 2h 2c 8d 8c As", "2222A"),
                hand(STRAIGHT_FLUSH, "As Ks Qs Js Ts 9s 8s", "AKQJT"));
        for (int i = 1; i < ordered.size(); i++) {
            assertTrue(ordered.get(i).compareTo(ordered.get(i - 1)) > 0);
            assertTrue(ordered.get(i - 1).compareTo(ordered.get(i)) < 0);
        }
    }

    @Test
    public void straightsUseAceOnlyAtAnEndpointAndSkipDuplicates() {
        var wheel = hand(STRAIGHT, "Ac 2d 3s 4h 5c 5d Kh", "5432A");
        assertTrue(hand(STRAIGHT, "Ac 2d 3d 4h 5s 5h 6s", "65432").compareTo(wheel) > 0);
        hand(STRAIGHT_FLUSH, "Ah 2h 3h 4h 5h Ks Qh", "5432A");
        hand(HIGH_CARD, "Kc Ad 2h 3s 4d 9s 8h", "AK984");
        hand(FLUSH, "Ah Kh Qh 5h 4h Js Td", "AKQ54");
    }

    @Test
    public void twoTriplesAndThreePairsChooseTheBestRemainingRanks() {
        hand(FULL_HOUSE, "7c 7s 7h Jd Jh Js Ac", "JJJ77");
        hand(FULL_HOUSE, "7c 7s 7h Jd Jh As Ac", "777AA");
        hand(TWO_PAIR, "7c 7s 8h 8d Ah As Kc", "AA88K");
        hand(TWO_PAIR, "7c 7s 8h 8d Ah As 2c", "AA887");
        hand(FOUR_OF_A_KIND, "7c 7s 7h 7d Ah As Ac", "7777A");
    }

    @Test
    public void kickersMatterOnlyWithinTheSelectedFive() {
        var pair = hand(ONE_PAIR, "7c 7s Ah Kd Th 5s 4c", "77AKT");
        var weaker = hand(ONE_PAIR, "7c 7s Ah Kd 9h 6s 5c", "77AK9");
        assertTrue(pair.compareTo(weaker) > 0);
        var tie = hand(ONE_PAIR, "7d 7h As Kc Td 3s 2c", "77AKT");
        assertEquals(0, pair.compareTo(tie));
        assertNotEquals(pair, tie);
        var flush = hand(FLUSH, "As Ks Js 8s 6s 5s 2s", "AKJ86");
        assertTrue(flush.compareTo(hand(FLUSH, "Ac Kc Jc 8c 5c 4c 2c", "AKJ85")) > 0);
    }

    @Test
    public void boardCanPlayAloneOrWithEitherNumberOfHoleCards() {
        for (var sample : List.of("Ac Kd Qh Js Tc 8c 2d", "Ac Kd Qh Js 2c Ts 8d", "Ac Kd Qh 8c 2d Ts Jd")) {
            var seven = cards(sample);
            var chosen = BestFive.evaluate(seven);
            assertEquals(STRAIGHT, chosen.category());
            var expected = seven.stream().filter(c -> c.rank().ordinal() >= HoldemCard.Rank.TEN.ordinal()).toList();
            assertEquals(new HashSet<>(expected), new HashSet<>(chosen.cards()));
        }
        var boardFirst = cards("Ac Kd Qh Js Tc Ts 2d");
        assertEquals(boardFirst.subList(0, 5), BestFive.evaluate(boardFirst).cards());
    }

    @Test
    public void rejectsBadInputAndNeverRetainsMutableLists() {
        var seven = cards("Ac Kd Qh Js Tc 8c 2d");
        var expected = List.copyOf(seven.subList(0, 5));
        var value = BestFive.evaluate(seven);
        assertThrows(IllegalArgumentException.class, () -> BestFive.evaluate(null));
        assertThrows(IllegalArgumentException.class, () -> BestFive.evaluate(seven.subList(0, 6)));
        assertThrows(IllegalArgumentException.class, () -> BestFive.evaluate(HoldemCard.deck().subList(0, 8)));
        seven.set(0, seven.get(1));
        assertThrows(IllegalArgumentException.class, () -> BestFive.evaluate(seven));
        seven.set(0, null);
        assertThrows(IllegalArgumentException.class, () -> BestFive.evaluate(seven));
        assertEquals(expected, value.cards());
        assertThrows(UnsupportedOperationException.class, value.cards()::clear);
    }

    @Test
    public void visibleHandsUseOnlyFlopAndTurnCards() {
        var deck = new ArrayList<>(HoldemCard.deck());
        var random = new Random(11320);
        for (int i = 0; i < 500; i++) {
            Collections.shuffle(deck, random);
            var six = deck.subList(0, 6);
            int best = 0;
            for (int omit = 0; omit < 6; omit++) {
                var five = new ArrayList<>(six);
                five.remove(omit);
                int score = FiveCardOracle.score(five);
                assertEquals(score / 1_000_000, BestFive.evaluateVisible(five).category().ordinal());
                best = Math.max(best, score);
            }
            assertEquals(best, FiveCardOracle.score(BestFive.evaluateVisible(six).cards()));
        }
        assertThrows(IllegalArgumentException.class, () -> BestFive.evaluateVisible(deck.subList(0, 4)));
    }

    @Test
    public void independentFiveCardScoresAgreeAcrossAllTwentyOneSubsets() {
        var random = new Random(1121);
        var deck = new ArrayList<>(HoldemCard.deck());
        var previous = BestFive.evaluate(deck.subList(0, 7));
        int previousScore = FiveCardOracle.bestScore(deck.subList(0, 7));
        for (int i = 0; i < 5000; i++) {
            Collections.shuffle(deck, random);
            var seven = deck.subList(0, 7);
            var result = BestFive.evaluate(seven);
            int expected = FiveCardOracle.bestScore(seven);
            String context = "seed=1121 sample=" + i;
            assertEquals(context, 5, result.cards().size());
            assertEquals(context, 5, new HashSet<>(result.cards()).size());
            assertTrue(context, seven.containsAll(result.cards()));
            assertEquals(context, expected, FiveCardOracle.score(result.cards()));
            assertEquals(context, expected / 1_000_000, result.category().ordinal());
            assertEquals(context, Integer.compare(expected, previousScore), Integer.signum(result.compareTo(previous)));
            previous = result;
            previousScore = expected;
        }
    }

    private static BestFive hand(BestFive.Category category, String sample, String rankOrder) {
        var seven = cards(sample);
        var result = BestFive.evaluate(seven);
        assertEquals(sample, category, result.category());
        var ranks = new StringBuilder();
        for (var card : result.cards()) ranks.append(RANKS.charAt(card.rank().ordinal()));
        assertEquals(sample, rankOrder, ranks.toString());
        assertEquals(sample, FiveCardOracle.bestScore(seven), FiveCardOracle.score(result.cards()));
        return result;
    }

    private static List<HoldemCard> cards(String sample) {
        var cards = new ArrayList<HoldemCard>();
        for (String name : sample.split(" ")) {
            var suit = switch (name.charAt(1)) {
                case 'c' -> HoldemCard.Suit.CLUBS;
                case 'd' -> HoldemCard.Suit.DIAMONDS;
                case 'h' -> HoldemCard.Suit.HEARTS;
                case 's' -> HoldemCard.Suit.SPADES;
                default -> throw new IllegalArgumentException(name);
            };
            cards.add(new HoldemCard(suit, HoldemCard.Rank.values()[RANKS.indexOf(name.charAt(0))]));
        }
        return cards;
    }
}
