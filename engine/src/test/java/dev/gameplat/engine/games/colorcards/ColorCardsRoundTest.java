package dev.gameplat.engine.games.colorcards;

import dev.gameplat.engine.games.colorcards.RoundDecisions.Window;
import dev.gameplat.engine.games.colorcards.card.Card;
import dev.gameplat.engine.games.colorcards.card.CardKind;
import dev.gameplat.engine.games.colorcards.card.StandardDeck;
import dev.gameplat.engine.games.colorcards.rules.TableColors;
import dev.gameplat.engine.room.GameRoom.Member;
import org.junit.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static dev.gameplat.engine.games.colorcards.ColorCardsRound.Result.*;
import static dev.gameplat.engine.games.colorcards.card.Card.NO_NUMBER;
import static dev.gameplat.engine.games.colorcards.card.CardColor.*;
import static dev.gameplat.engine.games.colorcards.card.CardKind.*;
import static org.junit.Assert.*;

public class ColorCardsRoundTest {
    private static final UUID A = new UUID(0, 1);
    private static final UUID B = new UUID(0, 2);
    private static final Card BLUE_FIVE = new Card(BLUE, NUMBER, 5, 1);
    private static final Card SECOND_FIVE = new Card(RED, NUMBER, 5, 2);
    private static final Card OPENING = red(7);

    @Test
    public void rejectedRequestsKeepHandsWindowAndTopThenOrderedPlayChangesColor() {
        var round = start(red(4), red(5), BLUE_FIVE, OPENING);
        Window window = round.current().orElseThrow();
        var before = round.hand(2);
        assertEquals(REJECTED, play(round, B, red(5)));
        assertEquals(REJECTED, play(round, A, red(8)));
        assertEquals(REJECTED, play(round, A, BLUE_FIVE, red(5)));
        assertEquals(REJECTED, play(round, A, red(0), red(1)));
        assertEquals(REJECTED, play(round, A, red(5), red(5)));
        assertEquals(REJECTED, play(round, A));
        assertEquals(before, round.hand(2));
        assertEquals(OPENING, round.top());
        assertEquals(window, round.current().orElseThrow());

        assertEquals(PLAYED, play(round, A, red(5), BLUE_FIVE));
        assertEquals(BLUE_FIVE, round.top());
        assertEquals(new TableColors(BLUE, BLUE), round.colors());
        assertEquals(5, round.hand(2).size());
        assertEquals(0, round.current().orElseThrow().seat());
        assertEquals(REJECTED, round.play(A, window, List.of(red(0).id())));
        round.verifyOwnership();
    }

    @Test
    public void pairGoesDirectlyToZeroAndFreezesRound() {
        var round = start(red(4), red(5), BLUE_FIVE, OPENING);
        Window old = round.current().orElseThrow();
        assertEquals(PLAYED, play(round, A, red(0), red(1), red(2), red(3), red(4)));
        assertEquals(red(4), round.top());
        assertEquals(PLAYED, play(round, B, red(8)));
        Window closing = round.current().orElseThrow();
        assertEquals(REJECTED, round.play(A, old, List.of(red(5).id())));
        assertEquals(WON, play(round, A, red(5), BLUE_FIVE));
        assertEquals(REJECTED, round.play(A, closing, List.of(red(5).id(), BLUE_FIVE.id())));
        assertEquals(REJECTED, round.play(B, new Window(old.roundId(), closing.number() + 1, 0),
                List.of(red(9).id())));
        assertEquals(2, round.winner().orElseThrow());
        assertTrue(round.current().isEmpty());
        assertTrue(round.hand(2).isEmpty());
        assertEquals(6, round.hand(0).size());
        assertEquals(BLUE_FIVE, round.top());
        assertEquals(new TableColors(BLUE, BLUE), round.colors());
        round.verifyOwnership();
    }

