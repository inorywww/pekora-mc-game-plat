package dev.gameplat.common.game.colorcards.session;

import dev.gameplat.common.world.table.TableMatchStorage;
import dev.gameplat.common.game.colorcards.stats.AccountingFixture;
import dev.gameplat.engine.Presence;
import dev.gameplat.engine.games.colorcards.RoundRandom;
import dev.gameplat.engine.games.colorcards.card.Card;
import dev.gameplat.engine.games.colorcards.card.StandardDeck;
import dev.gameplat.engine.games.colorcards.rules.ColorCards;
import dev.gameplat.engine.games.colorcards.view.ColorCardsView;
import dev.gameplat.engine.games.colorcards.view.Settlement;
import dev.gameplat.engine.room.GameRoom;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;

import static dev.gameplat.engine.games.colorcards.view.ColorCardsView.Action.DRAW;
import static dev.gameplat.engine.games.colorcards.view.Settlement.Outcome.LOSS;
import static dev.gameplat.engine.games.colorcards.view.Settlement.Outcome.WIN;
import static org.junit.Assert.*;

public class ColorCardsSessionTest {
    private static final UUID TABLE_ID = new UUID(10, 1);
    private static final UUID HOST = new UUID(0, 1);
    private static final UUID GUEST = new UUID(0, 2);
    private static final UUID WATCHER = new UUID(0, 9);

    @Rule public TemporaryFolder temp = new TemporaryFolder();

    private long now = 1_000L;

    @Test
    public void roomStartPlaysToSettlementResetsReadinessAndAllowsRematch() {
        var room = new GameRoom(ColorCards.GAME, 4);
        assertEquals(GameRoom.JoinResult.JOINED, room.join(HOST, 0));
        assertEquals(GameRoom.JoinResult.JOINED, room.join(GUEST, 2));
        assertTrue(room.setReady(GUEST, true));
        long rev1 = room.startRevision();
        assertTrue(room.requestStart(HOST, rev1));

        var names = Map.of(HOST, "Alice", GUEST, "Bob");
        var settledCount = new AtomicInteger();
        var session = startScripted(room, names, () -> {
            settledCount.incrementAndGet();
            room.resetReadiness();
        });

        assertTrue(session.isActive());
        assertFalse(session.isSettled());
        assertEquals(TABLE_ID, session.tableId());
        assertEquals("Alice", session.playerName(HOST));
        assertEquals("Bob", session.playerName(GUEST));
        assertTrue(session.hasParticipant(HOST));
        assertFalse(session.hasParticipant(WATCHER));
        assertTrue(session.view(WATCHER).personal().isEmpty());

        var firstToken = token(session, HOST);
        // HOST 连续出完手牌，验证终局瞬间触发一次结算回调并复位准备状态。
        assertTrue(session.play(HOST, firstToken,
                List.of("red/0/1", "red/1/1", "red/2/1", "red/3/1", "red/4/1")).accepted());
        assertTrue(session.play(GUEST, token(session, GUEST), List.of("red/8/1")).accepted());
        assertTrue(session.play(HOST, token(session, HOST), List.of("red/5/1")).announceOne());
        assertTrue(session.play(GUEST, token(session, GUEST), List.of("red/9/1")).accepted());
        var closingToken = token(session, HOST);
        assertTrue(session.play(HOST, closingToken, List.of("red/6/1")).accepted());

        assertFalse(session.isActive());
        assertTrue(session.isSettled());
        assertEquals(1, settledCount.get());
        assertEquals(List.of(WIN, LOSS), session.view(WATCHER).settlement().orElseThrow()
                .entries().stream().map(Settlement.Entry::outcome).toList());

        // 已结算会话拒绝所有后续操作与超时 tick。
        assertFalse(session.act(HOST, closingToken, DRAW).accepted());
        assertFalse(session.tick());
        assertEquals(1, settledCount.get());

        // 房间保留原席位和房主，清空准备与开局确认，可重新准备开启新局。
        assertEquals(2, room.members().size());
        assertEquals(HOST, room.host().orElseThrow());
        assertFalse(room.isReady(GUEST));
        assertFalse(room.startAccepted());
        assertNotEquals(rev1, room.startRevision());
        assertEquals(GameRoom.StartCheck.WAITING_FOR_PLAYERS, room.checkStart(HOST));

        assertTrue(room.setReady(GUEST, true));
        assertTrue(room.requestStart(HOST, room.startRevision()));
        var rematch = dealScripted(room, names, room::resetReadiness);
        assertEquals(session.tableId(), rematch.tableId());
        assertNotEquals(session.roundId(), rematch.roundId());
        assertEquals(2000, rematch.view(null).table().orElseThrow().remainingMillis());
        assertEquals(7, rematch.view(HOST).personal().orElseThrow().hand().size());
        assertFalse(rematch.act(HOST, firstToken, DRAW).accepted());
        now += 1999;
        assertFalse(rematch.tick());
        assertTrue(rematch.view(HOST).personal().orElseThrow().decision().isEmpty());
        now++;
        assertTrue(rematch.tick());
        assertTrue(rematch.view(HOST).personal().orElseThrow().decision().isPresent());
        assertFalse(rematch.act(HOST, firstToken, DRAW).accepted());
    }

