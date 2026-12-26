package dev.gameplat.engine.games.doudizhu.ai;

import dev.gameplat.engine.games.doudizhu.cards.PokerCard;
import dev.gameplat.engine.games.doudizhu.round.Action;
import dev.gameplat.engine.games.doudizhu.round.DoudizhuRound.Bid;
import dev.gameplat.engine.games.doudizhu.round.Phase;
import org.junit.Test;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.Set;

import static dev.gameplat.engine.control.SeatControl.ComputerRole.*;
import static dev.gameplat.engine.games.doudizhu.round.Action.*;
import static dev.gameplat.engine.games.doudizhu.rules.PatternCards.cards;
import static org.junit.Assert.*;

public class PokerBiddingTest {
    private static final String COMPETITIVE = "34567 99 TTT JJ AA K 2 大";
    private static final String STRONG = "3333 444 55 66 77 22 小 大";

    @Test
    public void evaluatesCompactGroupsAndCountsOnlyIsolatedLowSingles() {
        assertEquals(0, HandStrength.estimate(List.of()));
        for (String faces : List.of("3", "22", "小大", "33344", "34567", "334455", "33344455",
                "3334445566", "333444555678", "777799TT")) {
            assertEquals(faces, 1, HandStrength.estimate(cards(faces)));
        }
        assertEquals(2, HandStrength.estimate(cards("333小大")));
        assertEquals(2, HandStrength.estimate(cards("AAA222")));
        assertEquals(5, HandStrength.estimate(cards("JQKA2")));
        assertEquals(0, HandStrength.assess(cards("34567")).loose());
        assertEquals(3, HandStrength.assess(cards("358")).loose());
    }

    @Test
    public void equalHighCardStrengthStillRewardsFewerTurnsAndFewerLooseCards() {
        String loose = "334 5 77 88 T JJ Q KK 2 小 大";
        String compact = "34567 99 TTT JJ AA 22 大";
        assertEquals(HandStrength.assess(cards(loose)).control(), HandStrength.assess(cards(compact)).control());
        for (int seed = 0; seed < 16; seed++) {
            assertEquals(DECLINE_CALL, bid(loose, seed));
            assertEquals(CALL, bid(compact, seed));
        }
    }

    @Test
    public void borderlineHandSometimesCallsButDoesNotRobAndFixedSeedsRepeat() {
        String borderline = "34567 99 TTT JJ AA KK 2";
        assertEquals(CALL, bid(borderline, 0));
        assertEquals(DECLINE_CALL, bid(borderline, 4));
        assertEquals(CALL, bid(borderline, 0));
        assertEquals(DECLINE_ROB, bid(borderline, 0, new Bid(2, CALL)));
    }

    @Test
    public void higherMultipleAndFinalReclaimAreMoreConservative() {
        // 同一手牌，普通抢地主在 ×1 可以争取，升到 ×2 后要求更高。
        assertEquals(ROB, bid(COMPETITIVE, 4, new Bid(2, CALL)));
        assertEquals(DECLINE_ROB, bid(COMPETITIVE, 4, new Bid(1, CALL), new Bid(2, ROB)));
        assertEquals(ROB, bid(COMPETITIVE, 0, new Bid(1, CALL), new Bid(2, ROB)));
        assertEquals(DECLINE_ROB, bid(COMPETITIVE, 0, new Bid(0, CALL), new Bid(1, ROB), new Bid(2, DECLINE_ROB)));
        assertEquals(ROB, bid(STRONG, 4, new Bid(0, CALL), new Bid(1, ROB), new Bid(2, ROB)));
    }

    @Test
    public void landlordReassessesAllTwentyCardsAfterReveal() {
        assertEquals(DECLINE_DOUBLE, doubling(COMPETITIVE, "888", 0, false));
        assertEquals(DOUBLE, doubling(COMPETITIVE, "88小", 0, false));
        assertEquals(DECLINE_DOUBLE, doubling(COMPETITIVE, "88小", 0, true));
        assertEquals(DOUBLE, doubling(STRONG, "888", 0, true));
    }

    @Test
    public void farmerUsesPublicBottomAsLandlordThreat() {
        assertEquals(DOUBLE, doubling(COMPETITIVE, "888", 1, false));
        assertEquals(DECLINE_DOUBLE, doubling(COMPETITIVE, "88小", 1, false));
        assertEquals(DECLINE_DOUBLE, doubling(COMPETITIVE, "888", 1, true));
        assertEquals(DOUBLE, doubling(STRONG, "888", 1, true));
    }

    private static Action bid(String faces, long seed, Bid... bids) {
        var phase = bids.length == 0 ? Phase.CALL : Phase.ROB;
        return decide(phase, cards(faces), List.of(), List.of(bids), OptionalInt.empty(), seed);
    }

    private static Action doubling(String hand, String extra, int landlord, boolean robbed) {
        var cards = cards(hand + extra);
        var bottom = cards.subList(17, 20);
        int next = (landlord + 1) % 3, previous = (landlord + 2) % 3;
        var bids = robbed ? List.of(new Bid(previous, CALL), new Bid(landlord, ROB),
                        new Bid(next, DECLINE_ROB), new Bid(previous, DECLINE_ROB))
                : List.of(new Bid(landlord, CALL), new Bid(next, DECLINE_ROB), new Bid(previous, DECLINE_ROB));
        return decide(Phase.DOUBLE, landlord == 0 ? cards : cards.subList(0, 17), bottom,
                bids, OptionalInt.of(landlord), 0);
    }

    private static Action decide(Phase phase, List<PokerCard> hand, List<PokerCard> bottom,
                                 List<Bid> bids, OptionalInt landlord, long seed) {
        var actions = switch (phase) {
            case CALL -> Set.of(CALL, DECLINE_CALL);
            case ROB -> Set.of(ROB, DECLINE_ROB);
            case DOUBLE -> Set.of(DOUBLE, DECLINE_DOUBLE);
            default -> throw new AssertionError(phase);
        };
        int multiplier = 1;
        var candidate = OptionalInt.empty();
        for (var bid : bids) {
            if (bid.action() == CALL || bid.action() == ROB) candidate = OptionalInt.of(bid.seat());
            if (bid.action() == ROB) multiplier *= 2;
        }
        assertEquals(landlord.orElse(-1) == 0 ? 20 : 17, hand.size());
        var sizes = Map.of(0, hand.size(), 1, landlord.orElse(-1) == 1 ? 20 : 17, 2, 17);
        var input = new DoudizhuInput(0, hand, phase, actions, List.of(0, 1, 2), sizes, 1, bids,
                candidate, landlord, multiplier, bottom, Map.of(), 0, List.of(), Map.of(),
                OptionalInt.empty(), Optional.empty(), List.of());
        var intent = new DoudizhuStrategy(REGULAR, seed).apply(input);
        var temporary = new DoudizhuStrategy(DISCONNECTED_PLAYER, seed).apply(input);
        assertTrue(actions.contains(temporary.action()));
        assertTrue(Set.of(DECLINE_CALL, DECLINE_ROB, DECLINE_DOUBLE).contains(temporary.action()));
        assertTrue(intent.cards().isEmpty());
        assertTrue(actions.contains(intent.action()));
        return intent.action();
    }
}
