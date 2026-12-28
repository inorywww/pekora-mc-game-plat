package dev.gameplat.engine.games.colorcards;

import dev.gameplat.engine.Presence;
import dev.gameplat.engine.games.colorcards.card.StandardDeck;
import dev.gameplat.engine.games.colorcards.event.CardEffect;
import dev.gameplat.engine.games.colorcards.save.ColorCardsSave;
import dev.gameplat.engine.games.colorcards.view.ColorCardsView.Action;
import dev.gameplat.engine.games.colorcards.view.ColorCardsView.Decision;
import dev.gameplat.engine.room.GameRoom.Member;
import org.junit.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import static dev.gameplat.engine.games.colorcards.RoundFixture.*;
import static dev.gameplat.engine.games.colorcards.card.CardColor.RED;
import static dev.gameplat.engine.games.colorcards.view.ColorCardsView.Action.*;
import static org.junit.Assert.*;

/** 构造两局只差一张私牌的牌序，比较公开时钟、飞牌事件和实际操作。 */
public class AutomaticActionTest {
    private long now;

    private record Scene(Action action, int seconds, Member actor) {}
    private static final List<Scene> SCENES = List.of(new Scene(DRAW, 30, A),
            new Scene(ACCEPT_PENALTY, 15, A), new Scene(ACCEPT_LIGHTNING, 10, B),
            new Scene(PASS_BONUS, 10, A));

    private ColorCardsGame start(Scene scene, boolean canPlay) {
        var cards = new ArrayList<String>();
        boolean soda = scene.action() == ACCEPT_LIGHTNING;
        boolean bonus = scene.action() == PASS_BONUS;
        for (int i = 0; i < 7; i++) {
            String first = "blue/" + i + "/1";
            String second = "red/" + i + "/1";
            if (i == 0 && bonus) first = "red/reverse/1";
            if (i == 0 && soda) first = "none/lightning/1";
            if (i == 1 && canPlay) {
                if (soda) second = "none/shield/1";
                else first = "none/shield/1";
            }
            cards.add(first);
            cards.add(second);
        }
        cards.add(scene.action() == ACCEPT_PENALTY ? "red/draw_two/1" : "red/9/1");
        for (var card : StandardDeck.CURRENT.contents()) if (!cards.contains(card.id())) cards.add(card.id());
        var members = List.of(A, B);
        var random = RoundRandom.scripted(42, List.of(A.seatId(), B.seatId()), cards, A.seatId(), List.of(RED),
                StandardDeck.CURRENT);
        now = 0;
        var game = ColorCardsGame.start(members, random, () -> now);
        now = 2000;
        assertTrue(game.tick());
        if (soda || bonus) {
            var result = game.playWithEvents(A.playerId(), decision(game, A).token(), List.of(cards.get(0)));
            assertTrue(result.reply().accepted());
            if (soda) {
                assertEquals(2000, game.publicTurn().orElseThrow().transitionMillis());
                assertTrue(game.view(B.playerId()).personal().orElseThrow().decision().isEmpty());
                now += 2000;
                assertTrue(game.tick());
            } else {
                assertTrue(result.action().events().contains(new CardEffect.BonusGranted(A.seatId())));
            }
        }
        return game;
    }

    private static Decision decision(ColorCardsGame game, Member member) {
        return game.view(member.playerId()).personal().orElseThrow().decision().orElseThrow();
    }

    @Test
    public void privateDeadlineDoesNotChangePublicTimerUntilTheActionFires() {
        for (var scene : SCENES) {
            var auto = start(scene, false);
            var manual = start(scene, true);
            var actor = scene.actor();
            var other = actor == A ? B : A;
            var decision = decision(auto, actor);
            assertTrue(decision.automatic());
            assertEquals(Set.of(scene.action()), decision.actions());
            assertFalse(decision(manual, actor).automatic());
            assertTrue(decision(manual, actor).actions().contains(PLAY));
            now += 2999;
            assertFalse(auto.tickWithEvents().advanced());
            assertEquals(auto.publicSeats(), manual.publicSeats());
            assertEquals(auto.publicPiles(), manual.publicPiles());
            assertEquals(auto.publicTurn(), manual.publicTurn());
            assertEquals(auto.view(null).table(), manual.view(null).table());
            assertEquals(auto.view(other.playerId()).table(), manual.view(other.playerId()).table());
            assertTrue(auto.view(other.playerId()).personal().orElseThrow().decision().isEmpty());
            assertEquals(scene.seconds() * 1000L - 2999, auto.view(null).table().orElseThrow().remainingMillis());
            now++;
            assertFalse(auto.act(actor.playerId(), decision.token(), scene.action()).accepted());
            assertFalse(manual.tick());
            var result = auto.tickWithEvents();
            assertTrue(result.advanced());
            assertFalse(result.action().events().isEmpty());
            assertFalse(auto.tick());
            assertEquals(manual.actWithEvents(actor.playerId(), decision(manual, actor).token(), scene.action()).action(),
                    result.action());
            assertEquals(auto.publicSeats(), manual.publicSeats());
            assertEquals(auto.publicTurn(), manual.publicTurn());
            assertEquals(auto.publicPiles(), manual.publicPiles());
        }
    }

