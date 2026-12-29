package dev.gameplat.engine.games.texasholdem;

import org.junit.Test;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.stream.IntStream;

import static dev.gameplat.engine.games.texasholdem.HoldemScenario.*;
import static org.junit.Assert.*;

public class HoldemMatchTest {
    @Test
    public void normalOpeningResetsAllCardZonesAfterRiver() {
        var match = new HoldemMatch(FOUR);
        var first = match.hand().deal();
        for (int i = 0; i < 3; i++) first.revealNext();
        first.close();
        match.nextHand(1, Map.of(12, 940, 5, 1040, 21, 980, 37, 1040));
        var second = snapshot(match);
        assertEquals(2, second.table().handNumber());
        assertFalse(second.closed());
        assertTrue(second.burned().isEmpty());
        assertTrue(second.table().board().isEmpty());
        assertEquals(44, second.remaining().size());
        assertEquals(4, second.holes().size());
        assertEquals(30, second.table().pot());
        assertEquals(5, first.board().size());
        assertEquals(3, first.burned().size());
    }

    @Test
    public void headsUpDealerPostsSmallButOpponentGetsFirstCard() {
        var members = List.of(member(9, 7), member(51, 2));
        var match = fixed(members, HoldemCard.deck(), () -> 0);
        var view = match.viewFor(null);
        assertEquals(4, view.handLimit());
        assertEquals(51, view.dealer());
        assertEquals(51, view.smallBlind());
        assertEquals(9, view.bigBlind());
        assertEquals(30, view.pot());
        assertEquals(List.of(new HoldemView.Seat(51, 2, 990, 10, 10, false),
                new HoldemView.Seat(9, 7, 980, 20, 20, false)), view.seats());
        assertDeal(match, HoldemCard.deck(), List.of(9, 51));
        match.hand().deal().close();
        match.nextHand(1, Map.of(51, 12, 9, 1988));
        assertEquals(9, match.hand().smallBlind());
        assertEquals(51, match.hand().bigBlind());
        assertEquals(new HoldemHand.Chips(0, 12), match.hand().chips(51));
        assertEquals(new HoldemHand.Chips(1978, 10), match.hand().chips(9));
        assertEquals(22, match.hand().pot());
    }

    @Test
    public void fourPlayerExampleKeepsSparseChairsAndOnlyPostsOnce() {
        var match = fixed(FOUR, FOUR_PLAYER_DECK, () -> 0);
        var view = match.viewFor(null);
        assertEquals(12, view.dealer());
        assertEquals(5, view.smallBlind());
        assertEquals(21, view.bigBlind());
        assertEquals(30, view.pot());
        assertEquals(List.of(new HoldemView.Seat(12, 0, 1000, 0, 0, false),
                new HoldemView.Seat(5, 2, 990, 10, 10, false),
                new HoldemView.Seat(21, 4, 980, 20, 20, false),
                new HoldemView.Seat(37, 7, 1000, 0, 0, false)), view.seats());
        assertDeal(match, FOUR_PLAYER_DECK, List.of(5, 21, 37, 12));

        var before = snapshot(match);
        var balances = Map.of(12, 2000, 5, 1983, 21, 6, 37, 11);
        assertThrows(IllegalStateException.class, () -> match.nextHand(1, balances));
        assertEquals(before, snapshot(match));
        match.hand().deal().close();
        match.nextHand(1, balances);
        assertEquals(5, match.hand().dealer());
        assertEquals(17, match.hand().pot());
        assertEquals(new HoldemHand.Chips(0, 6), match.hand().chips(21));
        assertEquals(new HoldemHand.Chips(0, 11), match.hand().chips(37));
        assertEquals(new HoldemHand.Chips(2000, 0), match.hand().chips(12));
        assertEquals(new HoldemHand.Chips(1983, 0), match.hand().chips(5));
        match.hand().deal().close();
        var second = snapshot(match);
        assertThrows(IllegalStateException.class, () -> match.nextHand(1, balances));
        assertEquals(second, snapshot(match));
    }

