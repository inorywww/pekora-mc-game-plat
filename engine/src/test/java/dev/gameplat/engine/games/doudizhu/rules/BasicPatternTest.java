package dev.gameplat.engine.games.doudizhu.rules;

import dev.gameplat.engine.games.doudizhu.cards.PokerCard;
import org.junit.Test;

import java.util.List;

import static dev.gameplat.engine.games.doudizhu.cards.Rank.*;
import static dev.gameplat.engine.games.doudizhu.rules.PatternCards.*;
import static dev.gameplat.engine.games.doudizhu.rules.PlayKind.*;
import static org.junit.Assert.*;

public class BasicPatternTest {
    @Test
    public void singlesPairsAndTriplesRespectTwosAndDistinctJokers() {
        assertPlay("3", SINGLE, THREE, 1);
        assertPlay("小", SINGLE, SMALL_JOKER, 1);
        assertPlay("大", SINGLE, BIG_JOKER, 1);
        assertPlay("22", PAIR, TWO, 1);
        assertPlay("222", TRIPLE, TWO, 1);
        assertBeats("大", "小");
        assertBeats("小", "2");
        assertBeats("2", "A");
        assertBeats("22", "AA");
        assertBeats("222", "AAA");
        assertInvalid("", "34", "小2", "334", "345", "小大3");
    }

    @Test
    public void duplicatePhysicalCardCannotBecomePairBombOrRocket() {
        var three = PokerCard.fromId("spades_3");
        var small = PokerCard.fromId("small_joker");
        assertTrue(PlayRules.classify(List.of(three, PokerCard.fromId("spades_3"))).isEmpty());
        assertTrue(PlayRules.classify(List.of(three, three, three, three)).isEmpty());
        assertTrue(PlayRules.classify(List.of(small, small)).isEmpty());
    }

    @Test
    public void suitsDoNotBreakTiesOrIncreaseStraightStrength() {
        var spade = PlayRules.classify(List.of(PokerCard.fromId("spades_a"))).orElseThrow();
        var diamond = PlayRules.classify(List.of(PokerCard.fromId("diamonds_a"))).orElseThrow();
        assertFalse(spade.beats(diamond));
        assertFalse(diamond.beats(spade));
        var mixed = PlayRules.classify(List.of(PokerCard.fromId("diamonds_a"), PokerCard.fromId("clubs_q"),
                PokerCard.fromId("hearts_10"), PokerCard.fromId("hearts_k"), PokerCard.fromId("spades_j")))
                .orElseThrow();
        var flush = pattern("TJQKA");
        assertFalse(flush.beats(mixed));
        assertFalse(mixed.beats(flush));
    }

    @Test
    public void triplesCompareOnlyTheBodyAndRequireMatchingAttachments() {
        assertPlay("3233", TRIPLE_SINGLE, THREE, 1);
        assertPlay("大333", TRIPLE_SINGLE, THREE, 1);
        assertPlay("2A2A2", TRIPLE_PAIR, TWO, 1);
        assertPlay("26266", TRIPLE_PAIR, SIX, 1);
        assertBeats("444 5", "333 大");
        assertBeats("777 33", "666 22");
        assertNeitherBeats("333 大", "333 4");
        assertNeitherBeats("333 22", "333 44");
        assertNeitherBeats("222", "333 4");
        assertNeitherBeats("222 3", "333 44");
        assertNeitherBeats("222 33", "444");
        assertInvalid("333 45", "333 小大", "333 2大", "3344");
    }

    @Test
    public void straightsRunFromThreeToAceAndCompareAtEqualLengthOnly() {
        assertPlay("73546", STRAIGHT, SEVEN, 5);
        assertPlay("TJQKA", STRAIGHT, ACE, 5);
        assertPlay("3456789TJQKA", STRAIGHT, ACE, 12);
        assertBeats("TJQKA", "9TJQK");
        assertNeitherBeats("456789", "34567");
        assertNeitherBeats("345678", "JJQQKK");
        assertInvalid("3456", "34568", "334567", "A2345", "JQKA2", "QKA2小", "3456大");
    }

    @Test
    public void consecutivePairsRequireThreeOrMoreCompleteAdjacentRanks() {
        assertPlay("354435", PAIR_STRAIGHT, FIVE, 3);
        assertPlay("QQKKAA", PAIR_STRAIGHT, ACE, 3);
        assertPlay("5566778899TTJJQQKKAA", PAIR_STRAIGHT, ACE, 10);
        assertBeats("445566", "334455");
        assertNeitherBeats("44556677", "334455");
        assertInvalid("3344", "334466", "3344556", "334555", "KKAA22", "KKAA小大");
    }
}
