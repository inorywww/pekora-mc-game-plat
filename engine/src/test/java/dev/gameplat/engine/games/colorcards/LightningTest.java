package dev.gameplat.engine.games.colorcards;

import dev.gameplat.engine.games.colorcards.rules.TableColors;
import dev.gameplat.engine.room.GameRoom.Member;
import org.junit.Test;

import java.util.List;

import static dev.gameplat.engine.games.colorcards.ColorCardsRound.Result.*;
import static dev.gameplat.engine.games.colorcards.RoundFixture.*;
import static dev.gameplat.engine.games.colorcards.card.CardColor.*;
import static org.junit.Assert.*;

public class LightningTest {
    private static final String BOLT = "none/lightning/1";
    private static final String SECOND = "none/lightning/2";
    private static final String SHIELD = "none/shield/1";
    private static final String TOP = "red/9/1";

    @Test
    public void firstHitDrawsTwoWithoutConsumingStockForJudgmentOrNormalDraw() {
        var round = scripted(List.of(A, B), List.of(BOLT, SHIELD), TOP, List.of(RED),
                "green/3/1", "yellow/4/1", "blue/5/1");
        assertEquals(EFFECT_PENDING, play(round, A, BOLT));
        var hit = round.current().orElseThrow();
        assertEquals(B.seatId(), hit.seat());
        assertTrue(round.awaitingLightning());
        assertEquals(2, round.lightningPower());
        assertEquals(new TableColors(NONE, RED), round.colors());
        assertEquals(REJECTED, round.acceptLightning(A.playerId(), hit));
        assertEquals(REJECTED, round.draw(B.playerId(), hit));
        assertEquals(REJECTED, round.acceptPenalty(B.playerId(), hit));
        assertEquals(ACCEPTED, round.acceptLightning(B.playerId(), hit));
        assertEquals(9, round.hand(B.seatId()).size());
        assertEquals("green/3/1", round.hand(B.seatId()).get(7).id());
        assertEquals("yellow/4/1", round.hand(B.seatId()).get(8).id());
        assertEquals(0, round.lightningPower());
        assertFalse(round.awaitingLightning());
        assertEquals(REJECTED, round.acceptLightning(B.playerId(), hit));
        assertEquals(2, round.turn().number());
        assertEquals(DRAW_CHOICE, round.draw(B.playerId(), round.current().orElseThrow()));
        assertEquals("blue/5/1", round.drawnChoice().orElseThrow().id());
        round.verifyOwnership();
    }

    @Test
    public void onlyOneShieldCanDefendAndDoesNotReplaceTopOrEndTurn() {
        var round = scripted(List.of(A, B), List.of(BOLT, SHIELD, "red/1/1", "red/reverse/1",
                "red/2/1", "red/skip/1", "red/3/1", "red/draw_two/1", "red/4/1", "blue/6/1"),
                TOP, List.of(RED));
        play(round, A, BOLT);
        var hit = round.current().orElseThrow();
        for (String id : List.of("red/reverse/1", "red/skip/1", "red/draw_two/1", "blue/6/1")) {
            assertEquals(REJECTED, play(round, B, id));
        }
        assertEquals(REJECTED, play(round, B, SHIELD, "blue/6/1"));
        assertEquals(hit, round.current().orElseThrow());
        assertEquals(PLAYED, play(round, B, SHIELD));
        assertEquals(6, round.hand(B.seatId()).size());
        assertEquals(TOP, round.top().id());
        assertEquals(new TableColors(NONE, RED), round.colors());
        assertEquals(0, round.lightningPower());
        assertEquals(REJECTED, round.play(B.playerId(), hit, List.of("blue/6/1")));
        assertEquals(PLAYED, play(round, B, "blue/6/1"));
        round.verifyOwnership();
    }

    @Test
    public void missBlocksSecondBoltThenReturnsToSenderUsingNewColor() {
        var round = scripted(List.of(A, B), List.of(BOLT, SECOND, SHIELD, "blue/5/1", "blue/0/1"),
                TOP, List.of(GREEN, BLUE, BLUE));
        assertEquals(PLAYED, play(round, A, BOLT));
        assertEquals(3, round.lightningPower());
        var window = round.current().orElseThrow();
        assertEquals(REJECTED, play(round, B, SECOND));
        assertEquals(REJECTED, round.acceptLightning(B.playerId(), window));
        assertEquals(window, round.current().orElseThrow());
        assertEquals(EFFECT_PENDING, play(round, B, "blue/5/1"));
        assertEquals(A.seatId(), round.current().orElseThrow().seat());
        assertEquals(3, round.lightningPower());
        assertEquals(PLAYED, play(round, A, SHIELD));
        assertEquals(new TableColors(BLUE, BLUE), round.colors());
        assertEquals(PLAYED, play(round, A, "blue/0/1"));
        assertEquals(EFFECT_PENDING, play(round, B, SECOND));
        assertEquals(2, round.lightningPower());
        assertTrue(round.awaitingLightning());
        round.verifyOwnership();
    }

    @Test
    public void repeatedMissesKeepPassingAtEightThenDrawExactlyEight() {
        var round = scripted(List.of(A, B), List.of(BOLT, "red/0/1", "red/1/1", "red/2/1",
                "red/3/1", "red/4/1", "red/5/1", "red/6/1"), TOP,
                List.of(BLUE, BLUE, BLUE, BLUE, BLUE, BLUE, BLUE, RED));
        play(round, A, BOLT);
        for (int i = 0; i < 7; i++) {
            assertEquals(Math.min(8, 3 + i), round.lightningPower());
            assertFalse(round.awaitingLightning());
            var actor = i % 2 == 0 ? B : A;
            assertEquals(i == 6 ? EFFECT_PENDING : PLAYED, play(round, actor, "red/" + i + "/1"));
            round.verifyOwnership();
        }
        assertTrue(round.awaitingLightning());
        assertEquals(8, round.lightningPower());
        int before = round.hand(A.seatId()).size();
        assertEquals(ACCEPTED, round.acceptLightning(A.playerId(), round.current().orElseThrow()));
        assertEquals(before + 8, round.hand(A.seatId()).size());
        assertEquals(A.seatId(), round.current().orElseThrow().seat());
        assertEquals(0, round.lightningPower());
        round.verifyOwnership();
    }

    @Test
    public void exhaustedStockCannotRecycleBoltUntilPenaltyFinishes() {
        var round = scripted(List.of(A, B), List.of("red/0/1", BOLT), TOP, List.of(RED));
        for (int i = 0; i < 107; i++) {
            Member actor = i % 2 == 0 ? A : B;
            var result = round.draw(actor.playerId(), round.current().orElseThrow());
            if (result == DRAW_CHOICE) result = round.keep(actor.playerId(), round.current().orElseThrow());
            assertEquals(KEPT, result);
        }
        play(round, B, BOLT);
        var before = round.hand(A.seatId());
        assertEquals(ACCEPTED, round.acceptLightning(A.playerId(), round.current().orElseThrow()));
        assertEquals(before, round.hand(A.seatId()));
        assertEquals(DRAW_CHOICE, round.draw(A.playerId(), round.current().orElseThrow()));
        assertEquals(BOLT, round.drawnChoice().orElseThrow().id());
        round.verifyOwnership();
    }
}
