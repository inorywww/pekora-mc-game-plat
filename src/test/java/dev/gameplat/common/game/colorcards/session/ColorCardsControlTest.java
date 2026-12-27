package dev.gameplat.common.game.colorcards.session;

import dev.gameplat.engine.control.SeatControl;
import dev.gameplat.engine.games.colorcards.ai.ColorCardsInput;
import dev.gameplat.engine.games.colorcards.ai.ColorCardsIntent.ChooseColor;
import dev.gameplat.engine.games.colorcards.ai.ColorCardsIntent.Play;
import dev.gameplat.engine.games.colorcards.ai.ColorCardsIntent.Simple;
import dev.gameplat.engine.games.colorcards.card.Card;
import dev.gameplat.engine.games.colorcards.card.StandardDeck;
import dev.gameplat.engine.games.colorcards.event.CardEffect;
import dev.gameplat.engine.games.colorcards.event.PublicAction;
import dev.gameplat.engine.games.colorcards.save.ColorCardsSave;
import dev.gameplat.engine.games.colorcards.save.ColorCardsSave.SeatState;
import org.junit.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.Set;
import java.util.UUID;

import static dev.gameplat.common.game.colorcards.session.WheelSessionFixture.*;
import static dev.gameplat.engine.games.colorcards.Presence.*;
import static dev.gameplat.engine.games.colorcards.card.CardColor.*;
import static dev.gameplat.engine.games.colorcards.view.ColorCardsView.Action.*;
import static org.junit.Assert.*;

public class ColorCardsControlTest {
    private static final String WILD = "none/wild/1", RED_ONE = "red/1/1", GREEN_TWO = "green/2/1";
    private long now;
    private int settlements;
    private final List<ColorCardsInput> inputs = new ArrayList<>();

    private ColorCardsSession restore(ColorCardsSave save) throws Exception {
        return ColorCardsSession.restore(TABLE, save, Map.of(42, 0, 13, 2), Map.of(A, "A", B, "B"),
                0, null, () -> now, () -> settlements++, () -> {});
    }

    private ColorCardsSession deal(StandardDeck deck, List<String> first, List<String> second) throws Exception {
        var seats = List.of(new SeatState(42, Optional.of(A), first), new SeatState(13, Optional.of(B), second));
        var stock = new ArrayList<>(deck.contents().stream().map(Card::id).toList());
        stock.removeAll(first);
        stock.removeAll(second);
        stock.remove("red/9/1");
        var save = new ColorCardsSave(ColorCardsSave.versionForDeck(deck), ROUND, seats, Map.of(A, 42, B, 13),
                stock, List.of(), "red/9/1", Optional.empty(), RED, RED, 12, 42, false, true, false, 0, 0,
                false, Optional.empty(), Optional.empty(), 20,
                Optional.of(new ColorCardsSave.OpenDecision(20, 42, "normal", 0, 30_000, 30_000)),
                123, 456, 789, false, OptionalInt.empty());
        var session = restore(save);
        assertTrue(session.updatePresence(A, SEATED));
        assertTrue(session.updatePresence(B, SEATED));
        return session;
    }

    private void expectAt(ColorCardsSession session, long at) {
        now = at - 1;
        assertFalse(session.serverTick());
        now = at;
        assertTrue(session.serverTick());
        assertFalse(session.serverTick());
    }

