package dev.gameplat.engine.games.texasholdem.ai;

import dev.gameplat.engine.games.texasholdem.HoldemCard;
import dev.gameplat.engine.games.texasholdem.HoldemView;
import dev.gameplat.engine.games.texasholdem.betting.BetDecision;
import dev.gameplat.engine.games.texasholdem.betting.BetDecision.Action;
import dev.gameplat.engine.games.texasholdem.betting.BetOptions;
import org.junit.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Random;
import java.util.Set;

import static dev.gameplat.engine.games.texasholdem.ai.HoldemStrategy.*;
import static dev.gameplat.engine.games.texasholdem.betting.BetDecision.Action.*;
import static org.junit.Assert.*;

public class HoldemStrategyTest {
    private static final int SAMPLES = 256;
    private static final String FLOP = "spades_k spades_6 diamonds_2";
    private static final String FLUSH_DRAW = "spades_a spades_9";

    @Test
    public void premiumsPreferLegalValueSizesAndWeakHandsNeverShove() {
        var aces = opening("clubs_a hearts_a", false, 4);
        var targets = new HashSet<Integer>();
        int raises = 0;
        for (int seed = 0; seed < SAMPLES; seed++) {
            var move = choose(aces, new Random(seed));
            if (move.action() == RAISE) {
                raises++;
                targets.add(move.target());
            } else assertEquals(new Intent(CALL, 0), move);
        }
        assertTrue(raises > SAMPLES / 2 && raises < SAMPLES);
        assertEquals(Set.of(40, 45, 70), targets);
        var weak = opening("clubs_7 hearts_2", true, 1);
        assertOnly(weak, FOLD);
        assertOnly(post("clubs_7 hearts_3", FLOP, 1, 0, 10), CHECK);
        assertOnly(post("clubs_7 hearts_3", FLOP, 1, 100, 10), FOLD);
    }

    @Test
    public void marginalHandsWidenOnButtonOrHeadsUpAndRespectPrice() {
        String suited = "clubs_8 clubs_9";
        assertOnly(opening(suited, false, 3), FOLD);
        assertOnly(opening(suited, true, 3), CALL);
        assertOnly(opening(suited, false, 1), CALL);
        String pair = "clubs_6 hearts_j";
        assertOnly(post(pair, FLOP, 1, 20, 980), CALL);
        assertOnly(post(pair, FLOP, 1, 200, 980), FOLD);
        var trips = post("clubs_6 hearts_6", FLOP, 1, 0, 980);
        assertTrue(count(trips, BET) > SAMPLES / 2);
        var shortTrips = post("clubs_6 hearts_6", FLOP, 1, 0, 15);
        assertTrue(count(shortTrips, ALL_IN) > SAMPLES / 2);
        var flush = post(FLUSH_DRAW, FLOP + " spades_7", 1, 0, 980);
        assertTrue(count(flush, BET) > SAMPLES / 2);
        assertOnly(post("clubs_7 hearts_3", FLOP + " clubs_k diamonds_k", 1, 0, 980), CHECK);
    }

    @Test
    public void probesRequireOneOpponentLiveDrawAndOrdinaryMinimum() {
        for (var draw : List.of(
                post(FLUSH_DRAW, FLOP, 1, 0, 980),
                post("hearts_4 clubs_5", "clubs_6 hearts_7 diamonds_k", 1, 0, 980),
                post("hearts_a clubs_5", "clubs_2 hearts_4 diamonds_k", 1, 0, 980),
                post(FLUSH_DRAW, FLOP + " clubs_3", 1, 0, 980))) {
            int bets = count(draw, BET);
            assertTrue(bets > 0 && bets < SAMPLES / 4);
            for (int seed = 0; seed < SAMPLES; seed++) {
                var move = choose(draw, new Random(seed));
                assertTrue(move.equals(new Intent(BET, 20)) || move.equals(new Intent(CHECK, 0)));
            }
        }
        assertOnly(post(FLUSH_DRAW, FLOP, 2, 0, 980), CHECK);
        assertOnly(post(FLUSH_DRAW, FLOP, 1, 0, 20), CHECK);
        assertOnly(post(FLUSH_DRAW, FLOP + " clubs_3 diamonds_8", 1, 0, 980), CHECK);
        assertOnly(post("clubs_a hearts_k", "hearts_2 clubs_3 diamonds_8", 1, 0, 980), CHECK);
        assertOnly(post("clubs_2 hearts_k", "hearts_5 clubs_6 diamonds_7 spades_8", 1, 0, 980), CHECK);
        assertOnly(post(FLUSH_DRAW, FLOP, 1, 20, 980), CALL);
        assertOnly(post(FLUSH_DRAW, FLOP + " clubs_3", 1, 20, 980), FOLD);
    }

