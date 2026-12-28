package dev.gameplat.common.client.texasholdem;

import dev.gameplat.common.game.texasholdem.network.HoldemDrivers;
import dev.gameplat.common.game.texasholdem.network.HoldemMotion;
import dev.gameplat.engine.games.texasholdem.HandResult;
import dev.gameplat.engine.games.texasholdem.HoldemView;
import dev.gameplat.engine.games.texasholdem.HoldemView.Seat;
import dev.gameplat.engine.games.texasholdem.settlement.Pot;
import net.minecraft.network.chat.contents.TranslatableContents;
import org.junit.Test;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.IntStream;

import static org.junit.Assert.*;

public class HoldemHudTest {
    private static HoldemView view(List<Seat> seats, int hand, HandResult result) {
        return new HoldemView(hand, seats.size() * 2, seats.get(0).seatId(),
                seats.size() == 2 ? seats.get(0).seatId() : seats.get(1).seatId(),
                seats.get(seats.size() == 2 ? 1 : 2).seatId(), 0, seats, List.of(), List.of(), Map.of(),
                Optional.ofNullable(result), Optional.empty());
    }

    @Test
    public void absenceAloneDoesNotShowTheManagedBadge() {
        var d = new HoldemDrivers(Map.of(), Set.of(16), Map.of(), Set.of(7), Set.of(7, 16, 29), Set.of(16));
        assertEquals("gui.pekora_game_plat.managed", statusKey(d, 7));
        assertEquals("gui.pekora_game_plat.texas_holdem.missing", statusKey(d, 16));
        assertEquals("gui.pekora_game_plat.texas_holdem.away", statusKey(d, 29));
        assertNull(HoldemRing.status(HoldemDrivers.EMPTY, 7));
    }

    private String statusKey(HoldemDrivers d, int seat) {
        return ((TranslatableContents) HoldemRing.status(d, seat).getContents()).getKey();
    }

    @Test
    public void headsUpAndSparseChairsUseLogicalIdsAndKeepBlindRolesAfterFolding() {
        var dealer = new Seat(29, 0, 0, 300, 300, false);
        var small = new Seat(7, 2, 900, 100, 10, true);
        var big = new Seat(16, 6, 700, 300, 20, false);
        var pair = view(List.of(dealer, big), 1, null);
        assertEquals("dealer_small", HoldemRing.role(pair, 29));
        assertEquals("big_blind", HoldemRing.role(pair, 16));
        var three = view(List.of(dealer, small, big), 1, null);
        assertEquals("dealer", HoldemRing.role(three, 29));
        assertEquals("small_blind", HoldemRing.role(three, 7));
        assertTrue(HoldemRing.allIn(dealer, 0));
        assertFalse(HoldemRing.allIn(small, 0));
        var ring = HoldemRing.layout(three, 7, 640, 260);
        assertEquals(List.of(7, 16, 29), ring.slots().stream().map(slot -> slot.seat()).toList());
        assertTrue(ring.slots().get(1).x() < ring.center());
    }

    @Test
    public void everySeatStaysAtBottomWithCorrectScaledHitboxesAndLabelClearance() {
        for (int count = 2; count <= 8; count++) {
            var seats = IntStream.range(0, count).mapToObj(i -> new Seat(90 - i, i, 100, 0, 0, false)).toList();
            var table = view(seats, 1, null);
            for (var self : seats) {
                for (int width : List.of(320, 480, 640)) {
                    var ring = HoldemRing.layout(table, self.seatId(), width, 135);
                    var bottom = ring.slots().get(0);
                    assertTrue(bottom.local());
                    assertEquals(self.seatId(), bottom.seat());
                    assertEquals(ring.center(), bottom.x());
                    assertEquals(ring.center() + ring.radius(), bottom.y());
                    assertTrue(ring.right() <= 136);
                    assertEquals(-1, HoldemRing.hovered(ring, -1, -1));
                    for (var slot : ring.slots()) {
                        int x = Math.round(slot.x() * ring.scale()), y = Math.round(slot.y() * ring.scale());
                        assertEquals(slot.seat(), HoldemRing.hovered(ring, x, y));
                        assertEquals(slot.local(), self.seatId() == slot.seat());
                        for (var other : ring.slots()) {
                            if (slot == other) continue;
                            assertTrue(Math.abs(slot.x() - other.x()) >= 42 || Math.abs(slot.y() - other.y()) >= 50);
                        }
                    }
                }
            }
        }
    }

    @Test
    public void compactHandsLeaveFixedActionAreaAndUseThePublicStreetAndClock() {
        for (int width = 320; width <= 960; width++) {
            int card = HoldemHud.handWidth(width, true);
            int left = width - 6 - Math.min(312, width - 94);
            assertTrue(card > HoldemHud.handWidth(width, false));
            assertTrue(3 + 2 * card + 12 <= left);
        }
        assertEquals("pre_flop", HoldemHud.street(0));
        assertEquals("flop", HoldemHud.street(3));
        assertEquals("turn_card", HoldemHud.street(4));
        assertEquals("river", HoldemHud.street(5));
        assertEquals(1, HoldemHud.fraction(20_000), 0);
        assertEquals(.25f, HoldemHud.fraction(5_000), 0);
        assertEquals(0, HoldemHud.fraction(-50), 0);
    }

    @Test
    public void threeWayRefundAndSplitOnlyShowMoneyThatHasArrived() {
        var seats = List.of(new Seat(1, 0, 900, 0, 0, false), new Seat(2, 2, 1200, 0, 0, false),
                new Seat(3, 6, 900, 0, 0, false));
        var result = new HandResult(List.of(
                new HandResult.Pool(new Pot(900, List.of(1, 2, 3), Map.of(1, 900)), Map.of()),
                new HandResult.Pool(new Pot(1200, List.of(2, 3), Map.of(2, 1200)), Map.of())),
                Map.of(1, new HandResult.Change(300, 0, 900, 600, 900),
                        2, new HandResult.Change(900, 0, 1200, 300, 1200),
                        3, new HandResult.Change(1800, 900, 0, -900, 900)));
        var table = view(seats, 3, result);
        assertFalse(HoldemAwards.last(table));
        assertTrue(HoldemAwards.last(view(seats, 6, result)));
        assertFalse(HoldemAwards.winner(table, -1, 1));
        assertTrue(HoldemAwards.winner(table, 0, 1));
        assertFalse(HoldemAwards.winner(table, 0, 2));
        assertTrue(HoldemAwards.winner(table, 1, 2));
        var motion = new HoldemMotion(false, 5, -1, 0, Map.of(), 3, 900);
        var early = new HoldemFrame(motion, 5, 0, 4000, -1, 0);
        var pending = HoldemFelt.Chips.at(table, -1, 0, 0);
        assertEquals(2100, pending.center());
        for (var seat : seats) assertEquals(0, HoldemHud.balance(seat, pending, early));
        var main = new HoldemFrame(motion, 5, 2400, 1600, 0, 1);
        var paid = HoldemFelt.Chips.at(table, 0, 1, 0);
        assertEquals(1200, paid.center());
        assertEquals(900, HoldemHud.balance(seats.get(0), paid, main));
        assertEquals(0, HoldemHud.balance(seats.get(1), paid, main));
        assertEquals(900, HoldemHud.balance(seats.get(2), paid, main));
    }
}