    @Test
    public void wildAndColorUseDifferentWindowsAndOnlyTheCurrentDriverCanAct() throws Exception {
        var session = deal(StandardDeck.WHEEL, List.of(WILD, RED_ONE), List.of(GREEN_TWO));
        var token = session.view(A).personal().orElseThrow().decision().orElseThrow().token();
        assertFalse(session.controls().assign(42, SeatControl.computer(B), i -> new Simple(DRAW)));
        assertTrue(session.controls().assign(42, SeatControl.computer(A), input -> {
            inputs.add(input);
            return input.actions().contains(PLAY) ? new Play(List.of(WILD)) : new ChooseColor(GREEN);
        }));
        assertTrue(session.view(A).personal().isEmpty());
        assertFalse(session.play(A, token, List.of(WILD)).accepted());
        assertFalse(session.act(A, token, DRAW).accepted());
        assertFalse(session.yieldSeat(A));
        expectAt(session, 3000);
        assertEquals(1, inputs.size());
        var input = inputs.get(0);
        assertEquals(42, input.seat());
        assertEquals(List.of(WILD, RED_ONE), input.hand().stream().map(Card::id).toList());
        assertEquals(input.hand(), input.playable());
        assertEquals(List.of(new ColorCardsInput.SeatCount(42, 2), new ColorCardsInput.SeatCount(13, 1)), input.seats());
        assertTrue(input.history().isEmpty());
        assertThrows(UnsupportedOperationException.class, () -> input.hand().clear());
        assertEquals(Optional.of(A), session.announcedPlayer());
        var played = session.drainFrame().actions();
        assertFalse(played.isEmpty());
        assertTrue(session.tabletop().piles().awaitingColor());
        expectAt(session, 5000);
        assertEquals(2, inputs.size());
        assertEquals(Set.of(CHOOSE_COLOR), inputs.get(1).actions());
        assertEquals(played, inputs.get(1).history());
        assertEquals(GREEN, session.tabletop().piles().faceColor());
        assertTrue(session.view(B).personal().orElseThrow().decision().isPresent());
        session.controls().revoke(42);
        assertEquals(1, session.view(A).personal().orElseThrow().hand().size());
        assertFalse(session.play(A, token, List.of(RED_ONE)).accepted());
    }

    @Test
    public void lastWildOrWheelSettlesOnceWithoutChoiceOrSpin() throws Exception {
        for (String card : List.of(WILD, WHEEL)) {
            now = 0;
            settlements = 0;
            var session = deal(StandardDeck.WHEEL, List.of(card), List.of(GREEN_TWO));
            assertTrue(session.controls().assign(42, SeatControl.computer(A), i -> new Play(List.of(card))));
            expectAt(session, 3000);
            assertEquals(1, settlements);
            assertTrue(session.view(A).settlement().isPresent());
            assertFalse(session.controls().assign(42, SeatControl.computer(A), i -> new Simple(DRAW)));
            now += 30_000;
            assertFalse(session.serverTick());
            assertEquals(1, settlements);
        }
    }

    @Test
    public void automaticDrawRunsOnOriginalClockWithoutCallingStrategy() throws Exception {
        var session = deal(StandardDeck.WHEEL, List.of(RED_ONE, WILD), List.of(GREEN_TWO));
        assertTrue(session.controls().assign(42, SeatControl.computer(A), i -> new Play(List.of(RED_ONE))));
        assertTrue(session.controls().assign(13, SeatControl.computer(B), i -> {
            throw new AssertionError("Forced action should bypass strategy");
        }));
        expectAt(session, 3000);
        session.drainFrame();
        expectAt(session, 6000);
        assertEquals(List.of(new PublicAction.Drew(13, 1)), session.drainFrame().actions().get(0).events());
        assertEquals(42, session.view(null).table().orElseThrow().actingSeat());
    }

    @Test
    public void forcedDrawPrecedesTakeoverAndCannotBeRepeated() throws Exception {
        var session = deal(StandardDeck.WHEEL, List.of(RED_ONE, WILD), List.of(GREEN_TWO));
        var token = session.view(A).personal().orElseThrow().decision().orElseThrow().token();
        assertTrue(session.play(A, token, List.of(RED_ONE)).accepted());
        session.drainFrame();
        assertTrue(session.updatePresence(B, OFFLINE));
        expectAt(session, 3000);
        assertFalse(session.isManaged(13));
        assertEquals(List.of(new PublicAction.Drew(13, 1)), session.drainFrame().actions().get(0).events());
        expectAt(session, 5000);
        assertTrue(session.isManaged(13));
        assertTrue(session.drainFrame().actions().isEmpty());
    }

