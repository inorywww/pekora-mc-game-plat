package dev.gameplat.common.client.texasholdem;

import dev.gameplat.common.client.ui.TableHud;
import dev.gameplat.common.game.texasholdem.network.HoldemDrivers;
import dev.gameplat.common.game.texasholdem.network.HoldemMotion;
import dev.gameplat.engine.games.texasholdem.HandResult;
import dev.gameplat.engine.games.texasholdem.HoldemView;
import dev.gameplat.engine.games.texasholdem.HoldemView.Seat;
import dev.gameplat.engine.games.texasholdem.settlement.Pot;
import dev.gameplat.engine.games.texasholdem.betting.BetDecision.Action;
import net.minecraft.network.chat.contents.TranslatableContents;
import org.junit.Test;

import java.util.HashSet;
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
                            assertTrue(Math.abs(slot.x() - other.x()) >= 44 || Math.abs(slot.y() - other.y()) >= 60);
                        }
                    }
                }
            }
        }
    }

    @Test
    public void centeredActionsAndCardsFitBetweenBoardAndTimerEvenWithEightSeats() {
        for (int width = 320; width <= 960; width++) {
            for (int height : List.of(240, 269, 300, 360, 540)) {
                var l = new HoldemLayout(width, height);
                assertTrue(l.cardWidth(true) > l.cardWidth(false));
                for (var slots : List.of(new HoldemInput.Slots(Action.FOLD, Action.CALL, Action.RAISE),
                        new HoldemInput.Slots(Action.FOLD, Action.ALL_IN, null),
                        new HoldemInput.Slots(null, Action.CHECK, Action.RAISE),
                        new HoldemInput.Slots(null, Action.CHECK, null))) {
                    int first = slots.left() == null ? 1 : 0;
                    int last = slots.right() == null ? 1 : 2;
                    int left = l.actionX(first, slots), right = l.actionX(last, slots) + 78;
                    assertEquals(width / 2 * 2, left + right);
                    assertTrue(left >= 0 && right <= width);
                    for (int i = first; i < last; i++) {
                        assertEquals(82, l.actionX(i + 1, slots) - l.actionX(i, slots));
                    }
                }
                assertTrue(l.actionY() + 20 <= l.handY() - 18);
                assertTrue(l.handY() + l.cardWidth(true) * 3 / 2 <= height - 8);
                assertTrue(HoldemLayout.waiting(width, height, 42).handY() + l.cardWidth(false) * 3 / 2 <= height - 50);
                assertTrue(l.editorLeft() >= 4 && l.editorLeft() + l.editorSpan() <= width - 4);
                assertEquals(248, l.editorSpan() + 8);
                assertEquals(width / 2, l.sliderLeft() + l.sliderSpan() / 2);
                assertEquals(176, l.sliderSpan());
                assertEquals(32, l.sliderLeft() - l.editorLeft());
                assertEquals(32, l.editorLeft() + l.editorSpan() - l.sliderLeft() - l.sliderSpan());
                int ring = Math.min((int) Math.ceil(width * .35f), l.ringLimit());
                int span = l.boardWidth();
                assertTrue(l.boardLeft() > ring && l.boardLeft() + span <= width - 104);
                assertTrue(5 * l.boardCard() + 8 <= span);
                assertTrue(HoldemLayout.BOARD_TEXT_HEIGHT + 3 * l.boardCard() / 2 < l.editorTop());
                assertTrue(l.editorLeft() >= ring || l.editorTop() > ring);
            }
        }
    }

    @Test
    public void publicGeometryDoesNotFollowPrivateControlsOrHotbar() {
        for (int width : List.of(320, 427, 445, 480, 510, 591, 640, 854, 960)) {
            for (int height : List.of(240, 254, 270, 320, 360, 540)) {
                for (int hud : List.of(0, 24, 49, 120)) {
                    var active = HoldemLayout.screen(width, height, hud, true);
                    var waiting = HoldemLayout.waiting(width, height, hud);
                    var inspect = HoldemLayout.screen(width, height, hud, false);
                    assertTrue(active.cardWidth(active.expanded()) > waiting.cardWidth(waiting.expanded()));
                    var log = HoldemFeedback.historyBox(active);
                    assertTrue(log.left() >= active.boardRight() + 4);
                    assertTrue(log.row() >= 6);
                    assertTrue(active.ringLimit() * 100 <= height * 42);
                    assertTrue(log.top() > active.editorTop() + 97
                            || log.left() > active.editorLeft() + active.editorSpan() + 6);
                    for (var layout : List.of(active, waiting, inspect)) {
                        assertEquals(width / 2, layout.boardLeft() + layout.boardWidth() / 2);
                        assertEquals(active.boardWidth(), layout.boardWidth());
                        assertEquals(active.boardBottom(), layout.boardBottom());
                        assertEquals(active.captionWidth(), layout.captionWidth());
                        assertEquals(active.boardCard(), layout.boardCard());
                        assertTrue(layout.boardCard() >= 8);
                        assertTrue(layout.boardBottom() + HoldemLayout.CAPTION_HEIGHT < active.editorTop());
                        assertEquals(active.ringLimit(), layout.ringLimit());
                        assertEquals(log, HoldemFeedback.historyBox(layout));
                    }
                }
            }
        }
    }

    @Test
    public void historyClearsTheRightSeatAndStaysInPlaceThroughShowdownAt1080p() {
        for (int scale : new int[]{2, 3, 4}) {
            int w = 1920 / scale, h = 1080 / scale;
            var log = HoldemFeedback.historyBox(HoldemLayout.waiting(w, h, 0));
            // 八席 1080p 原图右侧邻座牌背到约 710 像素，保留至少 20 像素的间隙。
            assertTrue(log.top() * scale >= 730);
            assertEquals(8, w - log.left() - log.width());
            assertEquals(8, h - log.top() - log.height(4));
            assertEquals(scale == 4 ? 92 : 120, log.width());
            assertEquals(26, log.header());
            assertTrue(log.row() >= 12);
            assertTrue(log.left() >= w / 2 + 132 + 6);
            assertFalse(log.visible(0));
            for (int rows = 1; rows <= 4; rows++) {
                assertTrue(log.visible(rows));
                assertTrue(log.top() + log.height(rows) <= h - 8);
            }
            for (int hud : new int[]{0, 24, 49, h / 3}) {
                for (var layout : List.of(HoldemLayout.screen(w, h, hud, true),
                        HoldemLayout.waiting(w, h, hud), HoldemLayout.screen(w, h, hud, false))) {
                    assertEquals(log, HoldemFeedback.historyBox(layout));
                    var place = HoldemSettlement.place(layout);
                    int end = (int) Math.ceil(place.y() + HoldemAwards.HEIGHT * place.scale()) + 5;
                    assertTrue(log.top() >= end);
                }
            }
        }
    }

    @Test
    public void narrowHistoryStaysBelowTheBalanceAndBesideTheHotbar() {
        for (int w = 320; w <= 434; w++) {
            for (int h : new int[]{240, 270, 360, 540}) {
                var layout = HoldemLayout.waiting(w, h, h / 3);
                var playing = HoldemFeedback.historyBox(layout);
                assertTrue(playing.visible(4));
                assertTrue(playing.row() >= 10);
                assertTrue(playing.left() >= w / 2 + 94);
                assertTrue(playing.top() + playing.height(4) <= h - 6);
                var action = HoldemLayout.screen(w, h, 0, true);
                assertEquals(playing, HoldemFeedback.historyBox(action));
                assertTrue(playing.top() >= action.handY() + 2);
                var place = HoldemSettlement.place(layout);
                assertTrue(playing.top() >= place.y() + HoldemAwards.HEIGHT * place.scale() + 5);
            }
        }
    }

    @Test
    public void eachAwardFitsTheSameSettlementFrameAtCompactSizes() {
        for (int width : List.of(320, 427, 570, 640, 960)) {
            for (int height : List.of(240, 320, 360, 540)) {
                for (int inset : List.of(0, 24, 42, height / 3)) {
                    var layout = new HoldemLayout(width, height, inset, inset == 0, inset == 0);
                    var panel = HoldemSettlement.place(layout);
                    assertEquals(width / 2f, panel.x() + 210 * panel.scale(), .001);
                    for (int i = -1; i < 8; i++) {
                        assertTrue(panel.y() + HoldemAwards.height(i) * panel.scale() < layout.bottom());
                        assertTrue(HoldemAwards.height(i) <= HoldemAwards.HEIGHT);
                    }
                }
            }
        }
    }

    @Test
    public void feltEnclosesOnlyRevealedCardsAndLeavesRoomForTheEditor() {
        for (int width : List.of(320, 427, 640, 960)) {
            for (int height : List.of(240, 360, 540)) {
                var layout = new HoldemLayout(width, height);
                int span = layout.boardWidth();
                int card = layout.boardCard();
                assertEquals(HoldemLayout.HEADER_HEIGHT, HoldemLayout.boardHeight(0, card));
                for (int count : List.of(1, 2, 3, 4, 5)) {
                    int panel = HoldemLayout.boardHeight(count, card);
                    int shadowEnd = HoldemLayout.CARDS_TOP + 3 * card / 2 + 2;
                    assertTrue(shadowEnd + 3 <= panel - 3);
                    assertTrue(count * card + (count - 1) * 2 + 16 <= span);
                    assertTrue(TableHud.TOP + panel
                            + HoldemLayout.CAPTION_HEIGHT < layout.editorTop());
                }
            }
        }
    }

    @Test
    public void inspectionAndReturnClearOccupiedHotbarWithoutShrinkingTheHand() {
        for (int height : List.of(240, 270, 320, 360, 540)) {
            for (int hud : List.of(0, 24, 49, 62, 120)) {
                var expanded = HoldemLayout.screen(640, height, hud, false);
                var decision = HoldemLayout.screen(640, height, hud, true);
                int safe = height - Math.max(24, Math.min(height / 3, hud));
                assertTrue(HoldemSettlement.place(expanded).centerY() < safe);
                assertTrue(expanded.handY() + expanded.cardWidth(true) * 3 / 2 + 2 < safe);
                assertTrue(expanded.expanded());
                assertTrue(HoldemLayout.BOARD_TEXT_HEIGHT + 3 * decision.boardCard() / 2 < decision.editorTop());
                if (hud == 0) assertEquals(height, decision.bottom());
                if (height >= 360 && hud == 49) assertEquals(height - hud, decision.bottom());
            }
        }
    }

    @Test
    public void buttonStateKeepsTheChosenAmountAndAllInVisuallyDistinct() {
        var style = HoldemStyle.ButtonStyle.PRIMARY;
        var idle = style.face(true, false, false);
        assertEquals(idle, style.face(true, false, true));
        assertEquals(HoldemStyle.GOLD, style.face(true, true, false).outline());
        assertEquals(1, style.face(true, true, true).offset());
        assertEquals(style.face(false, false, false), style.face(false, true, true));
        var colors = new HashSet<Integer>();
        for (var button : HoldemStyle.ButtonStyle.values()) {
            assertTrue(colors.add(button.face(true, false, false).fill()));
        }
        assertFalse(colors.contains(style.face(false, true, true).fill()));
    }

    @Test
    public void publicStreetAndClockUseVisibleProgress() {
        assertEquals("pre_flop", HoldemHud.street(0));
        assertEquals("flop", HoldemHud.street(3));
        assertEquals("turn_card", HoldemHud.street(4));
        assertEquals("river", HoldemHud.street(5));
        assertEquals(1, HoldemHud.fraction(45_000), 0);
        assertEquals(.25f, HoldemHud.fraction(11_250), 0);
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
        assertEquals(26_000, result.readingMillis());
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
