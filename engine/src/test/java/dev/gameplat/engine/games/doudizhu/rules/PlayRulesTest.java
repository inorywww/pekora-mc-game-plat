package dev.gameplat.engine.games.doudizhu.rules;

import dev.gameplat.engine.games.doudizhu.cards.PokerCard;
import dev.gameplat.engine.games.doudizhu.cards.PokerDeal;
import org.junit.Test;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Optional;

import static dev.gameplat.engine.games.doudizhu.cards.Rank.*;
import static dev.gameplat.engine.games.doudizhu.rules.PatternCards.*;
import static dev.gameplat.engine.games.doudizhu.rules.PlayKind.*;
import static org.junit.Assert.*;

public class PlayRulesTest {
    @Test
    public void checksOwnershipByPhysicalCardAndRejectsReplayWithinOneSelection() {
        var hand = cards("334455");
        var unseen = PokerCard.fromId("diamonds_3");
        var forged = List.of(hand.get(0), unseen);
        var repeated = List.of(hand.get(0), hand.get(0));
        for (List<PokerCard> selection : List.of(forged, repeated, cards(""), cards("345"), cards("3344556"))) {
            assertTrue(PlayRules.lead(hand, selection).isEmpty());
            assertTrue(PlayRules.follow(hand, selection, pattern("3")).isEmpty());
        }
        assertTrue(PlayRules.follow(cards("44"), List.of(PokerCard.fromId("diamonds_4")), pattern("3")).isEmpty());
        assertEquals(Optional.of(pattern("33")), PlayRules.lead(hand, hand.subList(0, 2)));
    }

    @Test
    public void invalidHandsDoNotEnableAnActionEvenWhenTheSubsetIsValid() {
        var duplicate = new ArrayList<>(cards("4444"));
        duplicate.add(duplicate.get(0));
        var missing = new ArrayList<>(cards("44"));
        missing.add(null);
        for (var hand : List.of(cards(""), duplicate, missing, PokerCard.deck().subList(0, 21))) {
            assertTrue(PlayRules.lead(hand, cards("4")).isEmpty());
            assertFalse(PlayRules.canFollow(hand, pattern("3")));
        }
        assertTrue(PlayRules.lead(cards("44小"), missing).isEmpty());
    }

    @Test
    public void canSplitBombsAndRocketWithoutMutatingTheHandOrSelection() {
        var hand = new ArrayList<>(cards("333345678小大"));
        var original = List.copyOf(hand);
        var run = cards("57364");
        assertEquals(Optional.of(pattern("34567")), PlayRules.lead(hand, run));
        assertTrue(PlayRules.follow(hand, run, pattern("34567")).isEmpty());
        assertTrue(PlayRules.follow(hand, cards("小"), pattern("2")).isPresent());
        assertTrue(PlayRules.follow(hand, cards("333小"), pattern("3333")).isEmpty());
        assertTrue(PlayRules.follow(hand, cards("3333"), pattern("大")).isPresent());
        assertTrue(PlayRules.follow(hand, cards("大小"), pattern("2222")).isPresent());
        assertTrue(PlayRules.follow(hand, cards("3333"), pattern("小大")).isEmpty());
        assertEquals(original, hand);
        assertEquals(cards("57364"), run);
    }

    @Test
    public void legalReplyMustMatchTheTargetEvenIfAnotherSubsetCouldBeatIt() {
        var hand = cards("44455556677");
        var target = pattern("33344422");
        assertTrue(PlayRules.canFollow(hand, target));
        assertTrue(PlayRules.follow(hand, cards("44455556"), target).isEmpty());
        assertTrue(PlayRules.follow(hand, cards("4445556677"), target).isEmpty());
        assertEquals(Optional.of(pattern("44455566")), PlayRules.follow(hand, cards("56454564"), target));
        assertTrue(PlayRules.follow(cards("44445555"), cards("44445555"), pattern("3333")).isEmpty());
    }

    @Test
    public void twentyCardLandlordCanFinishWithAnAirplaneAndPairWings() {
        var hand = new ArrayList<>(cards("777888999TTT33445522"));
        assertEquals(PokerDeal.MAX_HAND_SIZE, hand.size());
        var target = pattern("333444555666778899TT");
        Collections.reverse(hand);
        assertTrue(PlayRules.canFollow(hand, target));
        assertEquals(Optional.of(new PlayPattern(AIRPLANE_PAIRS, TEN, 4)),
                PlayRules.follow(hand, List.copyOf(hand), target));
        hand.remove(0);
        assertFalse(PlayRules.canFollow(hand, target));
    }

    @Test
    public void constructedTargetsMustHaveValidRanksAndLengths() {
        assertInvalid("333444555666777888999", "33445566778899TTJJQQKK");
        assertThrows(IllegalArgumentException.class, () -> new PlayPattern(AIRPLANE_PAIRS, ACE, 5));
        assertThrows(IllegalArgumentException.class, () -> new PlayPattern(AIRPLANE, ACE, Integer.MAX_VALUE));
        assertThrows(IllegalArgumentException.class, () -> new PlayPattern(PAIR, BIG_JOKER, 1));
        assertThrows(IllegalArgumentException.class, () -> new PlayPattern(ROCKET, SMALL_JOKER, 1));
        assertThrows(IllegalArgumentException.class, () -> new PlayPattern(BOMB, ACE, 2));
        assertThrows(IllegalArgumentException.class, () -> new PlayPattern(STRAIGHT, SIX, 5));
        assertThrows(IllegalArgumentException.class, () -> new PlayPattern(STRAIGHT, TWO, 5));
        assertThrows(IllegalArgumentException.class, () -> new PlayPattern(PAIR_STRAIGHT, ACE, 2));
        assertThrows(IllegalArgumentException.class, () -> new PlayPattern(AIRPLANE, ACE, 1));
    }
}