    @Test
    public void takeoverInheritsThinkingTimeAndStartsNewTimerForWildColor() throws Exception {
        var session = deal(StandardDeck.WHEEL, List.of(RED_ONE, "red/2/1"), List.of(WILD, GREEN_TWO));
        assertTrue(session.updatePresence(B, OFFLINE));
        now = 4000;
        var token = session.view(A).personal().orElseThrow().decision().orElseThrow().token();
        assertTrue(session.play(A, token, List.of(RED_ONE)).accepted());
        expectAt(session, 5000);
        assertTrue(session.isManaged(13));
        assertEquals(OFFLINE, session.presence(13).orElseThrow());
        assertTrue(session.view(B).personal().isEmpty());
        expectAt(session, 7000);
        assertTrue(session.tabletop().piles().awaitingColor());
        expectAt(session, 9000);
        assertEquals(WILD, session.exportSave().topCard());
        assertEquals(GREEN, session.exportSave().currentColor());
    }

    @Test
    public void twoPlayerBonusAndLegacyShieldResponseEachTakeThreeSeconds() throws Exception {
        var bonus = deal(StandardDeck.WHEEL, List.of("red/reverse/1", RED_ONE), List.of(GREEN_TWO));
        assertTrue(bonus.controls().assign(42, SeatControl.computer(A), i ->
                i.actions().contains(PASS_BONUS) ? new Simple(PASS_BONUS) : new Play(List.of("red/reverse/1"))));
        expectAt(bonus, 3000);
        expectAt(bonus, 6000);
        assertEquals(13, bonus.view(null).table().orElseThrow().actingSeat());

        for (var deck : List.of(StandardDeck.LEGACY, StandardDeck.CURRENT)) {
            now = 0;
            String shield = "none/shield/1";
            var session = deal(deck, List.of("red/draw_two/1", RED_ONE), List.of(shield, GREEN_TWO));
            var token = session.view(A).personal().orElseThrow().decision().orElseThrow().token();
            assertTrue(session.play(A, token, List.of("red/draw_two/1")).accepted());
            assertTrue(session.controls().assign(13, SeatControl.computer(B), i -> {
                assertEquals(Set.of(PLAY, ACCEPT_PENALTY), i.actions());
                assertEquals(2, i.penalty());
                return new Play(List.of(shield));
            }));
            expectAt(session, 3000);
            assertEquals(0, session.exportSave().penaltyAmount());
            assertEquals(ColorCardsSave.versionForDeck(deck), session.exportSave().formatVersion());
        }
    }

    @Test
    public void hiddenResultsDoNotAffectInputAndOnlyFinalWheelStageStartsThinking() throws Exception {
        var hit = start(3, 8, 3, () -> now, 5, 40);
        var miss = start(10, 8, 2, () -> now, 5, 40);
        for (var session : List.of(hit, miss)) {
            assertTrue(session.controls().assign(42, SeatControl.computer(A), i -> {
                inputs.add(i);
                return new Play(List.of(WHEEL));
            }));
            expectAt(session, 3000);
        }
        assertEquals(2, inputs.size());
        assertEquals(inputs.get(0), inputs.get(1));
        assertNotEquals(hit.exportSave().pendingWheel(), miss.exportSave().pendingWheel());
        assertTrue(hit.controls().assign(13, SeatControl.computer(B), i -> {
            inputs.add(i);
            return new Simple(DRAW);
        }));
        for (int time : List.of(5000, 6000, 7500, 8500, 9500)) {
            expectAt(hit, time);
            assertEquals(2, inputs.size());
        }
        var history = hit.drainFrame().actions();
        expectAt(hit, 12500);
        assertEquals(3, inputs.size());
        var next = inputs.get(2);
        assertEquals(21, next.hand().size());
        assertEquals(history, next.history());
        assertEquals(List.of(new PublicAction.Drew(13, 8), new PublicAction.Drew(13, 8)),
                history.stream().flatMap(a -> a.events().stream()).filter(PublicAction.Drew.class::isInstance).toList());
        assertTrue(history.get(0).events().contains(new CardEffect.WheelStarted(42, 13)));
    }

