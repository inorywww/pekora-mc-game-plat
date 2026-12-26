package dev.gameplat.engine.games.colorcards.api;

import dev.gameplat.engine.games.colorcards.ColorCardsGame;
import dev.gameplat.engine.games.colorcards.Presence;
import dev.gameplat.engine.games.colorcards.RoundRandom;
import dev.gameplat.engine.games.colorcards.card.Card;
import dev.gameplat.engine.games.colorcards.card.CardKind;
import dev.gameplat.engine.games.colorcards.card.StandardDeck;
import dev.gameplat.engine.games.colorcards.event.CardEffect;
import dev.gameplat.engine.games.colorcards.event.LightningEffect;
import dev.gameplat.engine.games.colorcards.event.PublicAction.*;
import dev.gameplat.engine.games.colorcards.save.SnapshotException;
import dev.gameplat.engine.games.colorcards.view.ColorCardsView.Decision;
import dev.gameplat.engine.games.colorcards.view.Settlement;
import dev.gameplat.engine.room.GameRoom.Member;
import org.junit.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.OptionalInt;
import java.util.Set;
import java.util.UUID;

import static dev.gameplat.engine.games.colorcards.card.CardColor.*;
import static dev.gameplat.engine.games.colorcards.view.ColorCardsView.Action.*;
import static dev.gameplat.engine.games.colorcards.view.Settlement.Outcome.LOSS;
import static dev.gameplat.engine.games.colorcards.view.Settlement.Outcome.WIN;
import static org.junit.Assert.*;

public class ColorCardsGameTest {
    private static final UUID A = new UUID(0, 1);
    private static final UUID B = new UUID(0, 2);
    private static final UUID WATCHER = new UUID(0, 3);
    private static final List<Member> MEMBERS = List.of(new Member(B, 3, 0), new Member(A, 1, 2));
    private long now;

    private ColorCardsGame start(String first, String second) {
        var ids = new ArrayList<>(List.of(first, second,
                "red/1/1", "blue/1/1", "red/2/1", "blue/2/1", "red/3/1", "blue/3/1",
                "red/4/1", "blue/4/1", "red/5/1", "blue/5/1", "red/6/1", "red/8/1",
                "red/9/1", "red/0/2", "green/6/1"));
        for (Card card : StandardDeck.CURRENT.contents()) {
            if (!ids.contains(card.id())) ids.add(card.id());
        }
        var random = RoundRandom.scripted(42, List.of(2, 0), ids, 2, List.of(RED), StandardDeck.CURRENT);
        var game = ColorCardsGame.start(MEMBERS, random, () -> now);
        now += 2_000L;
        assertTrue(game.tick());
        return game;
    }

    private static Decision decision(ColorCardsGame game, UUID actor) {
        return game.view(actor).personal().orElseThrow().decision().orElseThrow();
    }

    @Test
    public void playEventsUseLogicalSeatAndSubmissionOrderWithoutReplay() {
        var game = start("red/0/1", "red/7/1");
        var token = decision(game, A).token();
        var cards = List.of("red/5/1", "red/4/1", "red/3/1", "red/2/1", "red/1/1");
        for (var rejected : List.of(game.playWithEvents(B, token, cards),
                game.playWithEvents(A, token, List.of("red/1/1", "red/1/1")),
                game.playWithEvents(A, token, List.of("red/7/1")))) {
            assertFalse(rejected.reply().accepted());
            assertTrue(rejected.action().events().isEmpty());
        }

        var combo = game.playWithEvents(A, token, cards);
        assertTrue(combo.reply().accepted());
        assertEquals(List.of(new Played(2, RED, CardKind.NUMBER, 5), new Played(2, RED, CardKind.NUMBER, 4),
                new Played(2, RED, CardKind.NUMBER, 3), new Played(2, RED, CardKind.NUMBER, 2),
                new Played(2, RED, CardKind.NUMBER, 1)), combo.action().events());
        var stale = game.playWithEvents(A, token, cards);
        assertFalse(stale.reply().accepted());
        assertTrue(stale.action().events().isEmpty());

        var single = game.playWithEvents(B, decision(game, B).token(), List.of("red/7/1"));
        assertEquals(List.of(new Played(0, RED, CardKind.NUMBER, 7)), single.action().events());
        var one = game.playWithEvents(A, decision(game, A).token(), List.of("red/6/1"));
        assertTrue(one.reply().announceOne());
        assertEquals(List.of(new Played(2, RED, CardKind.NUMBER, 6), new AnnouncedOne(2)), one.action().events());
    }

