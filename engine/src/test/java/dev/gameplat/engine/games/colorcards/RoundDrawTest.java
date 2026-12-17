package dev.gameplat.engine.games.colorcards;

import dev.gameplat.engine.games.colorcards.card.Card;
import dev.gameplat.engine.games.colorcards.card.StandardDeck;
import dev.gameplat.engine.room.GameRoom.Member;
import org.junit.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static dev.gameplat.engine.games.colorcards.ColorCardsRound.Result.*;
import static org.junit.Assert.*;

public class RoundDrawTest {
    private static final UUID A = new UUID(0, 1);
    private static final UUID B = new UUID(0, 2);

    @Test
    public void onlyNewCopyCanBePlayedAndOldRequestsCannotConsumeChoice() {
        var round = start("red/0/2");
        var before = round.current().orElseThrow();
        var hand = round.hand(2);
        assertEquals(REJECTED, round.keep(A, before));
        assertEquals(REJECTED, round.draw(B, before));
        assertEquals(DRAW_CHOICE, round.draw(A, before));
        var choice = round.current().orElseThrow();
        assertEquals(2, choice.seat());
        assertNotEquals(before, choice);
        assertEquals("red/0/2", round.drawnChoice().orElseThrow().id());
        assertEquals(REJECTED, round.draw(A, choice));
        assertEquals(REJECTED, round.keep(A, before));
        assertEquals(REJECTED, round.keep(B, choice));
        assertEquals(REJECTED, round.play(A, before, List.of("red/0/2")));
        assertEquals(REJECTED, round.play(A, choice, List.of("red/0/1")));
        assertEquals(REJECTED, round.play(A, choice, List.of("red/0/2", "red/0/1")));
        assertEquals(REJECTED, round.play(A, choice, List.of("red/0/2", "red/1/1", "red/2/1")));
        assertEquals(choice, round.current().orElseThrow());
        assertEquals(8, round.hand(2).size());
        assertEquals(PLAYED, round.play(A, choice, List.of("red/0/2")));
        assertEquals(hand, round.hand(2));
        assertEquals("red/0/2", round.top().id());
        assertTrue(round.drawnChoice().isEmpty());
        assertEquals(0, round.current().orElseThrow().seat());
        round.verifyOwnership();
    }

    @Test
    public void keepingPlayableCardEndsTurnAndRestoresNormalPlayNextTurn() {
        var round = start("green/7/1");
        var top = round.top();
        assertEquals(DRAW_CHOICE, round.draw(A, round.current().orElseThrow()));
        var choice = round.current().orElseThrow();
        Card drawn = round.drawnChoice().orElseThrow();
        assertEquals(KEPT, round.keep(A, choice));
        assertEquals(REJECTED, round.keep(A, choice));
        assertTrue(round.hand(2).contains(drawn));
        assertEquals(top, round.top());
        assertTrue(round.drawnChoice().isEmpty());
        assertEquals(PLAYED, playRed(round, B, 8));
        assertEquals(PLAYED, playRed(round, A, 1));
        round.verifyOwnership();
    }

    @Test
    public void unplayableDrawAutomaticallyPassesEvenWithPlayableOldCards() {
        var round = start("green/1/1");
        var old = round.current().orElseThrow();
        assertEquals(KEPT, round.draw(A, old));
        assertEquals(0, round.current().orElseThrow().seat());
        assertTrue(round.drawnChoice().isEmpty());
        assertEquals("green/1/1", round.hand(2).get(7).id());
        assertEquals(REJECTED, round.play(A, old, List.of("red/1/1")));
        assertEquals("red/7/1", round.top().id());
        round.verifyOwnership();
    }

    @Test
    public void drawnSpecialCardEntersEffectResolutionWithoutAllowingAnotherDraw() {
        var round = start("none/wild/1");
        assertEquals(DRAW_CHOICE, round.draw(A, round.current().orElseThrow()));
        var choice = round.current().orElseThrow();
        assertEquals(EFFECT_PENDING, round.play(A, choice, List.of("none/wild/1")));
        assertTrue(round.drawnChoice().isEmpty());
        assertEquals(REJECTED, round.draw(A, choice));
        var colorWindow = round.current().orElseThrow();
        assertNotEquals(choice, colorWindow);
        assertEquals(choice.seat(), colorWindow.seat());
        assertTrue(round.awaitingColor());
        round.verifyOwnership();
    }

    @Test
    public void twoPlayerNumberRoundFromDealToWinWithBothDrawPaths() {
        var round = start("red/0/2", "green/1/1");
        assertEquals(DRAW_CHOICE, round.draw(A, round.current().orElseThrow()));
        assertEquals(PLAYED, round.play(A, round.current().orElseThrow(), List.of("red/0/2")));
        assertEquals(KEPT, round.draw(B, round.current().orElseThrow()));
        assertEquals(PLAYED, playRed(round, A, 0, 1, 2, 3, 4));
        assertEquals(PLAYED, playRed(round, B, 8));
        assertEquals(ANNOUNCE_ONE, playRed(round, A, 5));
        assertEquals(PLAYED, playRed(round, B, 9));
        var last = round.current().orElseThrow();
        assertEquals(WON, playRed(round, A, 6));
        assertEquals(2, round.winner().orElseThrow());
        assertEquals(REJECTED, round.draw(A, last));
        assertEquals(REJECTED, round.keep(A, last));
        assertTrue(round.current().isEmpty());
        assertTrue(round.hand(2).isEmpty());
        assertEquals(6, round.hand(0).size());
        round.verifyOwnership();
    }

    private static ColorCardsRound.Result playRed(ColorCardsRound round, UUID actor, int... numbers) {
        List<String> ids = new ArrayList<>();
        for (int n : numbers) ids.add("red/" + n + "/1");
        return round.play(actor, round.current().orElseThrow(), ids);
    }

    private static ColorCardsRound start(String... draws) {
        var seats = new RoundSeats(List.of(new Member(A, 1, 2), new Member(B, 3, 0)));
        // 每行一轮发牌，A 起手红 0～6，B 持红 8、9 和蓝 0～4。
        var ids = new ArrayList<>(List.of(
                "red/0/1", "red/8/1",
                "red/1/1", "red/9/1",
                "red/2/1", "blue/0/1",
                "red/3/1", "blue/1/1",
                "red/4/1", "blue/2/1",
                "red/5/1", "blue/3/1",
                "red/6/1", "blue/4/1",
                "red/7/1"));
        ids.addAll(List.of(draws));
        for (Card card : StandardDeck.cards()) {
            if (!ids.contains(card.id())) ids.add(card.id());
        }
        var random = RoundRandom.scripted(42, seats.clockwise(), ids, 2, List.of());
        return new ColorCardsRound(new UUID(1, 1), seats, random);
    }
}
