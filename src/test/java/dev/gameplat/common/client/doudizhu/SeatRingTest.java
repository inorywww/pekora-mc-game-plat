package dev.gameplat.common.client.doudizhu;

import dev.gameplat.common.client.computer.MaidPortrait;
import dev.gameplat.common.client.ring.RingFlow;
import dev.gameplat.common.game.doudizhu.network.DoudizhuBoard;
import dev.gameplat.common.game.doudizhu.network.DoudizhuBoard.Seat;
import dev.gameplat.common.game.doudizhu.network.DoudizhuView;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import org.junit.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.junit.Assert.*;

public class SeatRingTest {
    private static final UUID ROUND = new UUID(45, 9);
    private static final List<Integer> IDS = List.of(13, 8, 26);

    private static Seat seat(int id, int chair, int count, boolean active, int factor, String presence) {
        return new Seat(id, chair, "P" + id, count, active, !active, factor, "", List.of(), false, presence);
    }

    private static DoudizhuBoard board(String phase, int landlord, boolean paused, Seat... seats) {
        return new DoudizhuBoard(ResourceLocation.tryParse("minecraft:overworld"), BlockPos.ZERO,
                new UUID(1, 4), ROUND, phase, paused, 8, landlord, -1, 16, 1,
                List.of(), List.of(), List.of(seats));
    }

    @Test
    public void scoreSheetUsesOriginalMaidNameEvenWhenItLooksLikeAComputer() {
        var computer = new Seat(13, 3, "CPU CAT", 1, false, true, 1, "", List.of(), false, "SEATED");
        var maid = new Seat(13, 3, "CPU CAT", 1, false, true, 1, "", List.of(), false, "SEATED",
                Optional.empty(), true);
        var empty = new Seat(13, 3, "", 1, false, true, 1, "", List.of(), false, "SEATED");
        var species = Component.translatable("entity.minecraft.cat").getString();
        assertEquals(species, ScoreSheet.settlementName(computer));
        assertEquals("CPU " + species, MatchHud.name(computer));
        assertEquals("CPU CAT", ScoreSheet.settlementName(maid));
        assertEquals(MatchHud.name(empty), ScoreSheet.settlementName(empty));
    }

    @Test
    public void sameNameMaidPortraitsFollowLogicalSeatsInRingAndSettlementOrder() {
        var a = new Seat(8, 2, "小红", 1, false, true, 1, "", List.of(), false, "SEATED", Optional.empty(), true);
        var b = new Seat(26, 0, "小红", 2, false, true, 1, "", List.of(), false, "SEATED", Optional.empty(), true);
        var first = UUID.randomUUID();
        var second = UUID.randomUUID();
        var drawn = new ArrayList<UUID>();
        var center = new BlockPos(10, 65, 20);
        MaidPortrait.install((g, pos, maid, x, y, size) -> {
            assertEquals(center, pos);
            drawn.add(maid);
            return true;
        });
        try {
            for (var phase : List.of("LEAD", "SETTLED")) {
                var board = new DoudizhuBoard(ResourceLocation.tryParse("minecraft:overworld"), center,
                        new UUID(1, 4), ROUND, phase, false, 0, 8, -1, 1, 0, List.of(), List.of(),
                        List.of(b, seat(13, 3, 5, true, 1, "SEATED"), a));
                var view = new DoudizhuView(board, 13, List.of(), Set.of(), 0, 1, false, false, false,
                        List.of(), Optional.empty(), false, Map.of(8, first, 26, second));
                var order = SeatDisplay.relative(board, view.self());
                assertEquals(List.of(a, b), order.subList(1, 3));
                assertEquals("crown", SeatRing.roleIcon(board, a));
                assertEquals("wheat", SeatRing.roleIcon(board, b));
                for (var seat : order.subList(1, 3)) {
                    SeatRing.portrait(null, null, view, seat, 0, 0, 20);
                    assertEquals("小红", ScoreSheet.settlementName(seat));
                }
            }
            assertEquals(List.of(first, second, first, second), drawn);
        } finally {
            MaidPortrait.install(null);
        }
    }

    @Test
    public void everyGapAndViewpointKeepSelfBelowAndTheNextPlayerOnTheRight() {
        for (var order : List.of(List.of(3, 2, 1), List.of(3, 2, 0), List.of(3, 1, 0), List.of(2, 1, 0))) {
            var lord = seat(13, order.get(0), 20, true, 2, "SEATED");
            var first = seat(8, order.get(1), 17, false, 2, "SEATED");
            var last = seat(26, order.get(2), 17, false, 1, "SEATED");
            var board = board("LEAD", 13, false, last, first, lord);
            for (int i = 0; i < 3; i++) {
                for (var size : List.of(new int[]{320, 240}, new int[]{427, 240}, new int[]{480, 360},
                        new int[]{640, 480}, new int[]{1920, 1080})) {
                    var display = SeatDisplay.arrange(board, IDS.get(i), size[0], size[1]);
                    var ring = display.layout();
                    int mid = ring.center();
                    assertTrue(ring.bottom() < MatchLayout.waiting(size[0], size[1], size[1]).phaseY());
                    assertEquals(-1, display.hovered(mid, mid));
                    assertEquals(-1, display.hovered(-1, -1));
                    for (int j = 0; j < 3; j++) {
                        var slot = ring.slots().get(j);
                        assertEquals((int) IDS.get((i + j) % 3), slot.seat());
                        assertEquals(j == 0, slot.local());
                        assertEquals(j == 0 ? 0 : j == 1 ? 1 : -1, Integer.signum(slot.x() - mid));
                        assertEquals(j == 0, slot.y() > mid);
                        int hit = display.hovered(Math.round(slot.x() * ring.scale()),
                                Math.round(slot.y() * ring.scale()));
                        assertEquals(j, hit);
                        assertEquals("P" + slot.seat(), MatchHud.name(display.seats().get(hit)));
                        assertTrue(slot.x() - ring.faceSize() / 2 - 7 >= 0);
                        assertTrue(slot.y() - ring.faceSize() / 2 - 7 >= 0);
                    }
                    assertEquals(i == 0 ? 0f : 8f / 60, display.outerTimer(lord), .001);
                }
            }
        }
    }