    @Test
    public void pausedAndRestoredWindowsPreserveElapsedTimeButOnlyLiveAssignments() throws Exception {
        var session = deal(StandardDeck.WHEEL, List.of(RED_ONE, WILD), List.of(GREEN_TWO));
        assertTrue(session.controls().assign(42, SeatControl.computer(A), i -> new Play(List.of(RED_ONE))));
        now = 1200;
        assertTrue(session.updatePresence(A, OFFLINE));
        assertTrue(session.updatePresence(B, AWAY));
        var paused = session.exportSave();
        var restored = restore(paused);
        assertEquals(SeatControl.player(A), restored.controls().current(42).orElseThrow());
        assertTrue(restored.controls().assign(42, SeatControl.computer(A), i -> new Play(List.of(RED_ONE))));
        for (var game : List.of(session, restored)) {
            now = 10_000;
            assertTrue(game.updatePresence(A, SEATED));
            assertFalse(game.serverTick());
            assertTrue(game.updatePresence(B, SEATED));
            assertTrue(game.view(A).personal().isEmpty());
            expectAt(game, 11_800);
            assertEquals(RED_ONE, game.exportSave().topCard());
        }
    }

    @Test
    public void invalidPlayCannotReadOpponentCardsOrRetryAndExpiredTurnsUseNormalTimeout() throws Exception {
        var session = deal(StandardDeck.WHEEL, List.of(RED_ONE, WILD), List.of(GREEN_TWO));
        now = 3500;
        assertTrue(session.controls().assign(42, SeatControl.computer(A), i -> {
            inputs.add(i);
            return new Play(List.of(GREEN_TWO));
        }));
        var before = session.exportSave();
        assertFalse(session.serverTick());
        assertFalse(session.serverTick());
        assertEquals(1, inputs.size());
        assertEquals(before, session.exportSave());
        assertTrue(session.drainFrame().actions().isEmpty());
        now = 30_000;
        assertTrue(session.controls().assign(42, SeatControl.computer(A), i -> {
            throw new AssertionError("Timeout must win");
        }));
        assertTrue(session.serverTick());
        assertEquals(List.of(new PublicAction.Drew(42, 1)), session.drainFrame().actions().get(0).events());
    }

    @Test
    public void leavingReseatingAndReplacingParticipantInvalidateInFlightDecision() throws Exception {
        var session = deal(StandardDeck.WHEEL, List.of(RED_ONE, WILD), List.of(GREEN_TWO));
        UUID replacement = new UUID(34, 5);
        assertTrue(session.controls().assign(42, SeatControl.computer(A), i -> {
            inputs.add(i);
            assertTrue(session.updatePresence(A, OFFLINE));
            if (inputs.size() == 1) assertTrue(session.updatePresence(A, SEATED));
            else assertTrue(session.takeOverSeat(42, replacement, "New", true));
            return new Play(List.of(RED_ONE));
        }));
        now = 3000;
        assertFalse(session.serverTick());
        assertEquals(SeatControl.computer(A), session.controls().current(42).orElseThrow());
        assertFalse(session.serverTick());
        assertEquals(2, inputs.size());
        assertTrue(session.view(A).personal().isEmpty());
        assertEquals(SeatControl.player(replacement), session.controls().current(42).orElseThrow());
        assertEquals(2, session.view(replacement).personal().orElseThrow().hand().size());
        assertTrue(session.drainFrame().actions().isEmpty());
    }
}
