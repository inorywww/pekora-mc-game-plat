package dev.gameplat.common.game.texasholdem.session;

import dev.gameplat.common.game.texasholdem.network.HoldemReady;
import dev.gameplat.engine.Presence;
import dev.gameplat.engine.control.ComputerAppearance;
import dev.gameplat.engine.control.ComputerRoster;
import dev.gameplat.engine.room.GameRoom.Member;
import org.junit.Test;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicLong;
import java.util.stream.IntStream;

import static dev.gameplat.engine.games.texasholdem.betting.BetDecision.Action.FOLD;
import static org.junit.Assert.*;

public class HoldemReadyTest {
    private final AtomicLong clock = new AtomicLong();
    private final List<Member> members = IntStream.range(0, 8)
            .mapToObj(i -> new Member(UUID.randomUUID(), i, 20 + i)).toList();
    private final UUID a = members.get(0).playerId();
    private final UUID b = members.get(1).playerId();

    private HoldemSession folded(int count, ComputerRoster roster) {
        var s = HoldemSession.start(UUID.randomUUID(), members.subList(0, count), Map.of(), roster,
                4096, clock::get, () -> fail("Unexpected settlement"), () -> {});
        assertFalse(s.ready(a, s.token()));
        clock.addAndGet(s.motion().displayMillis(0));
        assertTrue(s.tick());
        for (int i = 1; i < count; i++) {
            int actor = s.match().actor().orElseThrow();
            assertTrue(s.submit(members.get(actor - 20).playerId(), s.token(), FOLD, 0));
        }
        assertEquals(17_220, s.match().resultRemainingMillis());
        return s;
    }

    @Test
    public void oneTokenWorksForEverySeatedHumanUntilTheLastClick() {
        for (int count : List.of(2, 8)) {
            var s = folded(count, ComputerRoster.EMPTY);
            long token = s.token();
            clock.addAndGet(5_219);
            assertFalse(s.ready(a, token));
            assertEquals(HoldemReady.NONE, s.ready(20));
            clock.incrementAndGet();
            assertFalse(s.ready(UUID.randomUUID(), token));
            for (int i = 0; i < count; i++) {
                var member = members.get(i);
                assertEquals(new HoldemReady(i, count, false), s.ready(member.seatId()));
                assertTrue(s.ready(member.playerId(), token));
                assertFalse(s.ready(member.playerId(), token));
                if (i + 1 == count) break;
                assertEquals(new HoldemReady(i + 1, count, true), s.ready(member.seatId()));
                assertEquals(12_000, s.match().resultRemainingMillis());
            }
            assertEquals(2, s.match().snapshot().hand());
            assertEquals(30, s.match().viewFor(null).pot());
            assertNotEquals(token, s.token());
            assertTrue(s.readySeats().isEmpty());
            assertEquals(HoldemReady.NONE, s.ready(20));
            assertTrue(s.motion().dealing());
        }
    }

    @Test
    public void aComputerOrMaidDoesNotDelayTheOnlyHuman() {
        for (var roster : List.of(new ComputerRoster(Map.of(21, ComputerAppearance.CAT)),
                new ComputerRoster(Map.of(), Map.of(21, b)))) {
            var s = folded(2, roster);
            clock.addAndGet(5_220);
            assertFalse(s.ready(b, s.token()));
            assertEquals(HoldemReady.NONE, s.ready(21));
            assertEquals(new HoldemReady(0, 1, false), s.ready(20));
            assertTrue(s.ready(a, s.token()));
            assertEquals(2, s.match().snapshot().hand());
        }
    }

    @Test
    public void leavingClearsOwnReadinessAndLastUnreadyDepartureAdvancesOnce() {
        var s = folded(2, ComputerRoster.EMPTY);
        clock.addAndGet(5_220);
        long first = s.token();
        assertTrue(s.ready(a, first));
        assertTrue(s.updatePresence(a, Presence.AWAY));
        assertEquals(new HoldemReady(0, 1, false), s.ready(21));
        assertFalse(s.ready(a, s.token()));
        assertTrue(s.updatePresence(a, Presence.SEATED));
        assertEquals(new HoldemReady(0, 2, false), s.ready(20));
        assertFalse(s.ready(a, first));
        assertTrue(s.ready(a, s.token()));
        assertTrue(s.updatePresence(b, Presence.OFFLINE));
        assertEquals(2, s.match().snapshot().hand());
        assertTrue(s.readySeats().isEmpty());
        assertFalse(s.ready(b, s.token()));
        assertEquals(30, s.match().viewFor(null).pot());
    }

    @Test
    public void emptyTableFreezesReadingAndDeadlineWinsOverALateClick() {
        var s = folded(2, ComputerRoster.EMPTY);
        clock.addAndGet(6_020);
        assertTrue(s.ready(a, s.token()));
        assertTrue(s.updatePresence(a, Presence.OFFLINE));
        assertTrue(s.updatePresence(b, Presence.AWAY));
        assertTrue(s.paused());
        clock.addAndGet(80_000);
        assertFalse(s.serverTick());
        assertTrue(s.updatePresence(b, Presence.SEATED));
        assertFalse(s.ready(b, s.token()));
        assertTrue(s.updatePresence(a, Presence.SEATED));
        assertFalse(s.paused());
        assertEquals(11_200, s.match().resultRemainingMillis());
        assertTrue(s.ready(b, s.token()));
        clock.addAndGet(11_200);
        assertFalse(s.ready(a, s.token()));
        assertFalse(s.tick());
        assertEquals(2, s.match().snapshot().hand());
        assertTrue(s.readySeats().isEmpty());
    }
}
