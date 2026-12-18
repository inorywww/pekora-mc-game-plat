package dev.gameplat.engine.games.colorcards.api;

import dev.gameplat.engine.games.colorcards.ColorCardsGame;
import dev.gameplat.engine.games.colorcards.ColorCardsView.Decision;
import dev.gameplat.engine.games.colorcards.Presence;
import dev.gameplat.engine.games.colorcards.RoundRandom;
import dev.gameplat.engine.games.colorcards.Settlement;
import dev.gameplat.engine.games.colorcards.card.Card;
import dev.gameplat.engine.games.colorcards.card.StandardDeck;
import dev.gameplat.engine.room.GameRoom.Member;
import org.junit.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static dev.gameplat.engine.games.colorcards.ColorCardsView.Action.*;
import static dev.gameplat.engine.games.colorcards.Settlement.Outcome.WIN;
import static dev.gameplat.engine.games.colorcards.Settlement.Outcome.LOSS;
import static dev.gameplat.engine.games.colorcards.card.CardColor.*;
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
        for (Card card : StandardDeck.cards()) {
            if (!ids.contains(card.id())) ids.add(card.id());
        }
        var random = RoundRandom.scripted(42, List.of(2, 0), ids, 2, List.of(RED));
        return ColorCardsGame.start(MEMBERS, random, () -> now);
    }

    private static Decision decision(ColorCardsGame game, UUID actor) {
        return game.view(actor).personal().orElseThrow().decision().orElseThrow();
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
        assertEquals(107, watch.table().orElseThrow().stockSize());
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
        var draw = decision(game, A);
        assertEquals(Set.of(PLAY, KEEP), draw.actions());
        assertFalse(draw.combinationsAllowed());
        assertEquals(List.of("red/0/2"), draw.playable().stream().map(Card::id).toList());
        assertTrue(game.play(A, draw.token(), List.of("red/0/2")).accepted());
        assertTrue(game.act(B, decision(game, B).token(), DRAW).accepted());
        assertTrue(game.play(A, decision(game, A).token(),
                List.of("red/0/1", "red/1/1", "red/2/1", "red/3/1", "red/4/1")).accepted());
        assertTrue(game.play(B, decision(game, B).token(), List.of("red/7/1")).accepted());
        assertTrue(game.play(A, decision(game, A).token(), List.of("red/5/1")).announceOne());
        assertTrue(game.play(B, decision(game, B).token(), List.of("red/8/1")).accepted());
        var last = decision(game, A).token();
        assertTrue(game.play(A, last, List.of("red/6/1")).accepted());
        var end = game.view(A);
        assertEquals(end, game.view(B));
        assertEquals(end, game.view(WATCHER));
        assertTrue(end.personal().isEmpty());
        assertTrue(end.table().isEmpty());
        assertEquals(new Settlement(old.roundId(), List.of(new Settlement.Entry(2, A, WIN, 0),
                new Settlement.Entry(0, B, LOSS, 6))), end.settlement().orElseThrow());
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
        assertTrue(game.act(B, defense.token(), ACCEPT_PENALTY).accepted());
        assertEquals(11, game.view(B).personal().orElseThrow().hand().size());
    }

    @Test
    public void departurePauseAndTimeoutInvalidatePrivateOptions() {
        var game = start("none/lightning/1", "red/7/1");
        game.play(A, decision(game, A).token(), List.of("none/lightning/1"));
        assertEquals(Set.of(ACCEPT_LIGHTNING), decision(game, B).actions());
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
        now += 2000;
        assertTrue(game.view(B).personal().orElseThrow().decision().isEmpty());
        assertTrue(game.tick());
        assertEquals(9, game.view(B).personal().orElseThrow().hand().size());
    }
}
