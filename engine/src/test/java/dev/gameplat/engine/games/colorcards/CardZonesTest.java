package dev.gameplat.engine.games.colorcards;

import dev.gameplat.engine.games.colorcards.card.Card;
import dev.gameplat.engine.games.colorcards.card.CardKind;
import dev.gameplat.engine.games.colorcards.card.StandardDeck;
import dev.gameplat.engine.games.colorcards.event.PublicAction;
import org.junit.Test;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;

import static org.junit.Assert.*;

public class CardZonesTest {
    private final List<Card> deck = StandardDeck.cards();
    private final RoundRandom random = RoundRandom.scripted(7, List.of(3, 1),
            deck.stream().map(Card::id).toList(), 1, List.of());
    private final CardZones zones = new CardZones(random);

    @Test
    public void drawsFiveThenSevenWithoutRecyclingTop() {
        zones.verifyOwnership();
        zones.draw(3, deck.size() - 5);
        for (Card card : deck.subList(0, 8)) {
            zones.beginPlay(3, List.of(card));
            zones.settleOnTop(card);
        }
        zones.verifyOwnership();
        var events = new ArrayList<PublicAction.Event>();
        List<Card> drawn = zones.draw(1, 12, events::add);
        assertEquals(List.of(new PublicAction.Drew(1, 5), new PublicAction.Recycled(7),
                new PublicAction.Drew(1, 7)), events);
        assertEquals(deck.subList(deck.size() - 5, deck.size()), drawn.subList(0, 5));
        assertEquals(new HashSet<>(deck.subList(0, 7)), new HashSet<>(drawn.subList(5, 12)));
        assertEquals(drawn, zones.hand(1));
        assertEquals(deck.get(7), zones.top().orElseThrow());
        assertFalse(zones.canDraw());
        zones.verifyOwnership();
    }

    @Test
    public void shortDrawExcludesPendingCardsAndActiveLightning() {
        List<Card> hand = zones.draw(3, deck.size());
        Card bolt = find(hand, CardKind.LIGHTNING);
        Card clear = find(hand, CardKind.CLEAR_COLOR);
        Card number = hand.stream().filter(c -> c.kind() == CardKind.NUMBER && c.color() == clear.color())
                .findFirst().orElseThrow();
        Card pending = find(hand, CardKind.DRAW_TWO);
        zones.beginPlay(3, List.of(clear, number));
        zones.settleOnTop(clear);
        zones.discard(number);
        zones.beginPlay(3, List.of(bolt));
        zones.placeLightning(bolt);
        zones.beginPlay(3, List.of(pending));
        zones.verifyOwnership();

        var events = new ArrayList<PublicAction.Event>();
        assertEquals(List.of(number), zones.draw(1, 12, events::add));
        assertEquals(List.of(new PublicAction.Recycled(1), new PublicAction.Drew(1, 1)), events);
        assertEquals(clear, zones.top().orElseThrow());
        assertEquals(bolt, zones.lightning().orElseThrow());
        events.clear();
        assertTrue(zones.draw(1, 1, events::add).isEmpty());
        assertTrue(events.isEmpty());
        zones.verifyOwnership();

        zones.expireLightning();
        assertTrue(zones.lightning().isEmpty());
        assertEquals(List.of(bolt), zones.draw(1, 2));
        zones.settleOnTop(pending);
        assertEquals(List.of(clear), zones.draw(1, 2));
        zones.verifyOwnership();
    }

    @Test
    public void exactDrawWaitsForNextRequestAndRecyclesTheWholeDiscardPool() {
        zones.draw(3, deck.size() - 1);
        for (Card card : deck.subList(0, 5)) {
            zones.beginPlay(3, List.of(card));
            zones.settleOnTop(card);
        }
        var events = new ArrayList<PublicAction.Event>();
        zones.draw(1, 1, events::add);
        assertEquals(List.of(new PublicAction.Drew(1, 1)), events);
        events.clear();
        zones.draw(1, 1, events::add);
        assertEquals(List.of(new PublicAction.Recycled(4), new PublicAction.Drew(1, 1)), events);
        assertEquals(3, zones.stockSize());
        zones.verifyOwnership();
    }

    @Test
    public void rejectsInvalidTransfersBeforeChangingOwnership() {
        List<Card> mine = zones.draw(3, 2);
        Card first = mine.get(0);
        Card other = zones.draw(1, 1).get(0);
        assertThrows(IllegalArgumentException.class, () -> zones.beginPlay(3, List.of(first, other)));
        assertThrows(IllegalArgumentException.class, () -> zones.beginPlay(3, List.of(first, first)));
        assertThrows(IllegalArgumentException.class, () -> zones.draw(2, 1));
        assertThrows(IllegalArgumentException.class, () -> zones.draw(3, -1));
        assertThrows(UnsupportedOperationException.class, zones.hand(3)::clear);
        assertEquals(mine, zones.hand(3));
        assertEquals(List.of(deck.get(3)), zones.draw(1, 1));
        zones.beginPlay(3, mine);
        zones.discard(first);
        assertThrows(IllegalStateException.class, () -> zones.discard(first));
        zones.settleOnTop(mine.get(1));
        zones.verifyOwnership();
    }

    @Test
    public void secondLightningCannotReplaceActiveCard() {
        List<Card> bolts = zones.draw(3, deck.size()).stream().filter(c -> c.kind() == CardKind.LIGHTNING).toList();
        assertEquals(4, bolts.size());
        zones.beginPlay(3, bolts.subList(0, 2));
        zones.placeLightning(bolts.get(0));
        assertThrows(IllegalStateException.class, () -> zones.placeLightning(bolts.get(1)));
        assertEquals(bolts.get(0), zones.lightning().orElseThrow());
        zones.expireLightning();
        zones.placeLightning(bolts.get(1));
        assertEquals(List.of(bolts.get(0)), zones.draw(1, 2));
        zones.verifyOwnership();
    }

    @Test
    public void repeatedRecyclingNeverLosesOrDuplicatesCards() {
        zones.draw(3, deck.size());
        for (int i = 0; i < 20; i++) {
            int seat = i % 2 == 0 ? 3 : 1;
            for (Card card : zones.hand(seat)) {
                zones.beginPlay(seat, List.of(card));
                zones.settleOnTop(card);
            }
            assertEquals(deck.size() - 1, zones.draw(seat == 3 ? 1 : 3, deck.size()).size());
            zones.verifyOwnership();
        }
    }

    private static Card find(List<Card> cards, CardKind kind) {
        return cards.stream().filter(c -> c.kind() == kind).findFirst().orElseThrow();
    }
}
