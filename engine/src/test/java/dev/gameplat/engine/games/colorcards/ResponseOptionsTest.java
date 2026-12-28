package dev.gameplat.engine.games.colorcards;

import dev.gameplat.engine.Presence;
import dev.gameplat.engine.games.colorcards.card.Card;
import dev.gameplat.engine.games.colorcards.view.ColorCardsView.Action;
import dev.gameplat.engine.room.GameRoom.Member;
import org.junit.Test;

import java.util.List;
import java.util.Set;

import static dev.gameplat.engine.games.colorcards.ColorCardsRound.Result.*;
import static dev.gameplat.engine.games.colorcards.RoundFixture.*;
import static dev.gameplat.engine.games.colorcards.card.CardColor.*;
import static dev.gameplat.engine.games.colorcards.view.ColorCardsView.Action.*;
import static org.junit.Assert.*;

/** 同一组固定牌序对照个人视图、实际出牌和存档窗口，避免三条路径各自定义反制规则。 */
public class ResponseOptionsTest {
    private final RoundFixture.Time time = new RoundFixture.Time();
    private static final String TWO = "red/draw_two/1";
    private static final String SHIELD = "none/shield/1";
    private static final String REVERSE = "red/reverse/1";
    private static final String SKIP_RED = "red/skip/1";
    private static final String BLUE_TWO = "blue/draw_two/1";
    private static final String FOUR = "none/wild_draw_four/1";
    private static final String BOLT = "none/lightning/1";

    @Test
    public void ordinaryDefensesMatchTheWindowBeforeAndAfterRestore() throws Exception {
        // A 的七张手牌在奇数位置，B 的七张在偶数位置（从 1 开始）。
        var round = timed(time, List.of(A, B), List.of(
                TWO, REVERSE, "blue/reverse/2", SKIP_RED, "red/2/1", BLUE_TWO, "red/3/1", FOUR,
                "red/4/1", SHIELD, "red/5/1", "blue/reverse/1", "red/6/1", "green/skip/1"),
                "red/9/1", List.of());
        assertEquals(EFFECT_PENDING, time.play(round, A, TWO));
        assertWindow(round, B, ACCEPT_PENALTY, "ordinary", 15_000L,
                List.of(REVERSE, SKIP_RED, BLUE_TWO, FOUR, SHIELD));
        assertEquals(REJECTED, time.play(round, B, "blue/reverse/1"));
        assertEquals(REJECTED, time.play(round, B, "green/skip/1"));
        assertEquals(REJECTED, time.play(round, B, REVERSE, SKIP_RED));
        assertEquals(EFFECT_PENDING, time.play(round, B, BLUE_TWO));
        assertEquals(4, round.penaltyAmount());
    }

    @Test
    public void lightningOnlyAllowsShieldThenRechecksTheSameHand() throws Exception {
        var round = timed(time, List.of(A, B), List.of(
                BOLT, TWO, SHIELD, "blue/1/1", REVERSE, "blue/2/1", BLUE_TWO),
                "red/9/1", List.of(GREEN, RED));
        assertEquals(PLAYED, time.play(round, A, BOLT));
        assertEquals(EFFECT_PENDING, time.play(round, B, TWO));
        assertWindow(round, A, ACCEPT_LIGHTNING, "lightning", 10_000L, List.of(SHIELD));
        assertEquals(REJECTED, time.play(round, A, REVERSE));
        assertEquals(PLAYED, time.play(round, A, SHIELD));
        assertWindow(round, A, ACCEPT_PENALTY, "ordinary", 15_000L, List.of(REVERSE, BLUE_TWO));
    }

    @Test
    public void twoUndefendedPenaltiesHaveSeparateDeadlinesBeforeNextNormalTurn() {
        var round = timed(time, List.of(A, B), List.of(BOLT, TWO),
                "red/9/1", List.of(GREEN, RED), "blue/7/1", "green/7/1", "yellow/7/1");
        assertEquals(PLAYED, time.play(round, A, BOLT));
        var before = round.current().orElseThrow();
        assertEquals(EFFECT_PENDING, time.play(round, B, TWO));
        assertEquals(before.number() + 3, round.current().orElseThrow().number());
        assertEquals(30_000L, round.remainingMillis());
        assertEquals(0, round.lightningPower());
        assertEquals(11, round.handSize(A.seatId()));
        assertEquals(0, round.penaltyAmount());
        assertEquals(B.seatId(), round.current().orElseThrow().seat());
    }

    private static void assertWindow(ColorCardsRound round, Member actor,
                                     Action accept, String kind, long millis, List<String> expected) throws Exception {
        var seats = new RoundSeats(List.of(A, B));
        var id = round.current().orElseThrow().roundId();
        var save = round.exportSave(id, seats);
        assertEquals(kind, save.openDecision().orElseThrow().timeoutKind());
        var restored = ColorCardsRound.restore(save, () -> 0L);
        var copy = restored.round();
        copy.updatePresence(A.seatId(), Presence.SEATED);
        copy.updatePresence(B.seatId(), Presence.SEATED);
        for (var view : List.of(RoundViews.forPlayer(id, seats, round, actor.playerId()),
                RoundViews.forPlayer(restored.roundId(), restored.seats(), copy, actor.playerId()))) {
            assertEquals(millis, view.table().orElseThrow().remainingMillis());
            var decision = view.personal().orElseThrow().decision().orElseThrow();
            assertEquals(expected, decision.playable().stream().map(Card::id).toList());
            assertEquals(expected.isEmpty() ? Set.of(accept) : Set.of(accept, PLAY), decision.actions());
            assertFalse(decision.combinationsAllowed());
        }
    }
}
