package dev.gameplat.engine.games.doudizhu.ai;

import dev.gameplat.engine.games.doudizhu.cards.PokerCard;
import dev.gameplat.engine.games.doudizhu.round.Phase;
import dev.gameplat.engine.games.doudizhu.rules.PlayRules;
import org.junit.Test;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.Set;

import static dev.gameplat.engine.control.SeatControl.ComputerRole.*;
import static dev.gameplat.engine.games.doudizhu.round.Action.*;
import static dev.gameplat.engine.games.doudizhu.rules.PatternCards.cards;
import static dev.gameplat.engine.games.doudizhu.rules.PatternCards.pattern;
import static org.junit.Assert.*;

public class PokerPlayTest {
    // A 地主 → B 农民 → C 农民 → A。故意让逻辑席号与行动顺序不同。
    private static final int A = 42, B = 13, C = 60;
    private static final List<Integer> ORDER = List.of(A, B, C);

    private static DoudizhuInput table(int self, String hand, int leader, String target, int next, int other) {
        return table(self, hand, leader, target, next, other, "", "");
    }

    private static DoudizhuInput table(int self, String hand, int leader, String target, int next, int other,
                                        String played, String bottom) {
        var own = cards(hand);
        var history = cards(hand + played + target);
        var exposed = history.subList(own.size(), history.size());
        var last = history.subList(history.size() - cards(target).size(), history.size());
        boolean lead = last.isEmpty();
        var sizes = new HashMap<Integer, Integer>();
        sizes.put(self, own.size());
        sizes.put(ORDER.get((ORDER.indexOf(self) + 1) % 3), next);
        sizes.put(ORDER.get((ORDER.indexOf(self) + 2) % 3), other);
        return new DoudizhuInput(self, own, lead ? Phase.LEAD : Phase.FOLLOW,
                lead ? Set.of(PLAY) : Set.of(PLAY, PASS), ORDER, sizes, 1, List.of(), OptionalInt.of(A),
                OptionalInt.of(A), 1, cards(bottom), Map.of(), 0, exposed, Map.of(), OptionalInt.of(leader),
                lead ? Optional.empty() : PlayRules.classify(last), last);
    }

    private static void expect(DoudizhuInput input, String faces) {
        var pick = new DoudizhuStrategy(REGULAR, 824).apply(input);
        assertEquals(pick, new DoudizhuStrategy(DISCONNECTED_PLAYER, 824).apply(input));
        if (faces.isEmpty()) {
            assertEquals(new DoudizhuIntent(PASS), pick);
            return;
        }
        assertEquals(PLAY, pick.action());
        var legal = PlayRules.lead(input.hand(), pick.cards()).orElseThrow();
        assertTrue(input.target().map(legal::beats).orElse(true));
        assertEquals(ranks(cards(faces)), ranks(pick.cards()));
    }

    private static List<String> ranks(List<PokerCard> cards) {
        return cards.stream().map(card -> card.rank().id()).sorted().toList();
    }

    @Test
    public void yieldThePairButBombAnExposedSingleToSaveBothFarmers() {
        expect(table(C, "777766", B, "QQ", 1, 1), "");
        expect(table(C, "777766", B, "4", 1, 1), "7777");
        expect(table(C, "66", C, "", 1, 1), "66");
        // 同样的单 4 和余牌数，若地主已经让过，留给队友直接领出末手。
        expect(table(B, "777766", C, "4", 1, 1), "");
    }

    @Test
    public void protectPartnerWhenLandlordsPublicBottomCanFinishInOnePlay() {
        // 三张明底都留在手上。让过会被 777 直接接完，换成 775 则应让队友继续领出。
        expect(table(C, "8888349", B, "666", 3, 7, "", "777"), "8888");
        expect(table(C, "8888349", B, "666", 3, 7, "", "775"), "");
        // 地主余四张且明底是三张 7。用更大的炸弹封住可能的第四张 7。
        expect(table(C, "KKKK349", B, "666", 4, 7, "", "777"), "KKKK");
        expect(table(C, "KKKK349", B, "666", 4, 7, "7777", "777"), "");
    }