    @Test
    public void combinationAnnouncesOnceAndEveryShieldDeckKindCanFinishWithoutEffects() {
        for (CardKind kind : StandardDeck.CURRENT.contents().stream().map(Card::kind).distinct().toList()) {
            Card last = switch (kind) {
                case NUMBER -> red(6);
                case WILD, WILD_DRAW_FOUR, SHIELD, LIGHTNING -> new Card(NONE, kind, NO_NUMBER, 1);
                default -> new Card(RED, kind, NO_NUMBER, 1);
            };
            var round = start(red(5), SECOND_FIVE, last, OPENING);
            assertEquals(PLAYED, play(round, A, red(3), red(2), red(1), red(0)));
            assertEquals(PLAYED, play(round, B, red(8)));
            assertEquals(ANNOUNCE_ONE, play(round, A, SECOND_FIVE, red(5)));
            assertEquals(List.of(last), round.hand(2));
            assertTrue(round.winner().isEmpty());
            assertEquals(PLAYED, play(round, B, red(9)));
            var opponent = round.hand(0);
            assertEquals(kind.name(), WON, play(round, A, last));
            assertEquals(2, round.winner().orElseThrow());
            assertEquals(last, round.top());
            assertEquals(opponent, round.hand(0));
            assertTrue(round.pendingEffect().isEmpty());
            assertTrue(round.current().isEmpty());
            round.verifyOwnership();
        }
    }

    @Test
    public void singleCardAlsoAnnouncesAndLeavesNextDecisionOpen() {
        var round = start(red(4), red(5), BLUE_FIVE, OPENING);
        play(round, A, red(0), red(1), red(2), red(3), red(4));
        play(round, B, red(8));
        assertEquals(ANNOUNCE_ONE, play(round, A, red(5)));
        assertEquals(0, round.current().orElseThrow().seat());
        assertEquals(List.of(BLUE_FIVE), round.hand(2));
    }

    @Test
    public void openingDrawTwoTargetsFirstSeatWhilePlayedDrawTwoTargetsNext() {
        Card drawTwo = new Card(RED, DRAW_TWO, NO_NUMBER, 1);
        var opening = start(red(4), red(5), BLUE_FIVE, drawTwo);
        assertEquals(2, opening.penaltyAmount());
        assertEquals(7, opening.handSize(2));
        time.finish(opening);
        assertEquals(0, opening.penaltyAmount());
        assertEquals(9, opening.handSize(2));
        time.finish(opening);
        assertEquals(0, opening.current().orElseThrow().seat());
        assertEquals(REJECTED, play(opening, A, red(0)));
        var round = start(red(4), red(5), drawTwo, OPENING);
        Window request = round.current().orElseThrow();
        assertEquals(EFFECT_PENDING, play(round, A, drawTwo));
        assertEquals(2, round.penaltyAmount());
        time.finish(round);
        assertEquals(0, round.penaltyAmount());
        assertEquals(9, round.handSize(0));
        time.finish(round);
        assertEquals(2, round.current().orElseThrow().seat());
        assertEquals(REJECTED, round.play(A, request, List.of(red(0).id())));
        round.verifyOwnership();
    }

    private static Card red(int number) {
        return new Card(RED, NUMBER, number, 1);
    }

    private static ColorCardsRound.Result play(ColorCardsRound round, UUID actor, Card... cards) {
        return round.play(actor, round.current().orElseThrow(), List.of(cards).stream().map(Card::id).toList());
    }

    private final RoundFixture.Time time = new RoundFixture.Time();

    private ColorCardsRound start(Card fifth, Card sixth, Card seventh, Card opening) {
        var seats = new RoundSeats(List.of(new Member(B, 3, 0), new Member(A, 1, 2)));
        List<Card> order = new ArrayList<>();
        List<Card> a = List.of(red(0), red(1), red(2), red(3), fifth, sixth, seventh);
        List<Card> b = List.of(red(8), red(9), blue(0), blue(1), blue(2), blue(3), blue(4));
        for (int i = 0; i < 7; i++) {
            order.add(a.get(i));
            order.add(b.get(i));
        }
        order.add(opening);
        for (Card card : StandardDeck.CURRENT.contents()) {
            if (!order.contains(card)) order.add(card);
        }
        var random = RoundRandom.scripted(42, seats.clockwise(), order.stream().map(Card::id).toList(), 2, List.of(),
                StandardDeck.CURRENT);
        return RoundFixture.prepared(new UUID(1, 1), seats, random, time);
    }

    private static Card blue(int number) {
        return new Card(BLUE, NUMBER, number, 1);
    }
}