    @Test
    public void actingAndLockedAreIndependentAndNoSecretShareCanBeInferred() {
        var a = seat(13, 0, 20, true, -1, "SEATED");
        var b = seat(8, 3, 17, true, -1, "SEATED");
        var c = seat(26, 1, 17, false, -1, "SEATED");
        var board = board("DOUBLE", 13, false, a, b, c);
        var display = SeatDisplay.arrange(board, 13, 320, 240);
        assertTrue(display.active(a));
        assertTrue(display.active(b));
        assertFalse(display.active(c));
        assertTrue(display.locked(c));
        assertFalse(display.locked(b));
        assertEquals(.5f, display.outerTimer(b), 0);
        assertEquals(0f, display.outerTimer(c), 0);
        assertTrue(display.centerAmount().isEmpty());
        assertTrue(display.breakdown(0).isEmpty());
        assertEquals("crown", SeatRing.roleIcon(board, a));
        assertEquals("wheat", SeatRing.roleIcon(board, c));
        assertTrue(SeatRing.roleIcon(board("ROB", -1, false, a, b, c), a).isEmpty());
    }

    @Test
    public void landlordHoverSeparatesSharesAndPauseReplacesTheScoreWithAttendance() {
        var lord = seat(13, 0, 10, false, 2, "SEATED");
        var first = seat(8, 3, 2, true, 2, "AWAY");
        var second = seat(26, 1, 1, false, 1, "OFFLINE");
        var board = board("FOLLOW", 13, false, first, lord, second);
        var display = SeatDisplay.arrange(board, 13, 320, 240);
        assertEquals(96, display.centerAmount().orElseThrow());
        assertEquals(List.of(first, second), display.breakdown(0));
        assertTrue(display.breakdown(1).isEmpty());
        assertTrue(SeatDisplay.atCap(board, first.id()));
        assertFalse(SeatDisplay.atCap(board, second.id()));
        assertEquals(.2f, display.outerTimer(first), 0);
        var farmer = SeatDisplay.arrange(board, 26, 320, 240);
        assertEquals(32, farmer.centerAmount().orElseThrow());
        assertTrue(farmer.breakdown(0).isEmpty());
        var paused = SeatDisplay.arrange(board("FOLLOW", 13, true, lord, first, second), 13, 320, 240);
        assertTrue(paused.centerAmount().isEmpty());
        assertTrue(paused.breakdown(0).isEmpty());
        assertEquals("1/3", paused.attendance());
        assertFalse(paused.active(first));
        assertEquals(0, paused.outerTimer(first), 0);
    }

    @Test
    public void arrowFlowMovesCounterclockwiseAndFreezesWithoutCatchingUp() {
        var flow = new RingFlow();
        flow.sample(ROUND, false, false, 100);
        var stopped = flow.sample(ROUND, false, true, 1475);
        assertEquals(.75, stopped.arrows(), .001);
        assertEquals(.75, flow.sample(ROUND, false, true, 9999).arrows(), .001);
        assertEquals(.75, flow.sample(ROUND, false, false, 12000).arrows(), .001);
        assertEquals(.5, flow.sample(ROUND, false, false, 13375).arrows(), .001);
    }

    @Test
    public void lowCountsAndSkinLookupUseOnlyTheLatestSeat() {
        assertEquals(0xFFFF784A, SeatRing.countColor(1));
        assertEquals(0xFFFFDA86, SeatRing.countColor(2));
        assertEquals(SeatRing.countColor(0), SeatRing.countColor(20));
        var seat = seat(13, 3, 1, false, 1, "SEATED");
        assertTrue(SeatRing.player(seat, name -> null).isEmpty());
        var id = new UUID(7, 8);
        assertEquals(id, SeatRing.player(seat, name -> name.equals("P13") ? id : null).orElseThrow());
        for (var presence : List.of("OFFLINE", "AWAY")) {
            var managed = new Seat(13, 3, "P13", 1, false, true, 1, "", List.of(), false, presence, Optional.of(id));
            assertEquals(id, SeatRing.player(managed, name -> null).orElseThrow());
            assertEquals(id, SeatRing.player(managed, name -> UUID.randomUUID()).orElseThrow());
            assertEquals("P13", MatchHud.name(managed));
            assertEquals("P13", ScoreSheet.settlementName(managed));
        }
        var maid = new Seat(13, 3, "P13", 1, false, true, 1, "", List.of(), false, "SEATED", Optional.empty(), true);
        assertTrue(SeatRing.player(maid, name -> id).isEmpty());
        var empty = seat(13, 3, 1, false, 1, "VACANT");
        assertTrue(SeatRing.player(empty, name -> id).isEmpty());
    }
}
