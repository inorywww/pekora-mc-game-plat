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
    public void playableDrawEndsTurnAndRejectsOldRequests() {
        var round = start("red/0/2");
        var before = round.current().orElseThrow();
        assertEquals(REJECTED, round.draw(B, before));
        assertEquals(KEPT, round.draw(A, before));
        var next = round.current().orElseThrow();
        assertEquals(0, next.seat());
        assertEquals(before.number() + 1, next.number());
        assertEquals("red/0/2", round.hand(2).get(7).id());
        assertEquals(REJECTED, round.draw(A, before));
        assertEquals(REJECTED, round.keep(B, next));
        assertEquals(REJECTED, round.play(A, before, List.of("red/0/2")));
        assertEquals(REJECTED, round.play(A, next, List.of("red/0/2")));
        assertEquals(next, round.current().orElseThrow());
        assertEquals(PLAYED, playRed(round, B, 8));
        assertEquals(PLAYED, round.play(A, round.current().orElseThrow(), List.of("red/0/2")));
        round.verifyOwnership();
    }

    @Test
    public void consecutiveBlockedSeatsDrawOnceEachEvenWhenNewCardsMatch() {
        var members = List.of(RoundFixture.A, RoundFixture.B, RoundFixture.C);
        List<String> prefix = new ArrayList<>();
        for (int n = 0; n < 7; n++) {
            prefix.add("blue/" + n + "/1");
            prefix.add("green/" + n + "/1");
            prefix.add("red/" + n + "/1");
        }
        var time = new RoundFixture.Time();
        var round = time.start(members, prefix, "red/7/1", "none/wild/1");
        assertEquals(RoundFixture.A.seatId(), round.turn().seat());
        assertTrue(round.automatic());
        assertEquals(7, round.handSize(RoundFixture.A.seatId()));
        assertEquals(7, round.handSize(RoundFixture.B.seatId()));
        time.now = 2999;
        assertFalse(round.tick());
        time.now++;
        assertTrue(round.tick());
        assertEquals(RoundFixture.B.seatId(), round.turn().seat());
        assertFalse(round.tick());
        assertEquals(3000, round.remainingMillis());
        time.finish(round);
        assertEquals(3, round.turn().number());
        assertEquals(4, round.current().orElseThrow().number()); // 准备、两次自动响应、正常出牌。
        assertEquals(RoundFixture.C.seatId(), round.turn().seat());
        assertEquals("red/7/1", round.hand(2).get(7).id());
        assertEquals("none/wild/1", round.hand(0).get(7).id());
        assertEquals(7, round.hand(1).size());
        round.verifyOwnership();
    }

    @Test
    public void blockedLapDrawsUntilFirstPlayableSeatWithoutFalseStalemate() {
        var prefix = new ArrayList<String>();
        for (int n = 0; n < 7; n++) {
            prefix.add("blue/" + n + "/1");
            prefix.add("green/" + n + "/1");
        }
        var time = new RoundFixture.Time();
        var round = time.start(List.of(RoundFixture.A, RoundFixture.B), prefix,
                "yellow/0/1", "red/4/1", "yellow/1/1");
        time.finish(round);
        assertEquals(9000, time.now);
        assertFalse(round.stalemate());
        assertEquals(4, round.turn().number());
        assertEquals(0, round.current().orElseThrow().seat());
        assertEquals(9, round.handSize(2));
        assertEquals(8, round.handSize(0));
        assertEquals("red/4/1", round.hand(0).get(7).id());
        round.verifyOwnership();
    }

    @Test
    public void unplayableDrawAutomaticallyPassesEvenWithPlayableOldCards() {
        var round = start("green/1/1");
        var old = round.current().orElseThrow();
        assertEquals(KEPT, round.draw(A, old));
        assertEquals(0, round.current().orElseThrow().seat());
        assertEquals("green/1/1", round.hand(2).get(7).id());
        assertEquals(REJECTED, round.play(A, old, List.of("red/1/1")));
        assertEquals("red/7/1", round.top().id());
        round.verifyOwnership();
    }

    @Test
    public void drawnWildDoesNotOpenColorSelection() {
        var round = start("none/wild/1");
        assertEquals(KEPT, round.draw(A, round.current().orElseThrow()));
        assertEquals("none/wild/1", round.hand(2).get(7).id());
        assertEquals(0, round.turn().seat());
        assertFalse(round.awaitingColor());
        round.verifyOwnership();
    }

    @Test
    public void twoPlayerNumberRoundFromDealToWinWithBothDrawPaths() {
        var round = start("red/0/2", "green/1/1");
        assertEquals(KEPT, round.draw(A, round.current().orElseThrow()));
        assertEquals(KEPT, round.draw(B, round.current().orElseThrow()));
        assertEquals(PLAYED, playRed(round, A, 0, 1, 2, 3, 4));
        assertEquals(PLAYED, playRed(round, B, 8));
        assertEquals(PLAYED, playRed(round, A, 5));
        assertEquals(PLAYED, playRed(round, B, 9));
        assertEquals(ANNOUNCE_ONE, round.play(A, round.current().orElseThrow(), List.of("red/0/2")));
        assertEquals(KEPT, round.draw(B, round.current().orElseThrow()));
        var last = round.current().orElseThrow();
        assertEquals(WON, playRed(round, A, 6));
        assertEquals(2, round.winner().orElseThrow());
        assertEquals(REJECTED, round.draw(A, last));
        assertEquals(REJECTED, round.keep(A, last));
        assertTrue(round.current().isEmpty());
        assertTrue(round.hand(2).isEmpty());
        assertEquals(7, round.hand(0).size());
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
        return RoundFixture.prepared(new UUID(1, 1), seats, random, DecisionTimeout.MONOTONIC_MILLIS);
    }
}
