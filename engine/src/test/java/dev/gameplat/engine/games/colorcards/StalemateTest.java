package dev.gameplat.engine.games.colorcards;

import dev.gameplat.engine.games.colorcards.card.Card;
import dev.gameplat.engine.games.colorcards.card.StandardDeck;
import dev.gameplat.engine.room.GameRoom.Member;
import org.junit.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static dev.gameplat.engine.games.colorcards.ColorCardsRound.Result.*;
import static dev.gameplat.engine.games.colorcards.RoundFixture.*;
import static dev.gameplat.engine.games.colorcards.card.CardColor.*;
import static org.junit.Assert.*;

public class StalemateTest {
    @Test
    public void emptyStockSkipsOnlyBlockedSeatAndPlayMakesOldTopDrawable() {
        var round = exhaustStock(false);
        // A 摸走最后一张，B 无牌可接，A 仍可出牌。
        assertEquals(111, round.turn().number());
        assertEquals(A.seatId(), round.current().orElseThrow().seat());
        assertFalse(round.stalemate());
        assertFalse(round.canDraw());
        var window = round.current().orElseThrow();
        assertEquals(REJECTED, round.draw(A.playerId(), window));
        assertEquals(window, round.current().orElseThrow());
        assertEquals(PLAYED, play(round, A, "red/0/1"));
        assertEquals(B.seatId(), round.current().orElseThrow().seat());
        assertTrue(round.canDraw());
        assertEquals(KEPT, round.draw(B.playerId(), round.current().orElseThrow()));
        assertEquals("red/9/1", round.hand(B.seatId()).get(round.handSize(B.seatId()) - 1).id());
        round.verifyOwnership();
    }

    @Test
    public void onePlayableCardPreventsAutomaticSkipWhenStockIsEmpty() {
        var round = exhaustStock(true);
        assertEquals(110, round.turn().number());
        assertEquals(B.seatId(), round.current().orElseThrow().seat());
        assertFalse(round.canDraw());
        assertFalse(round.stalemate());
        assertEquals(PLAYED, play(round, B, "blue/9/1"));
        assertEquals(A.seatId(), round.current().orElseThrow().seat());
        round.verifyOwnership();
    }

    static boolean seekDecision(TurnOrder turns, java.util.function.BooleanSupplier response,
                                java.util.function.IntPredicate canAct, Runnable onStart) {
        int blocked = 0;
        while (!response.getAsBoolean()) {
            boolean ready = !turns.current().skipped() && canAct.test(turns.current().seat());
            blocked = turns.blockedCount(blocked, ready);
            if (ready) return true;
            if (turns.allBlocked(blocked)) return false;
            turns.advance(false);
            onStart.run();
        }
        return true;
    }

    // 完整牌组的万能牌即使在摸空后也可出。以下直接控制各席能否行动，验证判平边界。
    @Test
    public void allOccupiedSeatsMustBeBlockedInOneContinuousPass() {
        for (var members : List.of(List.of(A, C), List.of(A, B, C), List.of(A, B, C, D))) {
            var seats = new RoundSeats(members);
            var turns = new TurnOrder(seats, A.seatId());
            List<Integer> checked = new ArrayList<>();
            assertFalse(seekDecision(turns, () -> false, seat -> {
                checked.add(seat);
                return false;
            }, () -> {}));
            assertEquals(seats.clockwise(), checked);
            assertEquals(members.size(), turns.current().number());
        }
    }

    @Test
    public void skippedSeatMustBeCheckedOnItsNextNormalTurn() {
        var turns = new TurnOrder(new RoundSeats(List.of(A, B, C)), A.seatId());
        turns.advance(true);
        List<Integer> checked = new ArrayList<>();
        assertTrue(seekDecision(turns, () -> false, seat -> {
            checked.add(seat);
            return seat == B.seatId();
        }, () -> {}));
        assertEquals(List.of(C.seatId(), A.seatId(), B.seatId()), checked);
        assertFalse(turns.current().skipped());
    }