    @Test
    public void onlyTheActorCanResolveAnAutomaticWindowEarlyAndAtMostOnce() {
        for (var scene : SCENES) {
            var game = start(scene, false);
            var actor = scene.actor();
            var token = decision(game, actor).token();
            assertFalse(game.act((actor == A ? B : A).playerId(), token, scene.action()).accepted());
            assertFalse(game.act(actor.playerId(), token, PASS_EMPTY).accepted());
            now += 2999;
            var result = game.actWithEvents(actor.playerId(), token, scene.action());
            assertTrue(result.reply().accepted());
            assertFalse(result.action().events().isEmpty());
            if (scene.action() == PASS_BONUS) {
                assertEquals(List.of(new CardEffect.TurnPassed(actor.seatId(), true)), result.action().events());
            }
            var resolved = game.exportSnapshot();
            assertFalse(game.act(actor.playerId(), token, scene.action()).accepted());
            assertEquals(resolved, game.exportSnapshot());
            now++;
            assertFalse(game.tick());
            assertEquals(resolved.seats(), game.exportSnapshot().seats());
            assertEquals(resolved.stock(), game.exportSnapshot().stock());
        }
    }

    @Test
    public void pauseReloadAndTakeoverPreserveDeadlineAndInvalidateTokens() throws Exception {
        for (var scene : SCENES) {
            var game = start(scene, false);
            var actor = scene.actor();
            var token = decision(game, actor).token();
            now += 1250;
            game.updatePresence(actor.playerId(), Presence.OFFLINE);
            assertEquals(5000, game.view(null).table().orElseThrow().remainingMillis());
            game.updatePresence((actor == A ? B : A).playerId(), Presence.AWAY);
            var save = game.exportSnapshot();
            now += 90_000;
            var restored = ColorCardsGame.restore(save, () -> now);
            assertTrue(restored.paused());
            assertEquals(save, restored.exportSnapshot());
            assertTrue(restored.takeOverSeat(actor.seatId(), C.playerId(), true));
            assertTrue(restored.resume(C.playerId()));
            assertTrue(restored.view(actor.playerId()).personal().isEmpty());
            assertFalse(restored.act(actor.playerId(), token, scene.action()).accepted());
            assertFalse(restored.act(C.playerId(), token, scene.action()).accepted());
            var replacement = decision(restored, C);
            assertTrue(replacement.automatic());
            assertEquals(scene.seconds() * 1000L - 1250, restored.view(null).table().orElseThrow().remainingMillis());
            now += 1749;
            assertFalse(restored.tick());
            now++;
            assertTrue(restored.tick());
            assertFalse(restored.tick());
            assertFalse(restored.act(C.playerId(), replacement.token(), scene.action()).accepted());
        }
    }

    @Test
    public void reloadDoesNotReplayAnAlreadyAppliedLegacyDrawOrPenalty() throws Exception {
        for (var scene : SCENES.subList(0, 2)) {
            var game = start(scene, false);
            var before = game.exportSnapshot();
            now += 3000;
            assertTrue(game.tick());
            var done = game.exportSnapshot();
            int duration = scene.action() == DRAW ? 2150 : 2850;
            var past = new ColorCardsSave.OpenDecision(before.decisionSequence(), A.seatId(), "after_turn",
                    600, duration, duration);
            // 旧自动摸牌和已接受惩罚都停留在原席，计时结束仅负责交给下家。
            var legacy = new ColorCardsSave(done.formatVersion(), done.roundId(), done.seats(), done.seatHistory(),
                    done.stock(), done.discards(), done.topCard(), done.lightningCard(), done.currentColor(),
                    done.lightningColor(), before.turnNumber(), A.seatId(), false, true, false,
                    0, 0, false, Optional.empty(), Optional.empty(), before.decisionSequence(), Optional.of(past),
                    done.shuffleSeed(), done.lightningSeed(), done.colorChoiceSeed(), false, done.winner());
            var restored = ColorCardsGame.restore(legacy, () -> now);
            restored.updatePresence(A.playerId(), Presence.SEATED);
            restored.updatePresence(B.playerId(), Presence.SEATED);
            now += duration - 601;
            assertFalse(restored.tick());
            now++;
            var result = restored.tickWithEvents();
            assertTrue(result.advanced());
            assertTrue(result.action().events().isEmpty());
            assertEquals(done.seats(), restored.exportSnapshot().seats());
            assertEquals(done.stock(), restored.exportSnapshot().stock());
            assertEquals(B.seatId(), decision(restored, B).token().seat());
        }
    }
}
