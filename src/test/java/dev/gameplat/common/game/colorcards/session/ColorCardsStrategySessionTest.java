package dev.gameplat.common.game.colorcards.session;

import dev.gameplat.engine.control.SeatControl;
import dev.gameplat.engine.games.colorcards.RoundRandom;
import dev.gameplat.engine.games.colorcards.ai.ColorCardsInput;
import dev.gameplat.engine.games.colorcards.ai.ColorCardsIntent;
import dev.gameplat.engine.games.colorcards.ai.ColorCardsStrategy;
import dev.gameplat.engine.games.colorcards.card.Card;
import dev.gameplat.engine.games.colorcards.card.StandardDeck;
import dev.gameplat.engine.games.colorcards.save.ColorCardsSave;
import dev.gameplat.engine.games.colorcards.save.ColorCardsSave.OpenDecision;
import dev.gameplat.engine.games.colorcards.save.ColorCardsSave.SeatState;
import dev.gameplat.engine.games.colorcards.view.Settlement.Outcome;
import dev.gameplat.engine.room.GameRoom.Member;
import org.junit.Test;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.UUID;

import static dev.gameplat.common.game.colorcards.session.WheelSessionFixture.*;
import static dev.gameplat.engine.control.SeatControl.ComputerRole.*;
import static dev.gameplat.engine.games.colorcards.Presence.SEATED;
import static dev.gameplat.engine.games.colorcards.card.CardColor.*;
import static org.junit.Assert.*;

public class ColorCardsStrategySessionTest {
    private static final String TOP = "red/9/1", SODA = "none/lightning/1", TWO = "red/draw_two/1";
    private long now;

    private ColorCardsSession load(ColorCardsSave save) throws Exception {
        var game = ColorCardsSession.restore(TABLE, save, Map.of(42, 0, 13, 2), Map.of(), 0, null,
                () -> now, () -> {}, () -> {});
        assertTrue(game.updatePresence(A, SEATED));
        assertTrue(game.updatePresence(B, SEATED));
        return game;
    }

    private void play(ColorCardsSession game, UUID actor, String id) {
        var token = game.view(actor).personal().orElseThrow().decision().orElseThrow().token();
        assertTrue(game.play(actor, token, List.of(id)).accepted());
    }

    private void advance(ColorCardsSession game, long delay) {
        now += delay - 1;
        assertFalse(game.serverTick());
        now++;
        assertTrue(game.serverTick());
    }

    @Test
    public void hiddenHandStockResultsAndElapsedTimeDoNotChangeWheelChoice() throws Exception {
        var inputs = new ArrayList<ColorCardsInput>();
        var intents = new ArrayList<ColorCardsIntent>();
        var outcomes = new ArrayList<ColorCardsSave.PendingWheel>();
        for (int variant = 0; variant < 6; variant++) {
            var mine = List.of(WHEEL, "red/1/1");
            var other = List.of(variant == 1 ? "green/2/1" : "blue/2/1", "blue/3/1");
            var stock = new ArrayList<>(StandardDeck.WHEEL.contents().stream().map(Card::id).toList());
            stock.removeAll(mine);
            stock.removeAll(other);
            stock.removeAll(List.of(SODA, TOP));
            if (variant == 2) Collections.reverse(stock);
            var seats = List.of(new SeatState(42, Optional.of(A), mine), new SeatState(13, Optional.of(B), other));
            var game = load(new ColorCardsSave(3, ROUND, seats, Map.of(A, 42, B, 13), stock, List.of(),
                    TOP, Optional.of(SODA), RED, RED, 12, 42, false, true, false, 0, 8, false,
                    Optional.empty(), Optional.empty(), 20,
                    Optional.of(new OpenDecision(20, 42, "normal", 0, 30_000, 30_000)),
                    123, variant == 5 ? 2 : 3, 321, false, OptionalInt.empty(), variant == 3 ? 10 : 3, Optional.empty()));
            var strategy = new ColorCardsStrategy(42);
            now += variant == 4 ? 5200 : 3000;
            assertTrue(game.controls().assign(42, SeatControl.computer(A), input -> {
                inputs.add(input);
                var intent = strategy.apply(input);
                intents.add(intent);
                return intent;
            }));
            assertTrue(game.serverTick());
            advance(game, 2000);
            advance(game, 1000);
            advance(game, 1500);
            advance(game, 1000);
            outcomes.add(game.exportSave().pendingWheel().orElseThrow());
        }
        assertNotEquals(outcomes.get(0).sector(), outcomes.get(3).sector());
        assertNotEquals(outcomes.get(0).rolled(), outcomes.get(5).rolled());
        assertEquals(6, intents.size());
        assertEquals(1, inputs.stream().distinct().count());
        assertEquals(1, intents.stream().distinct().count());
    }