    @Test
    public void tickAdvancesTimeoutAndPresencePauseMatchesEngineRules() {
        var room = new GameRoom(ColorCards.GAME, 4);
        room.join(HOST, 0);
        room.join(GUEST, 2);
        var session = startScripted(room, Map.of(HOST, "Alice", GUEST, "Bob"), room::resetReadiness);

        // 正常回合 30 秒超时：tick 推进摸一张并换到 GUEST。
        now += 29_999L;
        assertFalse(session.tick());
        now += 1L;
        assertTrue(session.tick());
        assertEquals(8, session.view(HOST).personal().orElseThrow().hand().size());
        // 单张摸牌的提示与下一席重叠，不再扣住回合。
        var next = session.view(WATCHER).table().orElseThrow();
        assertEquals(room.members().get(1).seatId(), next.actingSeat());
        assertEquals(30_000, next.remainingMillis());
        assertEquals(0, session.tabletop().turn().orElseThrow().transitionMillis());
        assertFalse(session.tick());

        // 双方先后离座/下线进入暂停，时间推进不触发超时；任一归位手动恢复后继续计时。
        assertTrue(session.updatePresence(HOST, Presence.AWAY));
        assertTrue(session.updatePresence(GUEST, Presence.OFFLINE));
        assertTrue(session.view(WATCHER).table().orElseThrow().paused());
        now += 120_000L;
        assertFalse(session.tick());

        assertTrue(session.updatePresence(HOST, Presence.SEATED));
        assertFalse(session.resume(WATCHER));
        assertTrue(session.resume(HOST));
        assertFalse(session.view(WATCHER).table().orElseThrow().paused());
        // GUEST 仍离线，当前决策上限 5 秒。
        now += 5_000L;
        assertTrue(session.tick());
    }

    @Test
    public void onlyCompletedMatchesPostOnceIncludingAfterTimeouts() throws Exception {
        var fixture = AccountingFixture.open(temp.newFolder());
        var accounting = fixture.accounting();
        var data = fixture.data();
        var room = new GameRoom(ColorCards.GAME, 4);
        room.join(HOST, 0);
        room.join(GUEST, 2);
        var names = Map.of(HOST, "Alice", GUEST, "Bob");
        var table = new TableMatchStorage(ColorCards.GAME.id());
        Runnable finish = () -> accounting.settle(table.latestSession(ColorCardsSession.class).orElseThrow());
        table.start(TABLE_ID, room.members(), names, 17L, finish, () -> {});
        var paused = table.activeSession(ColorCardsSession.class).orElseThrow();
        paused.updatePresence(HOST, Presence.AWAY);
        paused.updatePresence(GUEST, Presence.AWAY);
        accounting.settle(paused);
        table.clear();
        assertTrue(data.totals().isEmpty());

        var current = new java.util.concurrent.atomic.AtomicReference<ColorCardsSession>();
        var order = new java.util.ArrayList<String>();
        var session = startScripted(room, names, () -> order.add("room"));
        session.whenResultReady(result -> {
            order.add("result");
            accounting.settle(result);
        });
        current.set(session);
        session.play(HOST, token(session, HOST), List.of("red/0/1", "red/1/1", "red/2/1", "red/3/1", "red/4/1"));
        session.play(GUEST, token(session, GUEST), List.of("red/8/1"));
        session.play(HOST, token(session, HOST), List.of("red/5/1"));
        session.play(GUEST, token(session, GUEST), List.of("red/9/1"));
        session.play(HOST, token(session, HOST), List.of("red/6/1"));
        assertEquals(List.of("result", "room"), order);
        assertEquals(1, data.totals().get(HOST).wins());
        accounting.settle(session);
        assertEquals(1, data.totals().get(HOST).games());

        var timed = startScripted(room, names, () -> accounting.settle(current.get()));
        current.set(timed);
        // 客人超时只推进回合，直到房主实际出完牌才记第二局。
        timed.play(HOST, token(timed, HOST), List.of("red/0/1", "red/1/1", "red/2/1", "red/3/1", "red/4/1"));
        now += 60_000;
        assertTrue(timed.tick());
        assertEquals(8, timed.view(GUEST).personal().orElseThrow().hand().size());
        assertFalse(timed.tick());
        assertTrue(timed.play(HOST, token(timed, HOST), List.of("red/5/1")).accepted());
        now += 60_000;
        assertTrue(timed.tick());
        assertEquals(9, timed.view(GUEST).personal().orElseThrow().hand().size());
        assertFalse(timed.tick());
        assertEquals(1, data.totals().get(HOST).games());
        assertTrue(timed.play(HOST, token(timed, HOST), List.of("red/6/1")).accepted());
        assertTrue(timed.isSettled());
        assertEquals(2, data.totals().get(GUEST).losses());
        assertEquals(2, data.totals().get(HOST).wins());
    }

    private ColorCardsSession startScripted(GameRoom room, Map<UUID, String> names, Runnable onSettled) {
        var session = dealScripted(room, names, onSettled);
        now += 2_000L;
        assertTrue(session.tick());
        return session;
    }

    private ColorCardsSession dealScripted(GameRoom room, Map<UUID, String> names, Runnable onSettled) {
        var ids = new ArrayList<>(List.of(
                "red/0/1", "red/8/1",
                "red/1/1", "red/9/1",
                "red/2/1", "blue/0/1",
                "red/3/1", "blue/1/1",
                "red/4/1", "blue/2/1",
                "red/5/1", "blue/3/1",
                "red/6/1", "blue/4/1",
                "red/7/1"));
        for (Card card : StandardDeck.cards()) {
            if (!ids.contains(card.id())) ids.add(card.id());
        }
        var seats = room.members().stream().map(GameRoom.Member::seatId).toList();
        var random = RoundRandom.scripted(42L, seats, ids, seats.get(0), List.of());
        return ColorCardsSession.start(TABLE_ID, room.members(), names, random, () -> now, onSettled);
    }

    private static ColorCardsView.Token token(ColorCardsSession session, UUID player) {
        return session.view(player).personal().orElseThrow().decision().orElseThrow().token();
    }
}