    @Test
    public void leadWithSmallWingsAndPreserveControlCards() {
        expect(table(A, "3334A", A, "", 12, 13), "3334");
        expect(table(A, "33344457A", A, "", 12, 13), "33344457");
        expect(table(A, "3334445577AA", A, "", 12, 13), "3334445577");
    }

    @Test
    public void playedBombRanksAndJokersDisproveAResponse() {
        var kings = pattern("KKKK");
        assertTrue(new PlayPosition(table(A, "KKKK9", A, "", 5, 7, "小大AAAA", "")).canBeBeaten(kings));
        assertTrue(new PlayPosition(table(A, "KKKK9", A, "", 5, 7, "AAAA2222", "")).canBeBeaten(kings));
        assertFalse(new PlayPosition(table(A, "KKKK9", A, "", 5, 7, "小大AAAA2222", "")).canBeBeaten(kings));
    }

    @Test
    public void splitTenBombForAnUnbeatableStraightLeavingTheLastTriple() {
        expect(table(B, "6789TTTT", A, "56789", 1, 1), "6789T");
        expect(table(B, "TTT", B, "", 1, 1), "TTT");
    }

    @Test
    public void immediateTeamWinTakesPriorityEvenOverPartnerOrHighCards() {
        expect(table(B, "99", C, "88", 1, 9), "99");
        expect(table(A, "小大", B, "2222", 6, 9), "小大");
        expect(table(B, "444455", B, "", 1, 5), "444455");
        expect(table(A, "55566677", B, "33344489", 1, 1), "55566677");
    }

    @Test
    public void giveTheNextPartnerASmallSingleOrPairButDoNotFeedTheLandlord() {
        expect(table(B, "4799K", B, "", 1, 8), "4");
        expect(table(B, "44799K", B, "", 2, 8), "44");
        expect(table(C, "4799K", C, "", 1, 1), "99");
        expect(table(A, "499", A, "", 2, 9), "4");
    }

    @Test
    public void wholeCombinationsAreKeptWhenAnIndependentFollowIsCheap() {
        // 连续七张时跟最小单仍留整顺。10 缺位时先走散 J，保住 4～9。
        expect(table(A, "456789T", B, "3", 9, 9), "4");
        expect(table(A, "456789J", B, "3", 9, 9), "J");
        expect(table(A, "45678J", B, "3", 9, 9), "J");
        expect(table(A, "44556699", B, "33", 9, 9), "99");
        expect(table(A, "444555888", B, "333", 9, 9), "888");
        expect(table(A, "37J小大", C, "6", 8, 7), "7");
    }

    @Test
    public void spendBombOnlyForProgressOrDefense() {
        expect(table(B, "3333479J", A, "大", 8, 10), "");
        expect(table(B, "3333479J", A, "大", 8, 1), "3333");
        expect(table(C, "37K小大", A, "22", 1, 6), "小大");
        expect(table(A, "67777", B, "5", 1, 1), "7777");
    }

    @Test
    public void publicJokersAndTwosChangeWhichHighSingleCanRegainTheLead() {
        // 地主只剩一张，若两王和其余 2 都出过，2 便可稳拿牌权。A 全出后可改用 K。
        expect(table(C, "K2", A, "Q", 1, 7, "小大222", ""), "2");
        expect(table(C, "K2", A, "Q", 1, 7, "小大222AAAA", ""), "K");
    }

    @Test
    public void revealedBottomCardOccupiesTheLandlordsLastSlotUntilActuallyPlayed() {
        expect(table(C, "K2", A, "Q", 1, 7, "34", "345"), "K");
        expect(table(C, "K2", A, "Q", 1, 7, "345", "345"), "2");
        expect(table(C, "K2", A, "Q", 1, 7, "34", "34A"), "2");
    }
}
