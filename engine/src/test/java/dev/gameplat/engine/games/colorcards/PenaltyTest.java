package dev.gameplat.engine.games.colorcards;

import dev.gameplat.engine.games.colorcards.card.Card;
import dev.gameplat.engine.games.colorcards.rules.TableColors;
import dev.gameplat.engine.room.GameRoom.Member;
import org.junit.Test;

import java.util.List;

import static dev.gameplat.engine.games.colorcards.ColorCardsRound.Result.*;
import static dev.gameplat.engine.games.colorcards.RoundFixture.*;
import static dev.gameplat.engine.games.colorcards.card.CardColor.*;
import static org.junit.Assert.*;

public class PenaltyTest {
    private static final String RED_TWO = "red/draw_two/1";
    private static final String BLUE_TWO = "blue/draw_two/1";
    private static final String FOUR = "none/wild_draw_four/1";
    private static final String SECOND_FOUR = "none/wild_draw_four/2";
    private static final String THIRD_FOUR = "none/wild_draw_four/3";

    @Test
    public void crossColorStackCanBeAcceptedEvenWithAnotherAttackInHand() {
        var round = start(List.of(A, B, C), List.of(RED_TWO, BLUE_TWO, FOUR), "blue/7/1");
        assertEquals(REJECTED, round.acceptPenalty(A.playerId(), round.current().orElseThrow()));
        assertEquals(EFFECT_PENDING, play(round, A, RED_TWO));
        assertEquals(EFFECT_PENDING, play(round, B, BLUE_TWO));
        assertEquals(new TableColors(BLUE, BLUE), round.colors());
        assertEquals(4, round.penaltyAmount());
        var response = round.current().orElseThrow();
        assertEquals(C.seatId(), response.seat());
        assertEquals(REJECTED, round.acceptPenalty(B.playerId(), response));
        assertEquals(REJECTED, round.draw(C.playerId(), response));
        assertEquals(ACCEPTED, round.acceptPenalty(C.playerId(), response));
        assertEquals(11, round.hand(C.seatId()).size());
        assertEquals("blue/7/1", round.hand(C.seatId()).get(7).id());
        assertTrue(round.drawnChoice().isEmpty());
        assertEquals(0, round.penaltyAmount());
        assertEquals(A.seatId(), round.current().orElseThrow().seat());
        assertEquals(REJECTED, round.acceptPenalty(C.playerId(), response));
        assertEquals(REJECTED, round.play(C.playerId(), response, List.of("blue/7/1")));
        round.verifyOwnership();
    }

    @Test
    public void mixedChainChecksLimitBeforeTakingCardOrOpeningColorChoice() {
        var round = start(List.of(A, B), List.of(RED_TWO, FOUR, SECOND_FOUR, THIRD_FOUR,
                "green/draw_two/1", BLUE_TWO, "red/1/1", "red/2/1"));
        play(round, A, RED_TWO);
        assertEquals(REJECTED, play(round, B, "red/2/1"));
        assertEquals(REJECTED, play(round, B, FOUR, BLUE_TWO));
        assertEquals(EFFECT_PENDING, play(round, B, FOUR));
        var choice = round.current().orElseThrow();
        assertEquals(REJECTED, round.acceptPenalty(B.playerId(), choice));
        assertEquals(REJECTED, round.chooseColor(B.playerId(), choice, NONE));
        assertEquals(EFFECT_PENDING, round.chooseColor(B.playerId(), choice, GREEN));
        assertEquals(6, round.penaltyAmount());
        assertEquals(new TableColors(GREEN, GREEN), round.colors());
        assertEquals(EFFECT_PENDING, play(round, A, SECOND_FOUR));
        assertEquals(EFFECT_PENDING, round.chooseColor(A.playerId(), round.current().orElseThrow(), RED));
        assertEquals(10, round.penaltyAmount());
        var window = round.current().orElseThrow();
        var hand = round.hand(B.seatId());
        assertEquals(REJECTED, play(round, B, THIRD_FOUR));
        assertEquals(window, round.current().orElseThrow());
        assertEquals(hand, round.hand(B.seatId()));
        assertFalse(round.awaitingColor());
        assertEquals(EFFECT_PENDING, play(round, B, BLUE_TWO));
        assertEquals(12, round.penaltyAmount());
        assertEquals(REJECTED, play(round, A, "green/draw_two/1"));
        int before = round.hand(A.seatId()).size();
        assertEquals(ACCEPTED, round.acceptPenalty(A.playerId(), round.current().orElseThrow()));
        assertEquals(before + 12, round.hand(A.seatId()).size());
        assertEquals(B.seatId(), round.current().orElseThrow().seat());
        round.verifyOwnership();
    }

