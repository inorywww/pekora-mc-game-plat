package dev.gameplat.common.client.colorcards.ring;

import dev.gameplat.common.client.ring.RingLayout;
import dev.gameplat.common.game.colorcards.session.ColorCardsSession;
import dev.gameplat.common.game.colorcards.sync.ColorCardsSync;
import dev.gameplat.common.game.colorcards.view.ColorCardsSnapshot.SeatEntry;
import dev.gameplat.common.game.colorcards.view.ColorCardsSnapshot.SeatStatus;
import dev.gameplat.engine.games.colorcards.Presence;
import dev.gameplat.engine.room.GameRoom.Member;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import org.junit.Test;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.junit.Assert.*;

public class RingSeatsTest {
    private static final UUID A = new UUID(541, 1), B = new UUID(541, 2);
    private static final UUID C = new UUID(541, 3), D = new UUID(541, 4);

    private static ColorCardsSession start(Member... members) {
        return ColorCardsSession.start(new UUID(541, 0), List.of(members), Map.of(), 541L, () -> {});
    }

    private static RingSeats view(ColorCardsSession session, UUID player) {
        return RingSeats.from(ColorCardsSync.project(ResourceLocation.tryParse("minecraft:overworld"),
                BlockPos.ZERO, session, player));
    }

    private static void order(RingSeats ring, Integer... seats) {
        assertEquals(List.of(seats), ring.clockwise().stream().map(SeatEntry::seat).toList());
        for (int i = 0; i < seats.length; i++) assertEquals(i, ring.indexOfSeat(seats[i]).orElseThrow());
        assertTrue(ring.indexOfSeat(99).isEmpty());
    }

    @Test
    public void attendanceCountsOnlyPresentPlayersAcrossSparseSeats() {
        var here = new SeatEntry(8, A, "A", 3);
        var away = new SeatEntry(3, java.util.Optional.of(B), "B", 4, SeatStatus.AWAY);
        var offline = new SeatEntry(6, java.util.Optional.of(C), "C", 5, SeatStatus.OFFLINE);
        var managed = new SeatEntry(6, java.util.Optional.of(C), "C", 5, SeatStatus.MANAGED);
        var vacant = new SeatEntry(2, null, "", 2);
        assertEquals("1/2", new RingSeats(List.of(here, away), true).attendance());
        assertEquals("0/3", new RingSeats(List.of(away, offline, vacant), false).attendance());
        assertEquals("1/4", new RingSeats(List.of(here, away, offline, vacant), true).attendance());
        assertEquals("1/4", new RingSeats(List.of(here, away, managed, vacant), true).attendance());
        assertEquals("2/2", new RingSeats(List.of(here, new SeatEntry(3, D, "D", 4)), false).attendance());
    }

    @Test
    public void spectatorStaysAnchoredToTableAcrossRotationsAndPause() {
        // 三人固定坐在相同世界方向。桌子每转 90 度，各椅子的桌内编号随之变化。
        var expected = List.of(List.of(8, 3, 6), List.of(3, 6, 8), List.of(6, 8, 3), List.of(6, 8, 3));
        for (int facing = 0; facing < 4; facing++) {
            var session = start(new Member(C, (7 - facing) % 4, 6),
                    new Member(A, (4 - facing) % 4, 8), new Member(B, (5 - facing) % 4, 3));
            var ring = view(session, D);
            assertFalse(ring.hasLocalSeat());
            order(ring, expected.get(facing).toArray(Integer[]::new));
            for (var player : List.of(A, B, C)) session.updatePresence(player, Presence.AWAY);
            assertTrue(session.view(D).table().orElseThrow().paused());
            var paused = view(session, D);
            assertEquals("0/3", paused.attendance());
            order(paused, expected.get(facing).toArray(Integer[]::new));
            assertTrue(paused.layout(320, 240).slots().stream().noneMatch(RingLayout.Slot::local));
        }
    }

    @Test
    public void adjacentOrOppositePairsAlwaysStartAtViewer() {
        for (int chair = 1; chair <= 3; chair++) {
            var session = start(new Member(B, chair, 3), new Member(A, 0, 8));
            order(view(session, A), 8, 3);
            order(view(session, B), 3, 8);
            assertTrue(view(session, B).hasLocalSeat());
        }
    }

    @Test
    public void chairOrderSurvivesGapsAndReplacement() {
        var session = start(new Member(C, 3, 6), new Member(A, 1, 8), new Member(B, 2, 3));
        order(view(session, B), 3, 6, 8);
        order(view(session, D), 8, 3, 6);
        assertFalse(view(session, D).hasLocalSeat());
        assertTrue(session.yieldSeat(C));
        assertEquals(SeatStatus.VACANT, view(session, B).clockwise().get(1).status());
        assertTrue(session.takeOverSeat(6, D, "D", false));
        order(view(session, B), 3, 6, 8);
        assertEquals(D, view(session, B).clockwise().get(1).playerId().orElseThrow());
        order(view(session, D), 6, 8, 3);
        assertFalse(view(session, C).hasLocalSeat());
    }

    @Test
    public void newRoundReanchorsSameViewerFromCurrentProjection() {
        var b = new Member(B, 1, 3);
        var c = new Member(C, 2, 6);
        order(view(start(b, c, new Member(A, 0, 8), new Member(D, 3, 2)), A), 8, 3, 6, 2);
        order(view(start(b, c, new Member(D, 0, 8), new Member(A, 3, 2)), A), 2, 8, 3, 6);
    }
}
