package dev.gameplat.common.game.doudizhu.session;

import dev.gameplat.common.game.doudizhu.persistence.DoudizhuNbt;
import dev.gameplat.engine.games.colorcards.Presence;
import dev.gameplat.engine.games.doudizhu.round.Action;
import dev.gameplat.engine.games.doudizhu.round.Phase;
import dev.gameplat.engine.games.doudizhu.rules.PlayRules;
import dev.gameplat.engine.room.GameRoom.Member;
import org.junit.Test;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;

import static org.junit.Assert.*;

public class DoudizhuSessionTest {
    private final UUID a = UUID.randomUUID(), b = UUID.randomUUID(), c = UUID.randomUUID();
    private final List<Member> members = List.of(new Member(a, 3, 130), new Member(b, 1, 9), new Member(c, 0, 2));
    private final AtomicLong time = new AtomicLong();
    private final AtomicInteger settled = new AtomicInteger(), dirty = new AtomicInteger();
    private final DoudizhuSession game = DoudizhuSession.start(UUID.randomUUID(), members,
            Map.of(a, "A", b, "B", c, "C"), 20, time::get, settled::incrementAndGet, dirty::incrementAndGet);

    private void elapse(long millis) {
        time.addAndGet(millis);
        game.tick();
    }

    @Test
    public void partialAbsenceTicksFullAbsencePausesAndOnlyASeatedPlayerCanResume() {
        elapse(2_000);
        assertEquals(Phase.CALL, game.round().phase());
        assertTrue(game.updatePresence(a, Presence.AWAY));
        assertTrue(game.updatePresence(b, Presence.OFFLINE));
        time.addAndGet(1_700);
        assertTrue(game.updatePresence(c, Presence.OFFLINE));
        assertTrue(game.paused());
        elapse(120_000);
        assertEquals(16_300, game.round().remainingMillis());
        game.markOnline(b);
        assertEquals(Presence.AWAY, game.presence(9).orElseThrow());
        assertTrue(game.updatePresence(a, Presence.SEATED));
        assertTrue(game.paused());
        assertFalse(game.resume(c));
        assertFalse(game.resume(b));
        assertFalse(game.resume(UUID.randomUUID()));
        assertTrue(game.resume(a));
        assertFalse(game.resume(a));
        elapse(16_299);
        assertEquals(1, game.round().remainingMillis());
        elapse(1);
        assertEquals(Action.DECLINE_CALL, game.round().bids().get(0).action());
    }

    @Test
    public void returningEveryoneResumesButPausedTimeNeverReducesTheWindow() {
        elapse(500);
        for (var member : members) assertTrue(game.updatePresence(member.playerId(), Presence.AWAY));
        assertTrue(game.paused());
        time.addAndGet(90_000);
        assertTrue(game.updatePresence(a, Presence.SEATED));
        assertTrue(game.updatePresence(b, Presence.SEATED));
        assertTrue(game.paused());
        assertTrue(game.updatePresence(c, Presence.SEATED));
        assertFalse(game.paused());
        elapse(1_499);
        assertEquals(1, game.round().remainingMillis());
        assertTrue(dirty.get() > 0);
    }

    @Test
    public void rejectsForgedOutOfTurnRepeatedAndExpiredActions() {
        elapse(2_000);
        var round = game.round();
        var caller = members.stream().filter(m -> round.actions(m.seatId()).contains(Action.CALL))
                .findFirst().orElseThrow();
        long window = round.window();
        assertFalse(game.act(UUID.randomUUID(), window, Action.CALL, List.of()));
        assertFalse(game.act(caller.playerId(), window, Action.CALL, round.hand(caller.seatId())));
        assertFalse(game.act(caller.playerId(), window - 1, Action.CALL, List.of()));
        assertFalse(game.act(caller.playerId().equals(a) ? b : a, window, Action.CALL, List.of()));
        assertTrue(game.act(caller.playerId(), window, Action.CALL, List.of()));
        assertFalse(game.act(caller.playerId(), window, Action.CALL, List.of()));
        elapse(1_000);
        var robber = members.stream().filter(m -> round.actions(m.seatId()).contains(Action.ROB))
                .findFirst().orElseThrow();
        time.addAndGet(16_000);
        assertFalse(game.act(robber.playerId(), round.window(), Action.ROB, List.of()));
        assertEquals(Action.DECLINE_ROB, round.bids().get(1).action());
    }

