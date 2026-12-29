package dev.gameplat.common.game.texasholdem.persistence;

import dev.gameplat.common.game.texasholdem.session.HoldemSession;
import dev.gameplat.engine.Presence;
import dev.gameplat.engine.SnapshotException;
import dev.gameplat.engine.games.texasholdem.HoldemCard;
import dev.gameplat.engine.games.texasholdem.HoldemSnapshot;
import dev.gameplat.engine.games.texasholdem.HoldemSnapshot.Phase;
import dev.gameplat.engine.games.texasholdem.HoldemSnapshot.Round;
import dev.gameplat.engine.games.texasholdem.HoldemSnapshot.Stake;
import dev.gameplat.engine.room.GameRoom.Member;
import org.junit.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicLong;

import static dev.gameplat.engine.games.texasholdem.betting.BetDecision.Action.*;
import static org.junit.Assert.*;

public class HoldemDealRecoveryTest {
    private static final UUID TABLE = UUID.randomUUID(), A = UUID.randomUUID(), B = UUID.randomUUID(), C = UUID.randomUUID();
    private static final List<Member> PLAYERS = List.of(new Member(A, 0, 0), new Member(B, 2, 1), new Member(C, 7, 2));
    private final AtomicLong clock = new AtomicLong();

    private HoldemSession thirdHand() {
        // 第三手庄在 A，B、C、A 依次拿 K、Q、A 对，A 赢主池，B 赢边池，无人出局。
        var deck = new ArrayList<HoldemCard>();
        for (var id : List.of("spades_k", "spades_q", "spades_a", "hearts_k", "hearts_q", "hearts_a",
                "clubs_3", "diamonds_2", "spades_5", "hearts_7", "clubs_4", "clubs_9", "clubs_6", "diamonds_j")) {
            deck.add(HoldemCard.fromId(id));
        }
        for (var card : HoldemCard.deck()) if (!deck.contains(card)) deck.add(card);
        var round = new Round(0, 2, 0, 20, Map.of(0, new Stake(500, 0, 0, false, false),
                1, new Stake(1000, 10, 10, false, false), 2, new Stake(1500, 20, 20, false, false)));
        var state = new HoldemSnapshot(3, 1, deck, round, 0, Phase.DECISION, 20_000);
        var session = HoldemSession.restore(TABLE, UUID.randomUUID(), PLAYERS, Map.of(), state, false, clock::get,
                () -> fail(), () -> {});
        seatAll(session);
        return session;
    }

    private void seatAll(HoldemSession s) {
        for (var member : PLAYERS) {
            assertTrue(s.paused());
            assertTrue(s.updatePresence(member.playerId(), Presence.SEATED));
        }
        assertFalse(s.paused());
    }

    private HoldemSession restart(HoldemSession session) throws SnapshotException {
        var saved = HoldemNbt.write(session);
        var restored = HoldemNbt.read(TABLE, saved, clock::get, () -> fail(), () -> {});
        assertTrue(restored.paused());
        assertEquals(saved, HoldemNbt.write(restored));
        clock.addAndGet(30_000);
        assertFalse(restored.tick());
        seatAll(restored);
        for (var member : PLAYERS) {
            var id = member.playerId();
            assertEquals(session.match().viewFor(id), restored.match().viewFor(id));
        }
        return restored;
    }

    private HoldemSession restartDuringMotion(HoldemSession s, int elapsed) throws SnapshotException {
        int duration = s.motion().displayMillis(s.match().snapshot().boardSize());
        clock.addAndGet(elapsed);
        assertFalse(s.tick());
        var loaded = restart(s);
        assertEquals(s.motion(), loaded.motion());
        assertEquals(elapsed, loaded.time().elapsed());
        clock.addAndGet(duration - elapsed - 1);
        assertFalse(loaded.tick());
        clock.incrementAndGet();
        assertTrue(loaded.tick());
        return loaded;
    }

    @Test
    public void allInRunoutThenSidePotPauseAndNextHandMidDealResumeExactlyOnce() throws SnapshotException {
        var s = thirdHand();
        assertTrue(s.submit(A, s.token(), ALL_IN, 500));
        assertTrue(s.submit(B, s.token(), ALL_IN, 1000));
        assertTrue(s.submit(C, s.token(), CALL, 0));
        for (int size : List.of(3, 4, 5)) {
            s = restartDuringMotion(s, 270);
            assertEquals(size, s.match().viewFor(null).board().size());
        }
        assertTrue(s.match().viewFor(A).result().isEmpty());
        s = restartDuringMotion(s, 3100);
        var result = s.match().viewFor(A).result().orElseThrow();
        assertEquals(2, result.pools().size());
        assertEquals(1_500, result.changes().get(0).balance());
        assertEquals(1_000, result.changes().get(1).balance());
        assertEquals(500, result.changes().get(2).balance());
        assertEquals(26_000, result.readingMillis());
        assertEquals(46_080, s.match().resultRemainingMillis());
        clock.addAndGet(2_000);
        for (var member : PLAYERS) assertTrue(s.updatePresence(member.playerId(), Presence.AWAY));
        assertTrue(s.paused());
        clock.addAndGet(60_000);
        s = restart(s);
        assertEquals(44_080, s.match().resultRemainingMillis());
        clock.addAndGet(18_079);
        assertFalse(s.ready(A, s.token()));
        clock.incrementAndGet();
        assertTrue(s.ready(A, s.token()));
        assertEquals(26_000, s.match().resultRemainingMillis());
        s = restart(s);
        assertEquals(Set.of(0), s.readySeats());
        assertFalse(s.ready(A, s.token()));
        clock.addAndGet(25_999);
        assertFalse(s.tick());
        clock.incrementAndGet();
        assertTrue(s.tick());
        var fourth = s.match().viewFor(null);
        assertEquals(4, fourth.handNumber());
        assertEquals(1, fourth.dealer());
        assertEquals(30, fourth.pot());
        assertTrue(s.motion().dealing());
        s = restartDuringMotion(s, 650);
        assertEquals(fourth, s.match().viewFor(null));
        assertEquals(45_000, s.match().remainingMillis());
        assertEquals(1, s.match().actor().orElseThrow());
    }

    @Test
    public void normalStreetRestoresSweepAndFlipBeforeFirstDecision() throws SnapshotException {
        var s = thirdHand();
        assertTrue(s.submit(A, s.token(), RAISE, 160));
        assertTrue(s.submit(B, s.token(), CALL, 0));
        assertTrue(s.submit(C, s.token(), CALL, 0));
        assertEquals(Map.of(0, 160, 1, 160, 2, 160), s.motion().collecting());
        var corrupt = HoldemNbt.write(s);
        corrupt.getCompound("Presentation").getCompound("Collecting").putInt("0", 150);
        assertThrows(SnapshotException.class, () -> HoldemNbt.read(TABLE, corrupt, clock::get, () -> fail(), () -> fail()));
        s = restartDuringMotion(s, 370);
        assertEquals(3, s.match().viewFor(null).board().size());
        assertEquals(480, s.match().viewFor(null).pot());
        assertEquals(45_000, s.match().remainingMillis());
    }
}
