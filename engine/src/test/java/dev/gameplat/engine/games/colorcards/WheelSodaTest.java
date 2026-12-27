package dev.gameplat.engine.games.colorcards;

import dev.gameplat.engine.games.colorcards.card.Card;
import dev.gameplat.engine.games.colorcards.card.CardColor;
import dev.gameplat.engine.games.colorcards.card.StandardDeck;
import dev.gameplat.engine.games.colorcards.event.CardEffect;
import dev.gameplat.engine.games.colorcards.event.LightningEffect;
import dev.gameplat.engine.games.colorcards.event.PublicAction;
import dev.gameplat.engine.room.GameRoom.Member;
import org.junit.Test;

import java.util.ArrayList;
import java.util.List;

import static dev.gameplat.engine.games.colorcards.ColorCardsRound.Result.*;
import static dev.gameplat.engine.games.colorcards.RoundFixture.*;
import static dev.gameplat.engine.games.colorcards.card.CardColor.*;
import static org.junit.Assert.*;

/** 新牌组中，普通进入席位时先自动结算汽水，只有普通惩罚能开反制窗口。 */
public class WheelSodaTest {
    private static final String SODA = "none/lightning/1";
    private static final String TWO = "red/draw_two/1";
    private static final String WHEEL = "none/wheel/1";
    private final Time time = new Time();

    private ColorCardsRound start(List<Member> members, List<String> prefix, List<CardColor> strikes, String... draws) {
        return timed(StandardDeck.WHEEL, time, members, prefix, "red/9/1", strikes, draws);
    }

    private void finishSoda(ColorCardsRound round) {
        assertFalse(round.awaitingLightning());
        assertEquals(PublicTimer.NONE, round.publicTimer());
        assertTrue(round.current().isEmpty());
        assertEquals(2_000, round.remainingMillis());
        time.now += 1_999;
        assertFalse(round.tick());
        time.now++;
        assertTrue(round.tick());
        round.verifyOwnership();
    }

    @Test
    public void hitDealsTwoImmediatelyAndLeavesTheFullNormalTurn() {
        var round = start(List.of(A, B), List.of(SODA), List.of(RED), "green/3/1", "blue/4/1");
        var old = round.current().orElseThrow();
        play(round, A, SODA);
        assertEquals(0, round.lightningPower());
        assertEquals(List.of("green/3/1", "blue/4/1"), round.hand(B.seatId()).stream().skip(7).map(Card::id).toList());
        assertEquals(REJECTED, round.acceptLightning(A.playerId(), old));
        finishSoda(round);
        var next = round.current().orElseThrow();
        assertEquals(B.seatId(), next.seat());
        assertEquals(old.number() + 1, next.number());
        assertEquals(REJECTED, round.acceptLightning(B.playerId(), next));
        assertEquals(30_000, round.remainingMillis());
        assertEquals(9, round.handSize(B.seatId()));
        assertTrue(round.canDraw());
    }

    @Test
    public void missedSodaStopsGrowingAtEightAndNeverAddsAResponseWindow() {
        var round = start(List.of(A, B), List.of(SODA, "red/0/1", "red/1/1", "red/2/1",
                "red/3/1", "red/4/1", "red/5/1", "red/6/1"),
                List.of(BLUE, BLUE, BLUE, BLUE, BLUE, BLUE, BLUE, RED));
        play(round, A, SODA);
        for (int i = 0; i < 7; i++) {
            finishSoda(round);
            assertEquals(Math.min(8, 3 + i), round.lightningPower());
            assertEquals(30_000, round.remainingMillis());
            assertNotEquals(REJECTED, play(round, i % 2 == 0 ? B : A, "red/" + i + "/1"));
        }
        finishSoda(round);
        assertEquals(0, round.lightningPower());
        assertEquals(A.seatId(), round.current().orElseThrow().seat());
        assertEquals(7 - 4 + 8, round.handSize(A.seatId()));
        assertEquals(30_000, round.remainingMillis());
    }

    @Test
    public void secondBottleIsBlockedAndTheSkippedSeatStillTakesTheHitFirst() {
        var round = start(List.of(A, B, C), List.of(SODA, "red/skip/1", WHEEL, "red/2/1", "none/lightning/2"),
                List.of(BLUE, RED));
        play(round, A, SODA);
        finishSoda(round);
        assertEquals(3, round.lightningPower());
        assertEquals(REJECTED, play(round, B, "none/lightning/2"));
        var events = new ArrayList<PublicAction.Event>();
        round.collect(events, () -> play(round, B, "red/skip/1"));
        int seat = C.seatId();
        assertEquals(List.of(new LightningEffect.Passed(B.seatId(), seat, true, 3),
                new LightningEffect.Checked(seat, RED, RED, 3), new LightningEffect.Accepted(seat, 3),
                new PublicAction.Drew(seat, 3), new CardEffect.Skipped(B.seatId(), seat)), events.subList(1, events.size()));
        assertEquals(10, round.handSize(seat));
        assertTrue(round.confirmingSkip());
        assertEquals(2_000, round.transitionMillis());
        var window = round.current().orElseThrow();
        assertEquals(REJECTED, round.acceptLightning(C.playerId(), window));
        assertEquals(PASSED, round.confirmSkip(C.playerId(), window));
        assertEquals(10, round.handSize(seat));
        assertEquals(A.seatId(), round.current().orElseThrow().seat());
        assertEquals(30_000, round.remainingMillis());
    }

