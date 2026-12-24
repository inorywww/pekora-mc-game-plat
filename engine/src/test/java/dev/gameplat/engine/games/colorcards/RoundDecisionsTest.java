package dev.gameplat.engine.games.colorcards;

import dev.gameplat.engine.games.colorcards.RoundDecisions.Window;
import dev.gameplat.engine.games.colorcards.card.Card;
import dev.gameplat.engine.games.colorcards.card.StandardDeck;
import dev.gameplat.engine.games.colorcards.card.CardColor;
import dev.gameplat.engine.games.colorcards.rules.SinglePlay;
import dev.gameplat.engine.games.colorcards.rules.PlaySelection;
import dev.gameplat.engine.games.colorcards.rules.TableColors;
import dev.gameplat.engine.room.GameRoom.Member;
import org.junit.Test;

import java.util.List;
import java.util.UUID;

import static org.junit.Assert.*;

public class RoundDecisionsTest {
    private final UUID round = new UUID(1, 0);
    private final UUID a = new UUID(0, 1);
    private final UUID b = new UUID(0, 2);
    private final RoundSeats seats = new RoundSeats(List.of(new Member(a, 3, 0), new Member(b, 1, 2)));
    private final RoundRandom random = RoundRandom.seeded(42, seats.clockwise());
    private final CardZones zones = new CardZones(random);
    private final RoundDecisions decisions = new RoundDecisions(round, seats, zones);
    private final Window window = decisions.open(0);

    @Test
    public void transitionNeverIssuesTokensAndSlowTicksDoNotShortenTheNextWindow() {
        for (long delay : List.of(0L, 8000L)) {
            long[] now = {100};
            var clocked = new RoundDecisions(round, seats, zones, () -> now[0]);
            var old = clocked.open(0);
            assertTrue(clocked.tryAccept(a, old, List.of(), List::isEmpty).isPresent());
            clocked.transition(0, DecisionTimeout.ADVANCE, 900, 0);
            assertTrue(clocked.current().isEmpty());
            assertFalse(clocked.publicTimer().hasDecision());
            now[0] += 899;
            assertTrue(clocked.takeExpired().isEmpty());
            assertTrue(clocked.tryAccept(a, new Window(round, old.number() + 1, 0), List.of(), List::isEmpty).isEmpty());
            now[0] += 1 + delay;
            assertEquals(DecisionTimeout.ADVANCE, clocked.takeExpired().orElseThrow());
            assertTrue(clocked.takeExpired().isEmpty());
            clocked.open(0);
            assertEquals(30000, clocked.remainingMillis());
            assertEquals(2, clocked.publicTimer().windowId());
            assertTrue(clocked.tryAccept(a, old, List.of(), List::isEmpty).isEmpty());
        }
    }

    @Test
    public void rejectsWrongRoundSeatActorAndSequenceBeforeRuleCheck() {
        reject(b, window, List.of());
        reject(new UUID(0, 3), window, List.of());
        reject(a, new Window(new UUID(2, 0), window.number(), 0), List.of());
        reject(b, new Window(round, window.number(), 2), List.of());
        reject(a, new Window(round, window.number() + 1, 0), List.of());
        assertThrows(IllegalStateException.class, () -> decisions.open(2));
        assertEquals(window, decisions.current().orElseThrow());
    }

    @Test
    public void rejectsForeignUnknownAndRepeatedIdsAndPreservesOrderOnSuccess() {
        var mine = zones.draw(0, 2);
        var other = zones.draw(2, 1);
        String first = mine.get(0).id();
        reject(a, window, List.of(first, other.get(0).id()));
        reject(a, window, List.of(first, "unknown"));
        reject(a, window, List.of(first, first));
        assertEquals(mine, zones.hand(0));
        assertEquals(other, zones.hand(2));
        var ids = List.of(mine.get(1).id(), first);
        var expected = List.of(mine.get(1), mine.get(0));
        assertEquals(expected, decisions.tryAccept(a, window, ids, expected::equals).orElseThrow());
        zones.verifyOwnership();
    }

    @Test
    public void replayCannotConsumeAnotherDecisionEvenForSameSeat() {
        assertTrue(decisions.tryAccept(a, window, List.of(), List::isEmpty).isPresent());
        assertTrue(decisions.current().isEmpty());
        reject(a, window, List.of());
        Window next = decisions.open(0);
        assertNotEquals(window, next);
        reject(a, window, List.of());
        assertTrue(decisions.tryAccept(a, next, List.of(), List::isEmpty).isPresent());
    }

    @Test
    public void rejectedPlayLeavesWindowHandsStockAndRandomStreamsUnchanged() {
        RoundRandom control = RoundRandom.seeded(42, seats.clockwise());
        CardZones baseline = new CardZones(control);
        List<Card> hand = zones.draw(0, 7);
        assertEquals(baseline.draw(0, 7), hand);
        // 在剩余牌中固定一张能接首牌的有色顶牌，避免在首牌校验处提前返回。
        Card top = control.initialDeck().stream().skip(7)
                .filter(card -> card.color() != CardColor.NONE)
                .filter(card -> SinglePlay.matches(card, TableColors.opening(card), hand.get(0), false))
                .findFirst().orElseThrow();
        int count = control.initialDeck().indexOf(top) - hand.size() + 1;
        for (CardZones state : List.of(zones, baseline)) {
            state.draw(2, count);
            state.beginPlay(2, List.of(top));
            state.settleOnTop(top);
        }
        // 七张不可能构成合法组合，走实际出牌校验而非伪造返回结果。
        var ids = hand.stream().map(Card::id).toList();
        assertTrue(decisions.tryAccept(a, window, ids, cards ->
                PlaySelection.evaluate(top, TableColors.opening(top), false, hand, cards).canSubmit()).isEmpty());
        assertEquals(window, decisions.current().orElseThrow());
        assertEquals(baseline.top(), zones.top());
        assertEquals(hand, zones.hand(0));
        assertEquals(baseline.hand(2), zones.hand(2));
        assertEquals(baseline.draw(2, 124), zones.draw(2, 124));
        assertEquals(control.reshuffle(StandardDeck.cards()), random.reshuffle(StandardDeck.cards()));
        for (int i = 0; i < 12; i++) assertEquals(control.nextLightningColor(), random.nextLightningColor());
        zones.verifyOwnership();
    }

    @Test
    public void rejectsInconsistentHandsAndUnknownSeat() {
        CardZones wrong = new CardZones(RoundRandom.seeded(42, List.of(0, 1)));
        assertThrows(IllegalArgumentException.class, () -> new RoundDecisions(round, seats, wrong));
        assertThrows(IllegalArgumentException.class, () -> decisions.open(1));
    }

    private void reject(UUID actor, Window request, List<String> ids) {
        var before = decisions.current();
        assertTrue(decisions.tryAccept(actor, request, ids, cards -> {
            throw new AssertionError("Invalid request reached rule evaluation");
        }).isEmpty());
        assertEquals(before, decisions.current());
    }
}
