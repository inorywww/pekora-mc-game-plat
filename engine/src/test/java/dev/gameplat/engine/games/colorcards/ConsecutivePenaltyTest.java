package dev.gameplat.engine.games.colorcards;

import dev.gameplat.engine.games.colorcards.card.Card;
import dev.gameplat.engine.games.colorcards.card.CardKind;
import dev.gameplat.engine.games.colorcards.event.CardEffect;
import dev.gameplat.engine.games.colorcards.event.LightningEffect;
import dev.gameplat.engine.games.colorcards.event.PublicAction;
import org.junit.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.OptionalInt;

import static dev.gameplat.engine.games.colorcards.ColorCardsRound.Result.*;
import static dev.gameplat.engine.games.colorcards.RoundFixture.*;
import static dev.gameplat.engine.games.colorcards.card.CardColor.*;
import static org.junit.Assert.*;

/** 一次请求可能连续触发多笔罚摸。按完整事件序列核对顺序和次数，不只检查最终手牌数。 */
public class ConsecutivePenaltyTest {
    private static final String BOLT = "none/lightning/1";
    private static final String TWO = "red/draw_two/1";
    private static final String SHIELD = "none/shield/1";
    private static final String REVERSE = "red/reverse/1";
    private static final String TOP = "red/9/1";
    private final List<PublicAction.Event> events = new ArrayList<>();
    private long now;

    @Test
    public void twoForcedPenaltiesAndBlockedSeatsWaitSeparately() {
        // 按椅位 A → B → D → C 发牌。D 无解，C 和 A 均不能接红摸二。
        var deal = new ArrayList<String>();
        for (int i = 0; i < 7; i++) {
            deal.add(i == 0 ? BOLT : "blue/" + i + "/1");
            deal.add(i == 0 ? TWO : "red/" + i + "/1");
            deal.add("green/" + i + "/1");
            deal.add("yellow/" + i + "/1");
        }
        var round = timed(() -> now, List.of(A, B, C, D), deal, TOP, List.of(BLUE, RED),
                "green/7/1", "green/8/1", "green/9/1", SHIELD, REVERSE, "red/7/1", "red/8/1");
        assertEquals(PLAYED, play(round, A, BOLT));
        finish(round);
        var old = round.current().orElseThrow();
        int stock = round.stockSize();
        assertEquals(EFFECT_PENDING, round.collect(events, () -> play(round, B, TWO)));
        int target = D.seatId();
        assertEquals(2000, round.remainingMillis());
        assertEquals(7, round.handSize(C.seatId()));
        finish(round);
        assertEquals(List.of(
                new PublicAction.Played(B.seatId(), RED, CardKind.DRAW_TWO, Card.NO_NUMBER),
                new CardEffect.PenaltySent(B.seatId(), target, CardKind.DRAW_TWO, 2),
                new LightningEffect.Passed(B.seatId(), target, true, 3),
                new LightningEffect.Checked(target, RED, RED, 3),
                new LightningEffect.Accepted(target, 3), new PublicAction.Drew(target, 3),
                new CardEffect.PenaltyAccepted(target, 2), new PublicAction.Drew(target, 2),
                new PublicAction.Drew(C.seatId(), 1), new PublicAction.Drew(A.seatId(), 1)), events);
        assertEquals(stock - 7, round.stockSize());
        assertEquals(12, round.handSize(target));
        assertEquals(8, round.handSize(C.seatId()));
        assertEquals(7, round.handSize(A.seatId()));
        var next = round.current().orElseThrow();
        assertEquals(B.seatId(), next.seat());
        assertEquals(old.number() + 5, next.number());
        assertEquals(30_000, round.remainingMillis());
        events.clear();
        assertEquals(REJECTED, round.collect(events, () -> round.play(B.playerId(), old, List.of("red/1/1"))));
        assertFalse(round.collect(events, round::tick));
        assertTrue(events.isEmpty());
        assertEquals(next, round.current().orElseThrow());
        assertEquals(stock - 7, round.stockSize());
        round.verifyOwnership();
    }

    @Test
    public void finalLightningDrawCanDefendOnlyTheOrdinaryAttack() {
        var round = timed(() -> now, List.of(A, B, C), List.of(BOLT, TWO, "green/0/1"),
                TOP, List.of(BLUE, RED), "green/7/1", "green/8/1", SHIELD);
        play(round, A, BOLT);
        finish(round);
        var old = round.current().orElseThrow();
        assertEquals(EFFECT_PENDING, round.collect(events, () -> play(round, B, TWO)));
        finish(round);
        assertEquals(List.of(
                new PublicAction.Played(B.seatId(), RED, CardKind.DRAW_TWO, Card.NO_NUMBER),
                new CardEffect.PenaltySent(B.seatId(), C.seatId(), CardKind.DRAW_TWO, 2),
                new LightningEffect.Passed(B.seatId(), C.seatId(), true, 3),
                new LightningEffect.Checked(C.seatId(), RED, RED, 3),
                new LightningEffect.Accepted(C.seatId(), 3), new PublicAction.Drew(C.seatId(), 3)), events);
        var response = round.current().orElseThrow();
        assertEquals(old.number() + 2, response.number());
        assertEquals(15_000, round.remainingMillis());
        assertEquals(List.of(SHIELD), round.responseCards(C.seatId()).stream().map(Card::id).toList());
        assertEquals(REJECTED, round.acceptLightning(C.playerId(), response));
        events.clear();
        assertEquals(PLAYED, round.collect(events, () -> play(round, C, SHIELD)));
        assertEquals(List.of(new PublicAction.Played(C.seatId(), NONE, CardKind.SHIELD, Card.NO_NUMBER),
                new CardEffect.Shielded(C.seatId(), CardEffect.ShieldUse.ORDINARY)), events);
        assertEquals(9, round.handSize(C.seatId()));
        assertEquals(2000, round.remainingMillis());
        finish(round);
        assertEquals(A.seatId(), round.current().orElseThrow().seat());
        round.verifyOwnership();
    }