    // A 出汽水，B 未中后打出摸二。C 原手没有反制，汽水命中后用最新手牌判断。
    private ColorCardsRound combined(String... draws) {
        var round = start(List.of(A, B, C), List.of(SODA, TWO, WHEEL), List.of(BLUE, RED), draws);
        play(round, A, SODA);
        finishSoda(round);
        assertEquals(EFFECT_PENDING, play(round, B, TWO));
        assertEquals(2, round.penaltyAmount());
        assertEquals(10, round.handSize(C.seatId()));
        finishSoda(round);
        assertEquals(PenaltyResponse.ORDINARY, round.response());
        assertEquals(C.seatId(), round.current().orElseThrow().seat());
        assertEquals(15_000, round.publicRemainingMillis());
        return round;
    }

    @Test
    public void sodaDrawCanEnableAnImmediateFullLengthDefense() {
        for (String defense : List.of("red/reverse/1", "red/skip/1")) {
            var round = combined(defense, "green/reverse/1", "blue/skip/1");
            assertFalse(round.automatic());
            assertEquals(15_000, round.remainingMillis());
            assertEquals(List.of(defense), round.responseCards(C.seatId()).stream().map(Card::id).toList());
            assertEquals(REJECTED, play(round, C, WHEEL));
            assertEquals(EFFECT_PENDING, play(round, C, defense));
            assertEquals(2, round.penaltyAmount());
            assertEquals(defense.equals("red/reverse/1") ? B.seatId() : A.seatId(), round.turn().seat());
            round.verifyOwnership();
        }
    }

    @Test
    public void undefendedOrdinaryPenaltyCanBeClickedOrExpireOnceAfterTheHit() {
        for (boolean click : List.of(true, false)) {
            var round = combined("green/reverse/1", "blue/skip/1", "blue/4/1");
            var window = round.current().orElseThrow();
            assertTrue(round.automatic());
            assertEquals(3_000, round.remainingMillis());
            assertEquals(REJECTED, play(round, C, WHEEL));
            time.now += 2_999;
            assertFalse(round.tick());
            assertEquals(10, round.handSize(C.seatId()));
            if (click) assertEquals(ACCEPTED, round.acceptPenalty(C.playerId(), window));
            else {
                time.now++;
                assertEquals(REJECTED, round.acceptPenalty(C.playerId(), window));
                assertTrue(round.tick());
            }
            assertEquals(REJECTED, round.acceptPenalty(C.playerId(), window));
            assertEquals(12, round.handSize(C.seatId()));
            assertEquals(0, round.penaltyAmount());
            time.finish(round);
            assertEquals(A.seatId(), round.current().orElseThrow().seat());
        }
    }

    @Test
    public void sodaDoesNotCountTowardTheTwelveCardCap() {
        String first = "none/wild_draw_four/1", second = "none/wild_draw_four/2";
        var round = start(List.of(A, B, C), List.of(SODA, TWO, "blue/draw_two/1", first, second, WHEEL),
                List.of(BLUE, RED), "red/reverse/1", "red/skip/1", "red/draw_two/2");
        time.play(round, A, SODA);
        time.play(round, B, TWO);
        assertEquals(EFFECT_PENDING, play(round, C, "blue/draw_two/1"));
        for (var actor : List.of(A, B)) {
            assertEquals(EFFECT_PENDING, play(round, actor, actor == A ? first : second));
            assertEquals(EFFECT_PENDING, round.chooseColor(actor.playerId(), round.current().orElseThrow(), RED));
        }
        assertEquals(12, round.penaltyAmount());
        assertEquals(REJECTED, play(round, C, "red/draw_two/2"));
        assertEquals(List.of("red/reverse/1", "red/skip/1"),
                round.responseCards(C.seatId()).stream().map(Card::id).toList());
        assertEquals(ACCEPTED, round.acceptPenalty(C.playerId(), round.current().orElseThrow()));
        assertEquals(7 + 3 - 1 + 12, round.handSize(C.seatId()));
        round.verifyOwnership();
    }
}