    @Test
    public void clearingToZeroNeverAnnouncesAnIntermediateSingle() {
        var game = start("red/clear_color/1", "red/7/1");
        var end = game.playWithEvents(A, decision(game, A).token(), List.of("red/clear_color/1"));
        assertTrue(end.reply().accepted());
        assertFalse(end.reply().announceOne());
        assertEquals(List.of(new Played(2, RED, CardKind.CLEAR_COLOR, -1), new Cleared(2, 7),
                new RoundEnded(OptionalInt.of(2))),
                end.action().events());
        assertTrue(game.view(A).settlement().isPresent());
    }

    @Test
    public void snapshotsSeparateHandsDecisionsAndSpectator() {
        var game = start("red/0/1", "red/7/1");
        var a = game.view(A);
        var b = game.view(B);
        var watch = game.view(WATCHER);
        assertEquals(a.table(), watch.table());
        assertEquals(b.seats(), watch.seats());
        assertTrue(watch.personal().isEmpty());
        assertEquals(109, watch.table().orElseThrow().stockSize());
        var mine = a.personal().orElseThrow();
        var theirs = b.personal().orElseThrow();
        assertTrue(theirs.decision().isEmpty());
        assertEquals(7, mine.hand().size());
        assertEquals(7, theirs.hand().size());
        assertTrue(mine.hand().stream().noneMatch(theirs.hand()::contains));
        assertEquals(mine.hand(), decision(game, A).playable());
        assertEquals(Set.of(PLAY, DRAW), decision(game, A).actions());
        assertTrue(decision(game, A).combinationsAllowed());
        assertThrows(UnsupportedOperationException.class, mine.hand()::clear);
        assertFalse(game.act(WATCHER, decision(game, A).token(), DRAW).accepted());
        assertFalse(game.play(B, decision(game, A).token(), List.of("red/0/1")).accepted());
        assertFalse(game.play(A, decision(game, A).token(), List.of("red/7/1")).accepted());
        assertEquals(a, game.view(A));
    }

    // 只剩 A 最后一张牌时改变绑定，确保战绩来自实际终局而非开局名单。
    private ColorCardsGame beforeLastPlay() {
        var game = start("red/0/1", "red/7/1");
        assertTrue(game.play(A, decision(game, A).token(),
                List.of("red/0/1", "red/1/1", "red/2/1", "red/3/1", "red/4/1")).accepted());
        assertTrue(game.play(B, decision(game, B).token(), List.of("red/7/1")).accepted());
        assertTrue(game.play(A, decision(game, A).token(), List.of("red/5/1")).accepted());
        assertTrue(game.play(B, decision(game, B).token(), List.of("red/8/1")).accepted());
        return game;
    }

    private static void finishAndCheck(ColorCardsGame game, UUID actor, Map<UUID, Settlement.Outcome> expected) {
        var token = decision(game, actor).token();
        assertTrue(game.play(actor, token, List.of("red/6/1")).accepted());
        var record = game.view(null).settlement().orElseThrow().toMatchRecord();
        assertEquals(token.roundId(), record.settlementId());
        assertEquals(expected, record.results());
    }

