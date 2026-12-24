package dev.gameplat.engine.games.colorcards;

import dev.gameplat.engine.games.colorcards.rules.TableColors;
import dev.gameplat.engine.room.GameRoom.Member;
import org.junit.Test;

import java.util.List;

import static dev.gameplat.engine.games.colorcards.ColorCardsRound.Result.*;
import static dev.gameplat.engine.games.colorcards.RoundFixture.*;
import static dev.gameplat.engine.games.colorcards.card.CardColor.*;
import static org.junit.Assert.*;

public class DefenseTest {
    private final RoundFixture.Time time = new RoundFixture.Time();
    private static final String TWO = "red/draw_two/1";
    private static final String FOUR = "none/wild_draw_four/1";
    private static final String REVERSE = "green/reverse/1";
    private static final String SKIP = "green/skip/1";
    private static final String SHIELD = "none/shield/1";

    @Test
    public void fourPlayerExampleReflectsTransfersStacksAndCancels() {
        // 测试夹具的椅位顺序为 A、B、D、C，对应玩法示例的第一至第四席。
        var round = time.withOpening(List.of(A, B, C, D), List.of(TWO, FOUR, REVERSE, SHIELD,
                "blue/draw_two/1", SKIP, "red/reverse/1", "blue/1/1", "red/1/1", "red/skip/1", "blue/2/1"), "red/3/1");
        assertEquals(EFFECT_PENDING, time.play(round, A, TWO));
        assertEquals(EFFECT_PENDING, time.play(round, B, FOUR));
        assertEquals(EFFECT_PENDING, round.chooseColor(B.playerId(), round.current().orElseThrow(), GREEN));
        assertResponse(round, D, 6);
        assertEquals(REJECTED, time.play(round, D, "red/reverse/1"));
        assertEquals(EFFECT_PENDING, time.play(round, D, REVERSE));
        assertFalse(round.clockwise());
        assertResponse(round, B, 6);
        assertEquals(REJECTED, time.play(round, B, "red/skip/1"));
        assertEquals(EFFECT_PENDING, time.play(round, B, SKIP));
        assertResponse(round, A, 6);
        assertEquals(EFFECT_PENDING, time.play(round, A, "blue/draw_two/1"));
        assertResponse(round, C, 8);
        assertEquals(PLAYED, time.play(round, C, SHIELD));
        assertResponse(round, D, 0);
        assertEquals(new TableColors(BLUE, BLUE), round.colors());
        assertFalse(round.clockwise());
        assertEquals(6, round.hand(C.seatId()).size());
        assertEquals(REJECTED, time.play(round, D, "red/reverse/1"));
        round.verifyOwnership();
    }

    @Test
    public void cappedPenaltyStillAllowsAllThreeDefensesWithoutDoubleBonus() {
        var round = time.start(List.of(A, B), List.of(FOUR, "none/wild_draw_four/2",
                "none/wild_draw_four/3", REVERSE, SKIP, SHIELD));
        for (int i = 1; i <= 3; i++) {
            Member actor = i == 2 ? B : A;
            assertEquals(EFFECT_PENDING, time.play(round, actor, "none/wild_draw_four/" + i));
            assertEquals(EFFECT_PENDING, round.chooseColor(actor.playerId(), round.current().orElseThrow(), GREEN));
        }
        assertResponse(round, B, 12);
        assertEquals(EFFECT_PENDING, time.play(round, B, REVERSE));
        assertResponse(round, A, 12);
        assertEquals(EFFECT_PENDING, time.play(round, A, SKIP));
        assertResponse(round, B, 12);
        assertEquals(PLAYED, time.play(round, B, SHIELD));
        assertResponse(round, A, 0);
        assertEquals(new TableColors(GREEN, GREEN), round.colors());
        assertFalse(round.clockwise());
        round.verifyOwnership();
    }

    @Test
    public void invalidDefenseLeavesSameWindowAndHandIntact() {
        var round = time.start(List.of(A, B), List.of(TWO, "red/clear_color/1", "red/0/1", "none/wild/1",
                "red/1/1", "none/lightning/1", "red/2/1", SHIELD, "red/3/1", "red/skip/1"));
        time.play(round, A, TWO);
        var window = round.current().orElseThrow();
        var hand = round.hand(B.seatId());
        for (String id : List.of("red/clear_color/1", "none/wild/1", "none/lightning/1")) {
            assertEquals(REJECTED, time.play(round, B, id));
        }
        assertEquals(REJECTED, time.play(round, B, SHIELD, "red/skip/1"));
        assertEquals(window, round.current().orElseThrow());
        assertEquals(hand, round.hand(B.seatId()));
        assertEquals(2, round.penaltyAmount());
        assertEquals(PLAYED, time.play(round, B, SHIELD));
        assertEquals(REJECTED, round.acceptPenalty(B.playerId(), window));
        time.finish(round);
    }

    @Test
    public void finalDefenseWinsBeforePassingPenaltyOrReversingDirection() {
        for (String last : List.of("red/reverse/1", "red/skip/1", SHIELD)) {
            var round = time.start(List.of(A, B), List.of(
                    "red/0/1", "red/8/1", "red/1/1", TWO, "red/2/1", "blue/0/1",
                    "red/3/1", "blue/1/1", "red/5/1", "blue/2/1", "red/5/2", "blue/3/1", last));
            time.play(round, A, "red/0/1", "red/1/1", "red/2/1", "red/3/1");
            time.play(round, B, "red/8/1");
            time.play(round, A, "red/5/1", "red/5/2");
            assertEquals(EFFECT_PENDING, time.play(round, B, TWO));
            assertEquals(WON, time.play(round, A, last));
            assertTrue(round.clockwise());
            assertEquals(0, round.penaltyAmount());
            assertEquals(A.seatId(), round.winner().orElseThrow());
            assertTrue(round.current().isEmpty());
            round.verifyOwnership();
        }
    }

    private static void assertResponse(ColorCardsRound round, Member actor, int amount) {
        assertEquals(actor.seatId(), round.current().orElseThrow().seat());
        assertEquals(amount, round.penaltyAmount());
        assertFalse(round.bonusAvailable());
    }
}