    @Test
    public void fullTableDealsInTwoPassesFromDealersLeft() {
        var members = IntStream.range(0, 8).mapToObj(i -> member(80 - i, i)).toList();
        var match = fixed(members, HoldemCard.deck(), () -> 0);
        assertEquals(80, match.hand().dealer());
        assertEquals(79, match.hand().smallBlind());
        assertEquals(78, match.hand().bigBlind());
        assertDeal(match, HoldemCard.deck(), List.of(79, 78, 77, 76, 75, 74, 73, 80));
    }

    @Test
    public void everyHandReshufflesAndConservesChipsForEveryPlayerCount() {
        for (int n = 2; n <= 8; n++) {
            var members = IntStream.range(0, n).mapToObj(i -> member(100 - i, i)).toList();
            var balances = new HashMap<Integer, Integer>();
            members.forEach(m -> balances.put(m.seatId(), 1000));
            var match = new HoldemMatch(members, new Random(1101), () -> 0);
            var replay = new HoldemMatch(members, new Random(1101), () -> 0);
            for (int hand = 1; hand <= 2 * n; hand++) {
                var table = match.viewFor(null);
                assertEquals(hand, table.handNumber());
                assertEquals(2 * n, table.handLimit());
                assertEquals(30, table.pot());
                assertEquals(1000 * n, table.pot() + table.seats().stream().mapToInt(HoldemView.Seat::balance).sum());
                assertEquals(snapshot(match), snapshot(replay));
                var order = new ArrayList<>(members.stream().map(m -> m.seatId()).toList());
                Collections.rotate(order, -order.indexOf(table.dealer()) - 1);
                assertEquals(n == 2 ? table.dealer() : order.get(0).intValue(), table.smallBlind());
                assertEquals(order.get(n == 2 ? 0 : 1).intValue(), table.bigBlind());
                var previous = match.hand().deal().remaining();
                match.hand().deal().close();
                replay.hand().deal().close();
                if (hand < 2 * n) {
                    // 仅模拟分池后全部回到 1000 的输入，分池器在第三组验证。
                    match.nextHand(hand, balances);
                    replay.nextHand(hand, balances);
                    assertNotEquals(previous, match.hand().deal().remaining());
                }
            }
            var end = snapshot(match);
            assertThrows(IllegalStateException.class, () -> match.nextHand(end.table().handLimit(), balances));
            assertEquals(end, snapshot(match));
        }
    }

    @Test
    public void invalidCarryOrBadDeckCannotReplaceOrChargePreviousHand() {
        var cards = new ArrayList<>(FOUR_PLAYER_DECK);
        var match = fixed(FOUR, cards, () -> 0);
        match.hand().deal().close();
        var before = snapshot(match);
        for (var invalid : List.of(Map.of(12, 2000, 5, 1000, 21, 1000),
                Map.of(12, 1000, 5, 1000, 21, 1000, 99, 1000),
                Map.of(12, 0, 5, 2000, 21, 1000, 37, 1000),
                Map.of(12, -1, 5, 2001, 21, 1000, 37, 1000),
                Map.of(12, 1, 5, 1000, 21, 1000, 37, 1000),
                Map.of(12, Integer.MAX_VALUE, 5, Integer.MAX_VALUE, 21, 2001, 37, 2001))) {
            assertThrows(IllegalArgumentException.class, () -> match.nextHand(1, invalid));
            assertEquals(before, snapshot(match));
        }
        var valid = Map.of(12, 940, 5, 1040, 21, 980, 37, 1040);
        cards.set(51, cards.get(0));
        assertThrows(IllegalArgumentException.class, () -> match.nextHand(1, valid));
        assertEquals(before, snapshot(match));
        cards.set(51, FOUR_PLAYER_DECK.get(51));
        match.nextHand(1, valid);
        assertEquals(5, match.hand().dealer());
        assertEquals(970, match.hand().chips(21).balance());
        assertEquals(1020, match.hand().chips(37).balance());
    }

    private static void assertDeal(HoldemMatch match, List<HoldemCard> deck, List<Integer> order) {
        for (int i = 0; i < order.size(); i++) {
            assertEquals(List.of(deck.get(i), deck.get(i + order.size())), match.hand().deal().hole(order.get(i)));
        }
        assertEquals(deck.subList(2 * order.size(), 52), match.hand().deal().remaining());
    }
}