    @Test
    public void onlyVacantOrAuthorizedOfflineSeatsCanBeTakenAndHistorySurvivesReload() throws Exception {
        var replacement = UUID.randomUUID();
        var revision = game.manageRevision();
        assertFalse(game.canTakeOver(130, replacement, true));
        assertTrue(game.updatePresence(a, Presence.AWAY));
        assertFalse(game.canTakeOver(130, replacement, true));
        assertFalse(game.yieldSeat(a));
        assertTrue(game.updatePresence(a, Presence.OFFLINE));
        assertFalse(game.canTakeOver(130, replacement, false));
        assertFalse(game.canTakeOver(130, b, true));
        assertFalse(game.takeOverSeat(130, replacement, "X".repeat(65), true));
        assertTrue(game.takeOverSeat(130, replacement, "D", true));
        assertNotEquals(revision, game.manageRevision());
        assertFalse(game.hasParticipant(a));
        game.markOnline(a);
        assertFalse(game.updatePresence(a, Presence.SEATED));
        assertTrue(game.yieldSeat(b));
        assertTrue(game.isVacant(9));
        assertFalse(game.canTakeOver(9, a, true));
        var restored = DoudizhuNbt.read(game.tableId(), DoudizhuNbt.write(game), () -> {}, () -> {});
        assertEquals(game.bindings(), restored.bindings());
        assertTrue(restored.isVacant(9));
        assertFalse(restored.canTakeOver(9, a, true));
        assertFalse(restored.canTakeOver(130, b, true));
        assertTrue(restored.takeOverSeat(9, b, "B", false));
        assertEquals(replacement, restored.operator(130).orElseThrow());
        assertEquals("D", restored.playerName(replacement));
        assertEquals(3, restored.chairOfSeat(130).orElseThrow());
    }

    @Test
    public void replacementInheritsTheCardsAndOneRemainingDecisionButNeverAnOldToken() {
        elapse(2_000);
        var caller = members.stream().filter(m -> game.round().actions(m.seatId()).contains(Action.CALL))
                .findFirst().orElseThrow();
        var hand = game.round().hand(caller.seatId());
        var previous = game.round().window();
        var substitute = UUID.randomUUID();
        assertTrue(game.yieldSeat(caller.playerId()));
        assertTrue(game.takeOverSeat(caller.seatId(), substitute, "D", false));
        assertEquals(hand, game.round().hand(game.seatOf(substitute).orElseThrow()));
        long current = game.round().window();
        assertFalse(game.act(caller.playerId(), current, Action.CALL, List.of()));
        assertFalse(game.act(substitute, previous, Action.CALL, List.of()));
        assertTrue(game.act(substitute, current, Action.CALL, List.of()));
    }

    @Test
    public void terminalDisplayKeepsItsOperatorsAndCallsBackOnceAfterTheDelay() {
        var posted = new AtomicInteger();
        game.whenResultReady(result -> {
            assertEquals(Phase.FINISH, result.round().phase());
            posted.incrementAndGet();
        });
        for (int step = 0; step < 500 && game.round().phase() != Phase.FINISH; step++) {
            elapse(game.round().remainingMillis());
        }
        assertEquals(Phase.FINISH, game.round().phase());
        assertEquals(1, posted.get());
        assertTrue(game.isActive());
        assertFalse(game.yieldSeat(a));
        assertTrue(game.updatePresence(b, Presence.OFFLINE));
        assertFalse(game.canTakeOver(9, UUID.randomUUID(), true));
        elapse(1_999);
        assertEquals(0, settled.get());
        elapse(1);
        assertEquals(1, settled.get());
        assertFalse(game.isActive());
        assertFalse(game.tick());
        assertFalse(game.updatePresence(a, Presence.AWAY));
        elapse(60_000);
        assertEquals(1, settled.get());
        assertEquals(1, posted.get());
    }

    @Test
    public void manualLastCardPublishesBeforeEveryoneCanLeaveAndPauseTheDisplay() {
        var posted = new AtomicInteger();
        game.whenResultReady(result -> posted.incrementAndGet());
        var round = game.round();
        for (int step = 0; step < 500; step++) {
            if (round.phase() == Phase.LEAD
                    && PlayRules.classify(round.hand(round.landlord().orElseThrow())).isPresent()) break;
            elapse(round.remainingMillis());
        }
        assertEquals(Phase.LEAD, round.phase());
        int landlord = round.landlord().orElseThrow();
        assertEquals(0, posted.get());
        assertTrue(game.act(game.operator(landlord).orElseThrow(), round.window(), Action.PLAY, round.hand(landlord)));
        assertEquals(1, posted.get());
        for (var member : members) assertTrue(game.updatePresence(member.playerId(), Presence.OFFLINE));
        assertTrue(game.paused());
        elapse(60_000);
        assertEquals(1, posted.get());
        assertEquals(0, settled.get());
    }
}
