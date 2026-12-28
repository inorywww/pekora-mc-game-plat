package dev.gameplat.engine.games.texasholdem;

import org.junit.Test;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Random;
import java.util.UUID;
import java.util.stream.IntStream;

import static dev.gameplat.engine.games.texasholdem.HoldemScenario.*;
import static org.junit.Assert.*;

public class HoldemDealTest {
    @Test
    public void failedTimeSampleCannotConsumeBurnOrCommunityCards() {
        var clock = new Clock();
        var match = fixed(FOUR, FOUR_PLAYER_DECK, () -> {
            if (clock.millis < 0) throw new IllegalStateException("Clock unavailable");
            return clock.getAsLong();
        });
        var before = snapshot(match);
        clock.millis = -1;
        assertThrows(IllegalStateException.class, match.hand().deal()::revealNext);
        assertEquals(before, snapshot(match));
        clock.millis = 500;
        match.hand().deal().revealNext();
        assertEquals(List.of("clubs_a", "diamonds_k", "spades_q"), ids(match.viewFor(null).board()));
    }

    @Test
    public void fourPlayerExampleRevealsOnlyAtEachDealAndKeepsEarlierViewsFrozen() {
        var clock = new Clock();
        clock.millis = 125;
        var match = fixed(FOUR, FOUR_PLAYER_DECK, clock);
        var deal = match.hand().deal();
        var before = match.viewFor(new UUID(11, 5));
        assertEquals(List.of("hearts_10", "diamonds_3"), ids(before.ownCards()));
        assertEquals(List.of("spades_10", "diamonds_8"), ids(deal.hole(37)));
        assertEquals(125, deal.dealtAtMillis());
        assertEquals(List.of(), deal.burned());
        assertEquals(List.of(), deal.board());

        clock.millis = 500;
        deal.revealNext();
        var flop = match.viewFor(null);
        assertEquals(500, deal.dealtAtMillis());
        assertEquals(List.of("clubs_a", "diamonds_k", "spades_q"), ids(flop.board()));
        assertEquals(List.of("spades_5"), ids(deal.burned()));
        clock.millis = 950;
        deal.revealNext();
        assertEquals(950, deal.dealtAtMillis());
        assertEquals(List.of("clubs_a", "diamonds_k", "spades_q", "hearts_j"), ids(deal.board()));
        assertEquals(List.of("spades_5", "clubs_5"), ids(deal.burned()));
        clock.millis = 1090;
        deal.revealNext();
        assertEquals(1090, deal.dealtAtMillis());
        assertEquals(List.of("clubs_a", "diamonds_k", "spades_q", "hearts_j", "clubs_2"), ids(deal.board()));
        assertEquals(List.of("spades_5", "clubs_5", "diamonds_5"), ids(deal.burned()));
        assertEquals(FOUR_PLAYER_DECK.subList(16, 52), deal.remaining());
        assertEquals(30, match.hand().pot());
        assertTrue(before.board().isEmpty());
        assertEquals(3, flop.board().size());
        assertThrows(UnsupportedOperationException.class, before.ownCards()::clear);
        assertThrows(UnsupportedOperationException.class, flop.board()::clear);
        assertThrows(UnsupportedOperationException.class, before.seats()::clear);
        var river = snapshot(match);
        clock.millis++;
        assertThrows(IllegalStateException.class, deal::revealNext);
        assertEquals(river, snapshot(match));
    }

    @Test
    public void everyStreetConservesAll52DistinctCardsAtEveryTableSize() {
        for (int n = 2; n <= 8; n++) {
            var members = IntStream.range(0, n).mapToObj(i -> member(20 + i, i)).toList();
            var match = new HoldemMatch(members, new Random(1104), () -> 0);
            var deal = match.hand().deal();
            int burned = 0;
            for (int visible : List.of(0, 3, 4, 5)) {
                if (visible > 0) deal.revealNext();
                var all = new ArrayList<HoldemCard>();
                for (var member : members) {
                    var hole = deal.hole(member.seatId());
                    assertEquals(2, hole.size());
                    all.addAll(hole);
                }
                assertEquals(visible, deal.board().size());
                assertEquals(burned, deal.burned().size());
                assertEquals(52 - 2 * n - visible - burned, deal.remaining().size());
                all.addAll(deal.board());
                all.addAll(deal.burned());
                all.addAll(deal.remaining());
                assertEquals(52, all.size());
                assertEquals(new HashSet<>(HoldemCard.deck()), new HashSet<>(all));
                burned++;
            }
        }
    }

    @Test
    public void endingEarlyNeverBurnsOrRevealsMoreCards() {
        for (int streets = 0; streets < 3; streets++) {
            var clock = new Clock();
            var match = fixed(FOUR, FOUR_PLAYER_DECK, clock);
            var deal = match.hand().deal();
            for (int i = 0; i < streets; i++) deal.revealNext();
            var previous = snapshot(match);
            deal.close();
            assertEquals(previous.burned(), deal.burned());
            assertEquals(previous.remaining(), deal.remaining());
            assertEquals(previous.table(), match.viewFor(null));
            var closed = snapshot(match);
            clock.millis++;
            assertThrows(IllegalStateException.class, deal::revealNext);
            assertEquals(closed, snapshot(match));
        }
    }

    @Test
    public void eachViewerGetsOnlyTheirTwoCardsAndTheSamePublicBoard() {
        var match = fixed(FOUR, FOUR_PLAYER_DECK, () -> 0);
        for (int revealed : List.of(0, 3, 4, 5)) {
            if (revealed > 0) match.hand().deal().revealNext();
            var outside = match.viewFor(new UUID(99, 5));
            assertEquals(match.viewFor(null), outside);
            assertTrue(outside.ownCards().isEmpty());
            assertEquals(revealed, outside.board().size());
            for (var member : FOUR) {
                var player = match.viewFor(member.playerId());
                var expected = match.hand().deal().hole(member.seatId());
                assertEquals(new HoldemView(outside.handNumber(), outside.handLimit(), outside.dealer(),
                        outside.smallBlind(), outside.bigBlind(), outside.pot(), outside.seats(),
                        outside.board(), expected, Map.of(), Optional.empty(), Optional.empty()), player);
            }
        }
    }

    @Test
    public void replacingOpponentsBurnsAndFutureCardsCannotAffectOwnView() {
        var changed = new ArrayList<>(FOUR_PLAYER_DECK);
        Collections.swap(changed, 1, 2);
        Collections.swap(changed, 8, 12);
        Collections.swap(changed, 13, 15);
        var original = fixed(FOUR, FOUR_PLAYER_DECK, () -> 0);
        var other = fixed(FOUR, changed, () -> 0);
        assertNotEquals(snapshot(original), snapshot(other));
        var viewer = new UUID(11, 5);
        var opponent = new UUID(11, 21);
        assertNotEquals(original.viewFor(opponent), other.viewFor(opponent));
        assertEquals(original.viewFor(viewer), other.viewFor(viewer));
        assertEquals(original.viewFor(null), other.viewFor(null));
        original.hand().deal().revealNext();
        other.hand().deal().revealNext();
        assertEquals(original.viewFor(viewer), other.viewFor(viewer));
        assertEquals(original.viewFor(null), other.viewFor(null));
        original.hand().deal().revealNext();
        other.hand().deal().revealNext();
        assertNotEquals(original.viewFor(viewer), other.viewFor(viewer));
    }

    private static List<String> ids(List<HoldemCard> cards) {
        return cards.stream().map(HoldemCard::id).toList();
    }
}