    @Test
    public void computerSeatCannotResumeAloneOrBeGivenToSomeoneElse() throws Exception {
        var game = ColorCardsGame.start(MEMBERS, 123, Set.of(0));
        assertFalse(game.yieldSeat(B));
        assertTrue(game.updatePresence(A, Presence.AWAY));
        assertTrue(game.paused());
        assertFalse(game.resume(B));
        var save = game.exportSnapshot();
        var loaded = ColorCardsGame.restore(save, () -> now, Set.of(0));
        now += 60_000;
        assertFalse(loaded.tick());
        assertTrue(loaded.updatePresence(B, Presence.OFFLINE));
        assertFalse(loaded.takeOverSeat(0, WATCHER, true));
        assertTrue(loaded.updatePresence(B, Presence.SEATED));
        assertTrue(loaded.updatePresence(A, Presence.SEATED));
        assertFalse(loaded.paused());
        assertThrows(IllegalArgumentException.class, () -> ColorCardsGame.start(MEMBERS, 123, Set.of(0, 2)));
        assertThrows(SnapshotException.class, () -> ColorCardsGame.restore(save, () -> now, Set.of(1)));
    }

    @Test
    public void offlinePlayerStillReceivesLoss() {
        var game = beforeLastPlay();
        assertTrue(game.updatePresence(B, Presence.OFFLINE));
        finishAndCheck(game, A, Map.of(A, WIN, B, LOSS));
    }

    @Test
    public void replacementReceivesWinInsteadOfOriginalPlayer() {
        var game = beforeLastPlay();
        assertTrue(game.updatePresence(A, Presence.OFFLINE));
        assertTrue(game.takeOverSeat(game.seatOf(A).orElseThrow(), WATCHER, true));
        finishAndCheck(game, WATCHER, Map.of(WATCHER, WIN, B, LOSS));
    }

    @Test
    public void yieldedSeatWithoutReplacementHasNoPersonalResult() {
        var game = beforeLastPlay();
        assertTrue(game.yieldSeat(B));
        finishAndCheck(game, A, Map.of(A, WIN));
    }

    @Test
    public void fullRoundAndFreshRoundRejectsPreviousToken() {
        var game = start("red/0/1", "red/7/1");
        var old = decision(game, A).token();
        assertTrue(game.act(A, old, DRAW).accepted());
        assertTrue(game.view(A).personal().orElseThrow().decision().isEmpty());
        assertFalse(game.act(A, old, KEEP).accepted());
        assertTrue(game.act(B, decision(game, B).token(), DRAW).accepted());
        assertTrue(game.play(A, decision(game, A).token(),
                List.of("red/0/1", "red/1/1", "red/2/1", "red/3/1", "red/4/1")).accepted());
        assertTrue(game.play(B, decision(game, B).token(), List.of("red/7/1")).accepted());
        assertTrue(game.play(A, decision(game, A).token(), List.of("red/5/1")).accepted());
        assertTrue(game.play(B, decision(game, B).token(), List.of("red/8/1")).accepted());
        assertTrue(game.play(A, decision(game, A).token(), List.of("red/0/2")).announceOne());
        assertTrue(decision(game, B).automatic());
        now += 3000;
        assertTrue(game.tick());
        var last = decision(game, A).token();
        assertTrue(game.play(A, last, List.of("red/6/1")).accepted());
        var end = game.view(A);
        assertEquals(end, game.view(B));
        assertEquals(end, game.view(WATCHER));
        assertTrue(end.personal().isEmpty());
        assertTrue(end.table().isEmpty());
        assertEquals(new Settlement(old.roundId(), List.of(new Settlement.Entry(2, A, WIN, 0),
                new Settlement.Entry(0, B, LOSS, 7))), end.settlement().orElseThrow());
        assertFalse(game.act(A, last, DRAW).accepted());
        assertEquals(end, game.view(A));

        var next = start("red/0/1", "red/7/1");
        assertEquals(old.number(), decision(next, A).token().number());
        assertNotEquals(old.roundId(), next.view(A).roundId());
        var before = next.view(A);
        assertFalse(next.act(A, old, DRAW).accepted());
        assertEquals(before, next.view(A));
    }

