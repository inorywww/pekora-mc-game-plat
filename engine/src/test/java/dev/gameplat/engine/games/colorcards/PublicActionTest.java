package dev.gameplat.engine.games.colorcards;

import dev.gameplat.engine.games.colorcards.card.CardKind;
import dev.gameplat.engine.games.colorcards.event.PublicAction;
import dev.gameplat.engine.games.colorcards.event.PublicAction.*;
import org.junit.Test;

import java.util.ArrayList;
import java.util.List;

import static dev.gameplat.engine.games.colorcards.ColorCardsRound.Result.*;
import static dev.gameplat.engine.games.colorcards.RoundFixture.*;
import static dev.gameplat.engine.games.colorcards.card.CardColor.*;
import static org.junit.Assert.*;

public class PublicActionTest {
    @Test
    public void identicalFacesHideCopyAndOtherHands() {
        var first = start(List.of(A, B), List.of("red/5/1", "red/6/1"));
        var second = start(List.of(A, B), List.of("red/5/2", "red/7/1"));
        assertEquals(PLAYED, play(first, A, "red/5/1"));
        assertEquals(PLAYED, play(second, A, "red/5/2"));
        assertNotEquals(first.top().id(), second.top().id());
        var face = Played.fromRevealed(A.seatId(), first.top());
        assertEquals(new Played(A.seatId(), RED, CardKind.NUMBER, 5), face);
        assertEquals(face, Played.fromRevealed(A.seatId(), second.top()));
    }

    @Test
    public void drawDoesNotIdentifyReceivedCardOrNextCard() {
        assertEquals(draw("blue/8/1", "green/7/1"), draw("green/7/1", "blue/8/1"));
    }

    private PublicAction draw(String next, String after) {
        var round = start(List.of(A, B), List.of("red/1/1", "red/2/1"), next, after);
        var events = new ArrayList<Event>();
        assertEquals(KEPT, round.collect(events, () -> round.draw(A.playerId(), round.current().orElseThrow())));
        assertTrue(round.hand(A.seatId()).stream().anyMatch(card -> card.id().equals(next)));
        assertEquals(List.of(new Drew(A.seatId(), 1)), events);
        return new PublicAction(events);
    }

    @Test
    public void clearKeepsOnlyPublicFaceAndTotalInOrder() {
        var action = clear("red/1/1");
        assertEquals(clear("red/7/1"), action);
        assertEquals(List.of(new Played(A.seatId(), RED, CardKind.CLEAR_COLOR, -1),
                new Cleared(A.seatId(), 2)), action.events());
        assertThrows(UnsupportedOperationException.class, () -> action.events().clear());
    }

    private PublicAction clear(String hidden) {
        var round = start(List.of(A, B), List.of("red/clear_color/1", "red/6/1", hidden, "blue/0/1",
                "green/1/1", "blue/1/1", "green/2/1", "blue/2/1", "green/3/1", "blue/3/1",
                "green/4/1", "blue/4/1", "green/5/1"));
        var events = new ArrayList<Event>();
        assertEquals(PLAYED, round.collect(events, () -> play(round, A, "red/clear_color/1")));
        var action = new PublicAction(events);
        events.clear();
        return action;
    }

    @Test
    @SuppressWarnings({"unchecked", "rawtypes"})
    public void rejectsPrivatePayloadsEvenThroughRawLists() {
        var round = start(List.of(A, B), List.of("red/1/1"));
        var hand = round.hand(A.seatId());
        for (Object payload : List.of(hand, hand.get(0), hand.get(0).id(), A.playerId())) {
            assertThrows(IllegalArgumentException.class, () -> new PublicAction((List) List.of(payload)));
        }
    }

    @Test
    public void rejectsInvalidSeatsCountsAndFaces() {
        assertThrows(IllegalArgumentException.class, () -> new Drew(-1, 1));
        assertThrows(IllegalArgumentException.class, () -> new Drew(0, 0));
        assertThrows(IllegalArgumentException.class, () -> new Cleared(0, -1));
        assertThrows(IllegalArgumentException.class, () -> new Played(0, NONE, CardKind.NUMBER, 3));
        assertThrows(IllegalArgumentException.class, () -> new Played(0, RED, CardKind.SKIP, 3));
    }
}
