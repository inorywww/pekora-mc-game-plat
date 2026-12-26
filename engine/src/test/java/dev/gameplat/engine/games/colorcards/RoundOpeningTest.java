package dev.gameplat.engine.games.colorcards;

import dev.gameplat.engine.games.colorcards.card.Card;
import dev.gameplat.engine.games.colorcards.card.CardKind;
import dev.gameplat.engine.games.colorcards.card.StandardDeck;
import dev.gameplat.engine.games.colorcards.rules.TableColors;
import dev.gameplat.engine.room.GameRoom.Member;
import org.junit.Test;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.UUID;

import static dev.gameplat.engine.games.colorcards.card.CardColor.NONE;
import static dev.gameplat.engine.games.colorcards.card.CardKind.*;
import static org.junit.Assert.*;

public class RoundOpeningTest {
    private static final UUID ROUND = new UUID(1, 0);
    private static final List<Member> MEMBERS = List.of(
            new Member(new UUID(0, 1), 3, 0), new Member(new UUID(0, 2), 1, 2),
            new Member(new UUID(0, 3), 0, 1), new Member(new UUID(0, 4), 2, 3));

    @Test
    public void dealsSevenPassesClockwiseFromFirstAcrossGaps() {
        for (int count = 2; count <= 4; count++) {
            RoundSeats seats = new RoundSeats(MEMBERS.subList(0, count));
            List<Integer> order = switch (count) {
                case 2 -> List.of(2, 0);
                case 3 -> List.of(2, 0, 1);
                default -> List.of(2, 3, 0, 1);
            };
            List<Card> deck = withOpening(count, NUMBER);
            RoundOpening start = RoundOpening.deal(ROUND, seats, scripted(seats, deck));
            for (int offset = 0; offset < count; offset++) {
                List<Card> expected = new ArrayList<>();
                for (int pass = 0; pass < 7; pass++) expected.add(deck.get(pass * count + offset));
                assertEquals(expected, start.zones().hand(order.get(offset)));
            }
            Card top = deck.get(7 * count);
            assertEquals(top, start.zones().top().orElseThrow());
            assertEquals(TableColors.opening(top), start.colors());
            assertEquals(NUMBER, top.kind());
            assertEquals(2, start.firstSeat());
            assertTrue(start.decisions().current().isEmpty());
            assertEquals(List.of(deck.get(7 * count + 1)), start.zones().draw(2, 1));
            start.zones().verifyOwnership();
        }
    }

    @Test
    public void allFourColoredActionsWaitForOpeningRules() {
        RoundSeats seats = new RoundSeats(MEMBERS.subList(0, 2));
        for (CardKind kind : List.of(REVERSE, SKIP, DRAW_TWO, CLEAR_COLOR)) {
            List<Card> deck = withOpening(2, kind);
            RoundOpening start = RoundOpening.deal(ROUND, seats, scripted(seats, deck));
            assertEquals(kind, start.zones().top().orElseThrow().kind());
            assertTrue(start.decisions().current().isEmpty());
            assertEquals(deck.get(14), start.zones().top().orElseThrow());
            assertEquals(TableColors.opening(deck.get(14)), start.colors());
            assertEquals(7, start.zones().hand(0).size());
            assertEquals(7, start.zones().hand(2).size());
            start.zones().verifyOwnership();
        }
    }

    @Test
    public void colorlessOpeningReshufflesEntireUndealtStockUntilColored() {
        RoundSeats seats = new RoundSeats(MEMBERS.subList(0, 2));
        for (var version : StandardDeck.values()) {
            for (Card card : version.contents()) {
                if (card.color() == NONE) checkReshuffle(seats, version, card);
            }
        }
    }

    private static void checkReshuffle(RoundSeats seats, StandardDeck version, Card opening) {
        var deck = new ArrayList<>(version.contents());
        Collections.swap(deck, deck.indexOf(opening), 14);
        var ids = deck.stream().map(Card::id).toList();
        var control = RoundRandom.scripted(19, seats.clockwise(), ids, 2, List.of(), version);
        List<Card> stock = deck.subList(14, deck.size());
        do {
            stock = control.reshuffle(stock);
        } while (stock.get(0).color() == NONE);

        var random = RoundRandom.scripted(19, seats.clockwise(), ids, 2, List.of(), version);
        var start = RoundOpening.deal(ROUND, seats, random);
        var zones = start.zones();
        assertEquals(version, zones.deck);
        assertEquals(stock.get(0), zones.top().orElseThrow());
        assertNotEquals(NONE, start.colors().current());
        assertEquals(7, zones.handSize(0));
        assertEquals(7, zones.handSize(2));
        assertEquals(1, zones.discardPileSize());
        assertEquals(deck.size() - 15, zones.stockSize());
        var rest = zones.draw(0, deck.size());
        assertEquals(stock.subList(1, stock.size()), rest);
        assertTrue(rest.contains(opening));
        zones.verifyOwnership();
    }

    @Test
    public void seededOpeningUsesRandomFirstSeatAndIsRepeatable() {
        RoundSeats seats = new RoundSeats(MEMBERS);
        for (long seed : List.of(1L, 42L, 73L, 1234L)) {
            RoundRandom random = RoundRandom.seeded(seed, seats.clockwise());
            RoundOpening a = RoundOpening.deal(ROUND, seats, random);
            RoundOpening b = RoundOpening.deal(ROUND, seats, RoundRandom.seeded(seed, seats.clockwise()));
            assertEquals(random.firstSeat(), a.firstSeat());
            assertEquals(a.firstSeat(), b.firstSeat());
            assertEquals(random.initialDeck().get(0), a.zones().hand(a.firstSeat()).get(0));
            for (int seat : seats.clockwise()) assertEquals(a.zones().hand(seat), b.zones().hand(seat));
            assertEquals(a.zones().top(), b.zones().top());
            assertEquals(a.decisions().current(), b.decisions().current());
            a.zones().verifyOwnership();
        }
    }

    @Test
    public void openingCannotBeRevealedTwice() {
        RoundSeats seats = new RoundSeats(MEMBERS);
        CardZones zones = RoundOpening.deal(ROUND, seats, scripted(seats, withOpening(4, NUMBER))).zones();
        var top = zones.top();
        assertThrows(IllegalStateException.class, zones::revealOpening);
        assertEquals(top, zones.top());
        zones.verifyOwnership();
    }

    private static RoundRandom scripted(RoundSeats seats, List<Card> deck) {
        return RoundRandom.scripted(19, seats.clockwise(), deck.stream().map(Card::id).toList(), 2, List.of());
    }

    private static List<Card> withOpening(int players, CardKind kind) {
        List<Card> deck = new ArrayList<>(StandardDeck.cards());
        Card target = deck.stream().filter(card -> card.kind() == kind).findFirst().orElseThrow();
        Collections.swap(deck, deck.indexOf(target), players * 7);
        return deck;
    }
}