    @Test
    public void decisionBreaksBlockedRunEvenWhenPlayerEndsTurnWithoutPlaying() {
        var turns = new TurnOrder(new RoundSeats(List.of(A, C)), A.seatId());
        for (int i = 0; i < 4; i++) {
            assertTrue(seekDecision(turns, () -> false, seat -> seat == C.seatId(), () -> {}));
            assertEquals(C.seatId(), turns.current().seat());
            // 模拟放弃或超时结束，不能把前一轮 A 的无操作累计到下一轮。
            turns.advance(false);
        }
    }

    @Test
    public void automaticAdvanceStillChecksLightningAndStopsForResponse() {
        var turns = new TurnOrder(new RoundSeats(List.of(A, B, C)), A.seatId());
        turns.reverse();
        List<Integer> starts = new ArrayList<>();
        assertTrue(seekDecision(turns, () -> !starts.isEmpty(), seat -> false,
                () -> starts.add(turns.current().seat())));
        assertEquals(List.of(C.seatId()), starts);
    }

    @Test
    public void timeoutWithEmptyStockEndsTurnWithoutCountingAsBlocked() {
        var clock = new Time();
        var round = exhaustStock(true, clock);
        var before = round.hand(B.seatId());
        clock.now += 30000;
        assertTrue(round.tick());
        assertEquals(before, round.hand(B.seatId()));
        assertEquals(A.seatId(), round.turn().seat());
        assertFalse(round.stalemate());
        clock.now += 30000;
        assertTrue(round.tick());
        assertEquals(B.seatId(), round.turn().seat());
        assertFalse(round.stalemate());
    }

    @Test
    public void blockedSeatContinuesExactlyOnceAcrossReload() throws Exception {
        var time = new Time();
        var round = exhaustStock(false, time);
        var seats = new RoundSeats(List.of(A, B));
        time.now += 310;
        var save = round.exportSave(new UUID(1, 1), seats);
        assertEquals(1, save.openDecision().orElseThrow().blocked());
        var restored = ColorCardsRound.restore(save, time).round();
        restored.updatePresence(A.seatId(), Presence.SEATED);
        restored.updatePresence(B.seatId(), Presence.SEATED);
        assertEquals(1840, restored.remainingMillis());
        time.finish(restored);
        assertEquals(A.seatId(), restored.current().orElseThrow().seat());
        assertFalse(restored.stalemate());
        assertEquals(save.turnNumber() + 1, restored.turn().number());
    }

    private static ColorCardsRound exhaustStock(boolean allowBlueNine) {
        var time = new Time();
        var round = exhaustStock(allowBlueNine, time);
        if (!allowBlueNine) {
            assertTrue(round.transitioning());
            assertEquals(B.seatId(), round.turn().seat());
        }
        time.finish(round);
        return round;
    }

    private static ColorCardsRound exhaustStock(boolean allowBlueNine, Time clock) {
        var seats = new RoundSeats(List.of(A, B));
        var rest = new ArrayList<>(StandardDeck.cards());
        Card top = rest.stream().filter(c -> c.id().equals("red/9/1")).findFirst().orElseThrow();
        rest.remove(top);
        // B 最终拿到 61 张，全部是非红且非 9 的有色牌，按需换入唯一可接的蓝 9。
        var blocked = new ArrayList<>(rest.stream().filter(c ->
                c.color() != RED && c.color() != NONE && c.number() != 9).limit(61).toList());
        if (allowBlueNine) {
            blocked.set(0, rest.stream().filter(c -> c.id().equals("blue/9/1")).findFirst().orElseThrow());
        }
        rest.removeAll(blocked);
        List<String> ids = new ArrayList<>();
        for (int i = 0; i < blocked.size(); i++) {
            ids.add(rest.get(i).id());
            ids.add(blocked.get(i).id());
        }
        ids.add(rest.get(blocked.size()).id());
        ids.add(14, top.id());
        var random = RoundRandom.scripted(42, seats.clockwise(), ids, A.seatId(), List.of());
        var round = RoundFixture.prepared(new UUID(1, 1), seats, random, clock);
        while (round.stockSize() > 0) {
            if (round.transitioning()) {
                clock.now += round.remainingMillis();
                assertTrue(round.tick());
                continue;
            }
            Member actor = round.turn().seat() == A.seatId() ? A : B;
            var result = round.draw(actor.playerId(), round.current().orElseThrow());
            assertEquals(KEPT, result);
        }
        round.verifyOwnership();
        return round;
    }
}