    @Test
    public void sodaDrawSuppliesTheOnlyDefenseAgainstDrawTwoForEitherRole() {
        for (var role : SeatControl.ComputerRole.values()) {
            var rest = new ArrayList<>(StandardDeck.WHEEL.contents().stream().map(Card::id).toList());
            var order = new ArrayList<>(List.of(SODA, TWO, WHEEL));
            var draw = List.of("red/reverse/1", "green/reverse/1", "blue/skip/1");
            rest.removeAll(order);
            rest.removeAll(draw);
            rest.remove(TOP);
            while (order.size() < 21) order.add(rest.remove(0));
            order.add(TOP);
            order.addAll(draw);
            order.addAll(rest);
            var random = RoundRandom.scripted(42, List.of(42, 13, 60), order, 42, List.of(BLUE, RED));
            var game = ColorCardsSession.start(TABLE, List.of(new Member(A, 0, 42), new Member(B, 1, 13),
                    new Member(C, 3, 60)), Map.of(), random, () -> now, () -> {});
            assertTrue(game.assignComputer(60, SeatControl.computer(C), role, 501));
            advance(game, 2000);
            play(game, A, SODA);
            advance(game, 2000);
            play(game, B, TWO);
            advance(game, 2000);
            assertEquals(10, game.exportSave().seats().get(2).hand().size());
            advance(game, 3000);
            var state = game.exportSave();
            assertEquals(2, state.penaltyAmount());
            assertEquals(13, state.actingSeat());
            assertFalse(state.clockwise());
            assertFalse(state.seats().get(2).hand().contains("red/reverse/1"));
        }
    }

    @Test
    public void emptyStockPassesOnlyOnceAndCompletesSavedBlockedRunOnEveryDeck() throws Exception {
        for (var deck : StandardDeck.values()) {
            // 真牌组含万能牌。用旧档中的连续空过计数模拟最后一席，另测前一席未空过的分支。
            for (int blocked = 0; blocked <= 1; blocked++) {
                var held = new ArrayList<>(deck.contents().stream().map(Card::id).toList());
                held.removeAll(List.of(TOP, "blue/2/1"));
                var seats = List.of(new SeatState(42, Optional.of(A), List.of("blue/2/1")),
                        new SeatState(13, Optional.of(B), held));
                var game = load(new ColorCardsSave(ColorCardsSave.versionForDeck(deck), ROUND, seats,
                        Map.of(A, 42, B, 13), List.of(), List.of(), TOP, Optional.empty(), RED, RED, 117,
                        42, false, true, false, 0, 0, false, Optional.empty(), Optional.empty(), 121,
                        Optional.of(new OpenDecision(121, 42, "auto_normal", 0, 30_000, 30_000, blocked)),
                        123, 456, 789, false, OptionalInt.empty()));
                assertTrue(game.assignComputer(42, SeatControl.computer(A), DISCONNECTED_PLAYER, 99));
                assertTrue(game.assignComputer(13, SeatControl.computer(B), REGULAR, 100));
                advance(game, 3000);
                assertEquals(blocked == 1, game.isSettled());
                if (blocked == 1) {
                    var result = game.view(null).settlement().orElseThrow();
                    assertTrue(result.entries().stream().allMatch(e -> e.outcome() == Outcome.DRAW));
                } else {
                    assertEquals(13, game.exportSave().actingSeat());
                    assertTrue(game.exportSave().stock().isEmpty());
                    advance(game, 3000);
                    assertTrue(game.exportSave().seats().get(1).hand().size() < held.size());
                }
            }
        }
    }
}