    @Test
    public void voluntaryAndTimedDrawsAreIsolatedByRequest() {
        var game = start("red/0/1", "red/7/1");
        var token = decision(game, A).token();
        var draw = game.actWithEvents(A, token, DRAW);
        assertTrue(draw.reply().accepted());
        assertEquals(List.of(new Drew(2, 1)), draw.action().events());
        assertTrue(game.actWithEvents(A, token, DRAW).action().events().isEmpty());
        assertTrue(game.tickWithEvents().action().events().isEmpty());
        now += 30000;
        var timeout = game.tickWithEvents();
        assertTrue(timeout.advanced());
        assertEquals(List.of(new Drew(0, 1)), timeout.action().events());
        assertFalse(game.tickWithEvents().advanced());
    }

    @Test
    public void forcedDrawsAreSentOnSeparateTicksAfterPlayOrChoice() {
        // B 有红 8，组合以绿 6 盖顶才会断色。A 第二个摸到绿 6，下一轮才可打出。
        var game = start("green/6/2", "blue/7/1");
        var play = game.playWithEvents(A, decision(game, A).token(), List.of("red/6/1", "green/6/2"));
        assertEquals(List.of(new Played(2, RED, CardKind.NUMBER, 6), new Played(2, GREEN, CardKind.NUMBER, 6)),
                play.action().events());
        verifyNextDraws(game);

        var wild = start("none/wild/1", "blue/7/1");
        wild.play(A, decision(wild, A).token(), List.of("none/wild/1"));
        var choice = wild.chooseColorWithEvents(A, decision(wild, A).token(), GREEN);
        assertEquals(List.of(new CardEffect.ColorChosen(2, GREEN)), choice.action().events());
        verifyNextDraws(wild);
    }

    private void verifyNextDraws(ColorCardsGame game) {
        for (var actor : List.of(B, A, B)) {
            var decision = decision(game, actor);
            assertTrue(decision.automatic());
            assertEquals(Set.of(DRAW), decision.actions());
            assertEquals(30000, game.view(WATCHER).table().orElseThrow().remainingMillis());
            now += 2999;
            assertFalse(game.tick());
            now++;
            assertFalse(game.act(actor, decision.token(), DRAW).accepted());
            assertEquals(List.of(new Drew(decision.token().seat(), 1)), game.tickWithEvents().action().events());
            assertFalse(game.tick());
        }
        assertFalse(decision(game, A).automatic());
    }

    @Test
    public void timeoutAnnouncesChosenColorBeforeSendingDrawFour() {
        var game = start("none/wild_draw_four/1", "none/shield/1");
        var pending = game.playWithEvents(A, decision(game, A).token(), List.of("none/wild_draw_four/1"));
        assertEquals(List.of(new Played(2, NONE, CardKind.WILD_DRAW_FOUR, Card.NO_NUMBER)),
                pending.action().events());
        now += 10000;
        var timeout = game.tickWithEvents();
        assertTrue(timeout.advanced());
        // A 剩下的六张均为红色，超时选色确定。
        assertEquals(List.of(new CardEffect.ColorChosen(2, RED),
                new CardEffect.PenaltySent(2, 0, CardKind.WILD_DRAW_FOUR, 4)), timeout.action().events());
        assertTrue(game.tickWithEvents().action().events().isEmpty());
    }