    @Test
    public void spendingOnlyDefenseOnLightningOpensFreshAutomaticDeadline() {
        var round = timed(() -> now, List.of(A, B, C), List.of(BOLT, TWO, SHIELD),
                TOP, List.of(BLUE, RED), REVERSE, "blue/7/1");
        play(round, A, BOLT);
        finish(round);
        play(round, B, TWO);
        finish(round);
        var hit = round.current().orElseThrow();
        assertTrue(round.awaitingLightning());
        assertEquals(PLAYED, round.collect(events, () -> play(round, C, SHIELD)));
        assertEquals(2, events.size());
        now += 2000;
        assertTrue(round.collect(events, round::tick));
        assertEquals(3000, round.remainingMillis());
        now += 3000;
        assertTrue(round.collect(events, round::tick));
        assertEquals(List.of(new PublicAction.Played(C.seatId(), NONE, CardKind.SHIELD, Card.NO_NUMBER),
                new CardEffect.Shielded(C.seatId(), CardEffect.ShieldUse.LIGHTNING),
                new CardEffect.PenaltyAccepted(C.seatId(), 2), new PublicAction.Drew(C.seatId(), 2)), events);
        assertEquals(2000, round.remainingMillis());
        finish(round);
        assertEquals(hit.number() + 2, round.current().orElseThrow().number());
        assertEquals(A.seatId(), round.current().orElseThrow().seat());
        assertEquals(8, round.handSize(C.seatId()));
        assertEquals(0, round.penaltyAmount());
        assertEquals(0, round.lightningPower());
        assertEquals(REJECTED, round.play(C.playerId(), hit, List.of(REVERSE)));
        round.verifyOwnership();
    }

    @Test
    public void shieldAtLastMillisecondStartsIndependentOrdinaryDeadline() {
        var round = timed(() -> now, List.of(A, B, C), List.of(BOLT, TWO, SHIELD, "red/1/1", "red/2/1", REVERSE),
                TOP, List.of(BLUE, RED));
        play(round, A, BOLT);
        finish(round);
        play(round, B, TWO);
        finish(round);
        var lightning = round.current().orElseThrow();
        assertEquals(10_000, round.remainingMillis());
        now += 9_999;
        assertEquals(PLAYED, play(round, C, SHIELD));
        finish(round);
        var ordinary = round.current().orElseThrow();
        assertEquals(lightning.number() + 1, ordinary.number());
        assertEquals(15_000, round.remainingMillis());
        assertEquals(REJECTED, round.acceptPenalty(C.playerId(), lightning));
        now += 14_999;
        assertFalse(round.tick());
        assertEquals(1, round.remainingMillis());
        now++;
        assertEquals(REJECTED, round.play(C.playerId(), ordinary, List.of(REVERSE)));
        assertTrue(round.collect(events, round::tick));
        assertEquals(List.of(new CardEffect.PenaltyAccepted(C.seatId(), 2),
                new PublicAction.Drew(C.seatId(), 2)), events);
        assertFalse(round.tick());
        assertEquals(8, round.handSize(C.seatId()));
        finish(round);
        assertEquals(30_000, round.remainingMillis());
        round.verifyOwnership();
    }

    @Test
    public void lastShieldEndsRoundDuringSecondDefenseWithoutAnotherTurn() {
        String second = "none/shield/2";
        var round = timed(() -> now, List.of(A, B, C), List.of(
                "red/clear_color/1", "red/6/1", "red/7/1",
                BOLT, TWO, "red/skip/1",
                SHIELD, "blue/1/1", "blue/2/1",
                second, "green/1/1", "yellow/1/1",
                "red/0/1", "green/2/1", "yellow/2/1",
                "red/1/1", "green/3/1", "yellow/3/1",
                "red/2/1", "green/4/1", "yellow/4/1"), TOP, List.of(BLUE, GREEN, RED));
        play(round, A, "red/clear_color/1");
        play(round, B, "red/6/1");
        play(round, C, "red/7/1");
        play(round, A, BOLT);
        finish(round);
        play(round, B, TWO);
        finish(round);
        play(round, C, "red/skip/1");
        finish(round);
        assertTrue(round.awaitingLightning());
        int stock = round.stockSize();
        assertEquals(ANNOUNCE_ONE, play(round, A, SHIELD));
        finish(round);
        assertEquals(PenaltyResponse.ORDINARY, round.response());
        var last = round.current().orElseThrow();
        assertEquals(WON, round.collect(events, () -> play(round, A, second)));
        assertEquals(List.of(new PublicAction.Played(A.seatId(), NONE, CardKind.SHIELD, Card.NO_NUMBER),
                new PublicAction.RoundEnded(OptionalInt.of(A.seatId()))), events);
        assertTrue(round.current().isEmpty());
        assertEquals(0, round.remainingMillis());
        events.clear();
        now += 60_000;
        assertFalse(round.collect(events, round::tick));
        assertEquals(REJECTED, round.collect(events, () -> round.acceptPenalty(A.playerId(), last)));
        assertTrue(events.isEmpty());
        assertEquals(stock, round.stockSize());
        round.verifyOwnership();
    }

    private void finish(ColorCardsRound round) {
        for (int i = 0; round.transitioning() || round.automatic(); i++) {
            assertTrue(i < 8);
            now += round.remainingMillis();
            assertTrue(round.collect(events, round::tick));
        }
    }
}