    @Test
    public void fiveRemainingCardsThenSevenRecycledCardsInOneDecision() {
        var round = start(List.of(A, B), List.of("red/1/1", RED_TWO, BLUE_TWO, "red/draw_two/2",
                "green/draw_two/1", "blue/draw_two/2", "yellow/draw_two/1"));
        drawAndKeep(round, 102);
        play(round, A, "red/1/1");
        play(round, B, RED_TWO);
        play(round, A, BLUE_TWO);
        play(round, B, "red/draw_two/2");
        play(round, A, "green/draw_two/1");
        play(round, B, "blue/draw_two/2");
        play(round, A, "yellow/draw_two/1");
        assertEquals(12, round.penaltyAmount());
        var top = round.top();
        int before = round.hand(B.seatId()).size();
        var response = round.current().orElseThrow();
        assertEquals(ACCEPTED, round.acceptPenalty(B.playerId(), response));
        var hand = round.hand(B.seatId());
        assertEquals(before + 12, hand.size());
        var recycled = hand.subList(before + 5, hand.size()).stream().map(Card::id).toList();
        assertTrue(recycled.containsAll(List.of("red/9/1", "red/1/1", RED_TWO, BLUE_TWO,
                "red/draw_two/2", "green/draw_two/1", "blue/draw_two/2")));
        assertEquals(top, round.top());
        assertEquals(response.number() + 1, round.current().orElseThrow().number());
        assertEquals(A.seatId(), round.current().orElseThrow().seat());
        round.verifyOwnership();
    }

    @Test
    public void insufficientStockWaivesRemainderAndEndsTurn() {
        var round = start(List.of(A, B), List.of("red/1/1", FOUR));
        drawAndKeep(round, 107);
        play(round, B, FOUR);
        round.chooseColor(B.playerId(), round.current().orElseThrow(), RED);
        int before = round.hand(A.seatId()).size();
        assertEquals(ACCEPTED, round.acceptPenalty(A.playerId(), round.current().orElseThrow()));
        assertEquals(before + 1, round.hand(A.seatId()).size());
        assertEquals(0, round.penaltyAmount());
        assertEquals(B.seatId(), round.current().orElseThrow().seat());
        assertEquals(FOUR, round.top().id());
        round.verifyOwnership();
    }

    @Test
    public void finalStackWinsWithoutChoosingOrPenalizingOpponent() {
        for (String last : List.of(BLUE_TWO, FOUR)) {
            var round = start(List.of(A, B), List.of(
                    "red/0/1", "red/8/1", "red/1/1", RED_TWO, "red/2/1", "blue/0/1",
                    "red/3/1", "blue/1/1", "red/5/1", "blue/2/1", "red/5/2", "blue/3/1", last));
            play(round, A, "red/0/1", "red/1/1", "red/2/1", "red/3/1");
            play(round, B, "red/8/1");
            assertEquals(ANNOUNCE_ONE, play(round, A, "red/5/1", "red/5/2"));
            assertEquals(EFFECT_PENDING, play(round, B, RED_TWO));
            var hand = round.hand(B.seatId());
            assertEquals(WON, play(round, A, last));
            assertEquals(0, round.penaltyAmount());
            assertTrue(round.current().isEmpty());
            assertFalse(round.awaitingColor());
            assertEquals(hand, round.hand(B.seatId()));
            round.verifyOwnership();
        }
    }

    // 通过合法操作耗尽牌堆，不直接修改引擎内部状态。
    private static void drawAndKeep(ColorCardsRound round, int count) {
        for (int i = 0; i < count; i++) {
            Member actor = i % 2 == 0 ? A : B;
            var result = round.draw(actor.playerId(), round.current().orElseThrow());
            if (result == DRAW_CHOICE) result = round.keep(actor.playerId(), round.current().orElseThrow());
            assertEquals(KEPT, result);
        }
    }
}