    @Test
    public void restoringMidChoicePreservesTimeoutAndDispatchesPenaltyOnlyOnce() throws Exception {
        var original = start("none/wild_draw_four/1", "none/shield/1");
        assertTrue(original.play(A, decision(original, A).token(), List.of("none/wild_draw_four/1")).accepted());
        now += 3_000;
        var restored = ColorCardsGame.restore(original.exportSnapshot(), () -> now);
        assertTrue(restored.paused());
        assertTrue(restored.updatePresence(A, Presence.SEATED));
        assertTrue(restored.updatePresence(B, Presence.SEATED));

        // 原局与续局共用测试时钟，均应只剩 7 秒，不能提前让 B 接罚。
        now += 6_999;
        assertFalse(restored.tickWithEvents().advanced());
        assertEquals(Set.of(CHOOSE_COLOR), decision(restored, A).actions());
        assertEquals(0, restored.publicTurn().orElseThrow().penalty());
        now++;
        var timeout = restored.tickWithEvents();
        assertEquals(original.tickWithEvents(), timeout);
        assertEquals(List.of(new CardEffect.ColorChosen(2, RED),
                new CardEffect.PenaltySent(2, 0, CardKind.WILD_DRAW_FOUR, 4)), timeout.action().events());

        var token = decision(restored, B).token();
        var accepted = restored.actWithEvents(B, token, ACCEPT_PENALTY);
        assertEquals(original.actWithEvents(B, decision(original, B).token(), ACCEPT_PENALTY), accepted);
        assertTrue(accepted.reply().accepted());
        assertTrue(restored.actWithEvents(B, token, ACCEPT_PENALTY).action().events().isEmpty());
        assertEquals(11, restored.view(B).personal().orElseThrow().hand().size());
        assertEquals(original.exportSnapshot().stock(), restored.exportSnapshot().stock());
        assertEquals(original.publicTurn(), restored.publicTurn());
    }

    @Test
    public void colorChoiceAndPenaltyShowOnlyCurrentLegalActions() {
        var game = start("none/wild_draw_four/1", "none/shield/1");
        game.play(A, decision(game, A).token(), List.of("none/wild_draw_four/1"));
        var color = decision(game, A);
        assertEquals(Set.of(CHOOSE_COLOR), color.actions());
        assertEquals(List.of(RED, YELLOW, BLUE, GREEN), color.colorChoices());
        assertTrue(color.playable().isEmpty());
        assertTrue(game.chooseColor(A, color.token(), GREEN).accepted());
        var defense = decision(game, B);
        assertEquals(Set.of(PLAY, ACCEPT_PENALTY), defense.actions());
        assertEquals(List.of("none/shield/1"), defense.playable().stream().map(Card::id).toList());
        assertFalse(defense.combinationsAllowed());
        assertTrue(game.view(A).personal().orElseThrow().decision().isEmpty());
        var penalty = game.actWithEvents(B, defense.token(), ACCEPT_PENALTY);
        assertTrue(penalty.reply().accepted());
        assertEquals(List.of(new CardEffect.PenaltyAccepted(0, 4), new Drew(0, 4)),
                penalty.action().events().subList(0, 2));
        assertEquals(11, game.view(B).personal().orElseThrow().hand().size());
    }

    @Test
    public void departurePauseAndTimeoutInvalidatePrivateOptions() {
        var game = start("none/lightning/1", "none/shield/1");
        game.play(A, decision(game, A).token(), List.of("none/lightning/1"));
        now += 2000;
        assertTrue(game.tick());
        assertEquals(Set.of(PLAY, ACCEPT_LIGHTNING), decision(game, B).actions());
        game.updatePresence(B, Presence.OFFLINE);
        assertTrue(game.view(B).personal().isEmpty());
        game.updatePresence(A, Presence.AWAY);
        now += 60000;
        assertFalse(game.tick());
        assertTrue(game.view(A).table().orElseThrow().paused());
        game.updatePresence(B, Presence.SEATED);
        assertTrue(game.view(B).personal().orElseThrow().decision().isEmpty());
        assertFalse(game.resume(WATCHER));
        assertTrue(game.resume(B));
        now += 10_000;
        assertTrue(game.view(B).personal().orElseThrow().decision().isEmpty());
        var strike = game.tickWithEvents();
        assertTrue(strike.advanced());
        assertEquals(List.of(new LightningEffect.Accepted(0, 2), new Drew(0, 2)), strike.action().events());
        assertEquals(9, game.view(B).personal().orElseThrow().hand().size());
    }
}