    @Test
    public void chipsAboveAllInCapDoNotBuyBetterOddsAndFoldedMoneyStillCounts() {
        String pair = "clubs_6 hearts_j";
        // 底池已有 40，面对 800 时手里只剩 100，跟注后只可争 240，不能拿 940 算赔率。
        var overbet = post(pair, FLOP, 1, 800, 100);
        assertEquals(240, overbet.contestableAfterCall());
        assertOnly(overbet, FOLD);
        var deadMoney = List.of(new HoldemView.Seat(0, 0, 100, 20, 0, false),
                new HoldemView.Seat(1, 1, 200, 820, 800, false),
                new HoldemView.Seat(2, 2, 880, 120, 100, true));
        var shortCall = observe(view(pair, FLOP, deadMoney),
                new BetDecision(1, 0, new BetOptions(0, 100, 800, 700, 960, true)));
        assertEquals(1, shortCall.opponents());
        assertEquals(360, shortCall.contestableAfterCall());
        assertOnly(shortCall, ALL_IN);
        assertEquals(new Intent(ALL_IN, 100), choose(shortCall, new Random(1)));
    }

    @Test
    public void protectionChecksForFreeAndFoldsEvenWhenOnlyOneIsOwedWithTrips() {
        assertEquals(new Intent(CHECK, 0), protect(post("clubs_6 hearts_6", FLOP, 1, 0, 980)));
        for (int stack : List.of(1, 980)) {
            var owesOne = post("clubs_6 hearts_6", FLOP, 1, 1, stack);
            assertEquals(new Intent(FOLD, 0), protect(owesOne));
        }
    }

    private static Input opening(String hole, boolean dealer, int opponents) {
        var amounts = new BetOptions(0, 1000, 20, 20, 30, true);
        return new Input(cards(hole), List.of(), opponents, dealer, 50, amounts,
                new BetDecision(1, 0, amounts).actions());
    }

    private static Input post(String hole, String board, int opponents, int price, int balance) {
        var seats = new ArrayList<HoldemView.Seat>();
        seats.add(new HoldemView.Seat(0, 0, balance, 20, 0, false));
        for (int i = 1; i <= opponents; i++) {
            seats.add(new HoldemView.Seat(i, i, 980 - price, 20 + price, price, false));
        }
        var view = view(hole, board, seats);
        return observe(view, new BetDecision(1, 0, new BetOptions(0, balance, price,
                Math.max(price, 20), view.pot(), true)));
    }

    private static HoldemView view(String hole, String board, List<HoldemView.Seat> seats) {
        int pot = seats.stream().mapToInt(HoldemView.Seat::invested).sum();
        return new HoldemView(1, 2 * seats.size(), 1, 1, 0, pot, seats,
                cards(board), cards(hole), Map.of(), Optional.empty(), Optional.empty());
    }

    private static List<HoldemCard> cards(String ids) {
        return Arrays.stream(ids.split(" ")).map(HoldemCard::fromId).toList();
    }

    private static int count(Input input, Action wanted) {
        int found = 0;
        for (int seed = 0; seed < SAMPLES; seed++) {
            var intent = choose(input, new Random(seed));
            assertTrue(new BetDecision(1, 0, input.amounts()).accepts(intent.action(), intent.target()));
            if (intent.action() == wanted) found++;
        }
        return found;
    }

    private static void assertOnly(Input input, Action wanted) {
        assertEquals(input.toString(), SAMPLES, count(input, wanted));
    }
}
