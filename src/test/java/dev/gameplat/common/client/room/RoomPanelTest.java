package dev.gameplat.common.client.room;

import dev.gameplat.common.client.ui.UiIcon;
import dev.gameplat.common.network.RoomUpdate;
import dev.gameplat.common.network.RoomView;
import dev.gameplat.engine.GameDefinition;
import dev.gameplat.engine.GameId;
import dev.gameplat.engine.games.colorcards.rules.ColorCards;
import dev.gameplat.engine.games.doudizhu.Doudizhu;
import io.netty.buffer.Unpooled;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.resources.ResourceLocation;
import org.junit.Test;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static dev.gameplat.common.network.RoomView.Action.*;
import static org.junit.Assert.*;

public class RoomPanelTest {
    private static final RoomView.Member HOST = new RoomView.Member(new UUID(0, 1), "Host", 3, true, false);
    private static final RoomView.Member FIRST = new RoomView.Member(new UUID(0, 2), "First", 0, false, true);
    private static final RoomView.Member SECOND = new RoomView.Member(new UUID(0, 3), "Second", 1, false, true);

    private static RoomView room(GameDefinition game, int mask, RoomView.Action action, RoomView.Member... members) {
        return new RoomView(ResourceLocation.tryParse("minecraft:overworld"), BlockPos.ZERO, new UUID(1, 2),
                game.id(), game.maxPlayers(), mask, List.of(members), action, 42L);
    }

    @Test
    public void twoMaidPokerRoomShowsBothReadyNamesWithoutInventingAHost() {
        var first = new RoomView.Member(FIRST.playerId(), "小明", 1, false, true, true);
        var second = new RoomView.Member(SECOND.playerId(), "小明", 3, false, true, true);
        var sent = room(Doudizhu.GAME, 0b1111, NONE, first, second);
        var buffer = new FriendlyByteBuf(Unpooled.buffer());
        try {
            new RoomUpdate(Optional.of(sent), RoomUpdate.Panel.OPEN).encode(buffer);
            var view = RoomUpdate.decode(buffer).view().orElseThrow();
            assertEquals(sent, view);
            assertEquals(0, buffer.readableBytes());
            assertArrayEquals(new Object[]{2, 3}, ((TranslatableContents) RoomPanel.count(view).getContents()).getArgs());
            var rows = new RoomRows(view);
            assertEquals(second, rows.occupant(0));
            assertEquals(first, rows.occupant(1));
            assertNotEquals(rows.occupant(0).playerId(), rows.occupant(1).playerId());
            assertEquals(UiIcon.READY, RoomPanel.statusIcon(rows.occupant(0)));
            assertEquals(UiIcon.READY, RoomPanel.statusIcon(rows.occupant(1)));
            assertEquals("empty", rows.emptySeatKey(2));
            assertFalse(RoomPanel.actionable(view.action()));
            assertFalse(view.canFill());
        } finally {
            buffer.release();
        }
        assertThrows(IllegalArgumentException.class, () ->
                new RoomView.Member(FIRST.playerId(), "小明", 1, true, true, true));
        assertThrows(IllegalArgumentException.class, () ->
                new RoomView.Member(FIRST.playerId(), "小明", 1, false, false, true));
    }

    @Test
    public void fourthChairHostGoesFirstWithoutChangingTheNetworkView() {
        var sent = room(Doudizhu.GAME, 0b1111, NONE, FIRST, HOST, SECOND);
        var buffer = new FriendlyByteBuf(Unpooled.buffer());
        try {
            new RoomUpdate(Optional.of(sent), RoomUpdate.Panel.OPEN).encode(buffer);
            var view = RoomUpdate.decode(buffer).view().orElseThrow();
            assertEquals(sent, view);
            assertEquals(0, buffer.readableBytes());
            assertEquals("game.pekora_game_plat.doudizhu",
                    ((TranslatableContents) RoomPanel.title(view).getContents()).getKey());
            assertArrayEquals(new Object[]{3, 3}, ((TranslatableContents) RoomPanel.count(view).getContents()).getArgs());
            var rows = new RoomRows(view);
            assertEquals(3, RoomRows.count(view));
            assertEquals(HOST, rows.occupant(0));
            assertEquals(SECOND, rows.occupant(1));
            assertEquals(FIRST, rows.occupant(2));
            assertEquals(UiIcon.CROWN, RoomPanel.statusIcon(rows.occupant(0)));
            assertEquals(List.of(FIRST, HOST, SECOND), view.members());
            assertEquals("unavailable", RoomPanel.actionKey(view, true));
            assertFalse(RoomPanel.actionable(view.action()));
            assertTrue(RoomPanel.hasLeaderboard(view));
            assertEquals("poker.open", LeaderboardPanel.key(view.game(), "open"));
        } finally {
            buffer.release();
        }
    }

    private static RoomView.Member at(RoomView.Member player, int chair) {
        return new RoomView.Member(player.playerId(), player.name(), chair, player.host(), player.ready());
    }

    @Test
    public void everyThreeChairCombinationSkipsTheGapInCounterclockwiseOrder() {
        for (int[] order : new int[][]{{3, 2, 1}, {3, 2, 0}, {3, 1, 0}, {2, 1, 0}}) {
            int occupied = (1 << order[0]) | (1 << order[1]) | (1 << order[2]);
            for (int i = 0; i < order.length; i++) {
                var host = at(HOST, order[i]);
                var next = at(FIRST, order[(i + 1) % 3]);
                var last = at(SECOND, order[(i + 2) % 3]);
                for (int mask : new int[]{occupied, 0b1111}) {
                    var room = room(Doudizhu.GAME, mask, START, last, next, host);
                    var rows = new RoomRows(room);
                    assertEquals(host, rows.occupant(0));
                    assertEquals(next, rows.occupant(1));
                    assertEquals(last, rows.occupant(2));
                    assertEquals("start", RoomPanel.actionKey(room, true));
                }
            }
        }
    }

    @Test
    public void switchingChairsAndTransferringTheHostReordersOnlyTheDisplayedRows() {
        var original = new RoomRows(room(Doudizhu.GAME, 0b1111, START, HOST, FIRST, SECOND));
        var moved = at(FIRST, 2);
        var swapped = new RoomRows(room(Doudizhu.GAME, 0b1111, START, HOST, moved, SECOND));
        assertEquals(FIRST, original.occupant(2));
        assertEquals(moved, swapped.occupant(1));
        assertEquals(UiIcon.READY, RoomPanel.statusIcon(swapped.occupant(1)));
        assertEquals(SECOND, swapped.occupant(2));

        var newHost = new RoomView.Member(SECOND.playerId(), SECOND.name(), 1, true, false);
        var room = room(Doudizhu.GAME, 0b1111, NONE, moved, newHost);
        var after = new RoomRows(room);
        assertEquals(newHost, after.occupant(0));
        assertEquals(moved, after.occupant(1));
        assertNull(after.occupant(2));
        assertEquals("empty", after.emptySeatKey(2));
        assertArrayEquals(new Object[]{2, 3}, ((TranslatableContents) RoomPanel.count(room).getContents()).getArgs());
    }

    @Test
    public void openChairsMissingChairsAndColorCardsKeepTheirOwnLabels() {
        var waiting = room(Doudizhu.GAME, 0b1011, NONE, HOST, FIRST);
        assertEquals("wait_players", RoomPanel.actionKey(waiting, true));
        var seats = new RoomRows(waiting);
        assertEquals(FIRST, seats.occupant(1));
        assertNull(seats.occupant(2));
        assertEquals("empty", seats.emptySeatKey(2));
        var shortRoom = new RoomRows(room(Doudizhu.GAME, 0b1001, NONE, HOST));
        assertEquals("empty", shortRoom.emptySeatKey(1));
        assertEquals("missing", shortRoom.emptySeatKey(2));
        var missing = new RoomRows(room(Doudizhu.GAME, 0b1001, NONE, FIRST, HOST));
        assertEquals("missing", missing.emptySeatKey(2));
        var guest = new RoomView.Member(SECOND.playerId(), SECOND.name(), 1, false, false);
        assertEquals("wait_players", RoomPanel.actionKey(room(Doudizhu.GAME, 0b1011, NONE, HOST, FIRST, guest), true));
        var colors = room(ColorCards.GAME, 0b1111, START, HOST, FIRST, SECOND);
        var original = new RoomRows(colors);
        assertEquals(FIRST, original.occupant(0));
        assertEquals(SECOND, original.occupant(1));
        assertEquals(HOST, original.occupant(2));
        assertEquals(3, RoomRows.count(colors));
        assertEquals("start", RoomPanel.actionKey(colors, true));
        assertTrue(RoomPanel.hasLeaderboard(colors));
        assertArrayEquals(new Object[]{3, 4}, ((TranslatableContents) RoomPanel.count(colors).getContents()).getArgs());
    }

    @Test
    public void eighthChairSurvivesTheWireAndRowsFollowTheTableRatherThanTheIdentifier() {
        var members = java.util.stream.IntStream.range(0, 8)
                .mapToObj(i -> new RoomView.Member(new UUID(1, i), "P" + i, i, i == 7, i != 7))
                .toArray(RoomView.Member[]::new);
        var full = room(ColorCards.GAME, 255, START, members);
        var rows = new RoomRows(roundTrip(full));
        assertFalse(full.canFill());
        var order = new int[]{0, 4, 1, 5, 2, 6, 3, 7};
        for (int i = 0; i < order.length; i++) assertEquals(members[order[i]], rows.occupant(i));
        var sparse = roundTrip(room(ColorCards.GAME, 129, FILL_ONLY, members[7]));
        assertTrue(sparse.canFill());
        assertEquals(1, RoomRows.count(sparse));
        assertEquals(members[7], new RoomRows(sparse).occupant(0));
        assertArrayEquals(new Object[]{1, 2}, ((TranslatableContents) RoomPanel.count(sparse).getContents()).getArgs());
        for (var bad : List.of(room(ColorCards.GAME, 256, NONE), room(Doudizhu.GAME, 16, NONE),
                room(ColorCards.GAME, 255, NONE, HOST, HOST), room(ColorCards.GAME, 15, NONE, members[7]))) {
            assertThrows(IllegalArgumentException.class, () -> roundTrip(bad));
        }
    }

    private static RoomView roundTrip(RoomView view) {
        var buffer = new FriendlyByteBuf(Unpooled.buffer());
        try {
            new RoomUpdate(Optional.of(view), RoomUpdate.Panel.OPEN).encode(buffer);
            var received = RoomUpdate.decode(buffer).view().orElseThrow();
            assertEquals(view, received);
            assertEquals(0, buffer.readableBytes());
            return received;
        } finally {
            buffer.release();
        }
    }

    @Test
    public void onlySeatedMembersTakeSpaceEvenWhenSeatsAreSparseOrTheRoomIsEmpty() {
        var maid = new RoomView.Member(SECOND.playerId(), "小雪", 4, false, true, true);
        var sparse = room(ColorCards.GAME, 0b10111101, START, HOST, maid, FIRST);
        assertArrayEquals(new Object[]{3, 6}, ((TranslatableContents) RoomPanel.count(sparse).getContents()).getArgs());
        var rows = new RoomRows(sparse);
        assertEquals(FIRST, rows.occupant(0));
        assertEquals(maid, rows.occupant(1));
        assertEquals(HOST, rows.occupant(2));
        assertEquals(List.of(HOST, maid, FIRST), sparse.members());
        var empty = room(ColorCards.GAME, 0, NONE);
        assertArrayEquals(new Object[]{0, 0}, ((TranslatableContents) RoomPanel.count(empty).getContents()).getArgs());
        assertEquals(0, RoomPanelLayout.fit(320, 240, empty).rows());
    }

    @Test
    public void zeroThroughEightMembersFitWithoutPlaceholderRowsAtEveryScale() {
        for (int n = 0; n <= 8; n++) {
            var members = java.util.stream.IntStream.range(0, n)
                    .mapToObj(i -> new RoomView.Member(new UUID(1, i), "P" + i, i, i == 0, i != 0))
                    .toArray(RoomView.Member[]::new);
            var view = room(ColorCards.GAME, 255, n == 0 ? NONE : n == 1 ? FILL_ONLY : START, members);
            for (int[] size : new int[][]{{320, 240}, {427, 240}, {854, 323}, {854, 324}, {1920, 1080}}) {
                var box = RoomPanelLayout.fit(size[0], size[1], view);
                assertEquals(n, box.rows());
                assertTrue(box.bottom() * box.scale() <= size[1] - 42);
                assertTrue(box.left() >= 0);
                for (int i = 0; i < n; i++) {
                    assertNotNull(new RoomRows(view).occupant(i));
                    assertTrue(box.rowTop(i) + box.rowHeight() < box.buttonTop());
                    for (int j = 0; j < i; j++) {
                        assertTrue(box.rowLeft(i) >= box.rowRight(j) || box.rowTop(i) >= box.rowTop(j) + box.rowHeight());
                    }
                }
                assertEquals(n > 0 && n < 8, box.onFill(box.fillLeft() * box.scale(), box.buttonTop() * box.scale()));
            }
        }
    }

    @Test
    public void unknownGameCannotBorrowAnotherTablesChairs() {
        var view = room(Doudizhu.GAME, 15, NONE, HOST);
        var unknown = new RoomView(view.dimension(), view.center(), view.tableId(), new GameId("unknown"),
                3, 15, view.members(), NONE, 0);
        assertThrows(IllegalArgumentException.class, () -> roundTrip(unknown));
    }

    @Test
    public void malformedCapacityDoesNotResizeTheGameLayout() {
        for (var game : List.of(Doudizhu.GAME, ColorCards.GAME)) {
            var view = room(game, 0b1111, NONE, HOST);
            for (int capacity : new int[]{0, 2, 32}) {
                var bad = new RoomView(view.dimension(), view.center(), view.tableId(), view.game(),
                        capacity, view.chairMask(), view.members(), view.action(), view.actionRevision());
                assertEquals(RoomRows.count(view), RoomPanelLayout.fit(320, 240, bad).rows());
            }
        }
    }

    @Test
    public void buttonAndLeaderboardUseTheDisplayedRowCountAtEveryScale() {
        for (int[] size : new int[][]{{320, 240}, {427, 240}, {854, 480}, {1920, 1080}, {2560, 1440}, {3840, 2160}}) {
            for (var game : List.of(Doudizhu.GAME, ColorCards.GAME)) {
                var view = room(game, 0b1111, START, HOST, FIRST, SECOND);
                var box = RoomPanelLayout.fit(size[0], size[1], view);
                assertEquals(RoomRows.count(view), box.rows());
                int left = (box.left() + RoomPanelLayout.PADDING) * box.scale();
                int right = (box.right() - RoomPanelLayout.PADDING) * box.scale();
                int endOfRows = box.rowTop(box.rows() - 1) + box.rowHeight();
                int top = (endOfRows + RoomPanelLayout.PADDING) * box.scale();
                int bottom = top + RoomPanelLayout.BUTTON_HEIGHT * box.scale();
                assertFalse(box.onButton(left, top - 1));
                assertFalse(box.onButton(left - 1, top));
                assertTrue(box.onButton(left, top));
                assertEquals(!view.canFill(), box.onButton(right - 1, bottom - 1));
                assertEquals(view.canFill(), box.onFill(right - 1, bottom - 1));
                assertFalse(box.onButton(right, top));
                assertFalse(box.onButton(left, bottom));
                assertTrue(box.bottom() * box.scale() <= size[1] - 42);
                int ranking = (box.top() - 23) * box.scale();
                assertTrue(ranking >= 0);
                assertTrue(box.onLeaderboard(left, ranking));
                assertFalse(box.onLeaderboard(left, top));
                assertFalse(box.onButton(left, ranking));
            }
        }
    }

    @Test
    public void missingChairsPromptAndFullTablesNeverOfferFill() {
        var missing = room(Doudizhu.GAME, 0b1001, NEED_CHAIRS, HOST);
        assertEquals("need_chairs", RoomPanel.actionKey(missing, true));
        assertFalse(RoomPanel.actionable(missing.action()));
        assertFalse(missing.canFill());
        assertFalse(room(ColorCards.GAME, 0b1001, START, HOST, FIRST).canFill());
        assertFalse(room(Doudizhu.GAME, 0b1111, START, HOST, FIRST, SECOND).canFill());
        assertFalse(room(ColorCards.GAME, 0b1111, NONE, HOST).canFill());
    }

    @Test
    public void separateHostButtonsKeepBothLabelsAndIgnoreTheGapAtAllScales() {
        for (int[] size : new int[][]{{320, 240}, {427, 240}, {854, 480}, {1920, 1080}, {3840, 2160}}) {
            for (var view : List.of(room(ColorCards.GAME, 0b1111, START, HOST, FIRST),
                    room(ColorCards.GAME, 0b1010, FILL_ONLY, HOST), room(Doudizhu.GAME, 0b1011, FILL_ONLY, HOST))) {
                var box = RoomPanelLayout.fit(size[0], size[1], view);
                assertTrue(box.split());
                assertEquals("start", RoomPanel.actionKey(view, true));
                assertEquals(view.action() == START, RoomPanel.actionable(view.action()));
                assertTrue(box.buttonRight() - box.left() - RoomPanelLayout.PADDING >= 65);
                assertTrue(box.right() - RoomPanelLayout.PADDING - box.fillLeft() >= 65);
                int y = box.buttonTop() * box.scale();
                int gap = box.buttonRight() * box.scale();
                int fill = box.fillLeft() * box.scale();
                assertTrue(box.onButton(gap - 1, y));
                assertFalse(box.onButton(gap, y));
                assertFalse(box.onFill(gap, y));
                assertFalse(box.onFill(fill - 1, y));
                assertTrue(box.onFill(fill, y));
                assertFalse(box.onButton(fill, y));
                assertFalse(box.onFill(fill, y - 1));
                assertFalse(box.onFill(fill, y + RoomPanelLayout.BUTTON_HEIGHT * box.scale()));
                assertFalse(box.onFill((box.right() - RoomPanelLayout.PADDING) * box.scale(), y));
                assertFalse(box.onFill(fill, (box.top() - 12) * box.scale()));
            }
        }
    }

    @Test
    public void hostSymbolTakesPrecedenceAndWaitingHasNoReadyCheck() {
        var player = new UUID(1, 2);
        for (boolean ready : new boolean[]{true, false}) {
            assertEquals(UiIcon.CROWN, RoomPanel.statusIcon(new RoomView.Member(player, "Host", 1, true, ready)));
            assertEquals(ready ? UiIcon.READY : UiIcon.WAITING,
                    RoomPanel.statusIcon(new RoomView.Member(player, "Guest", 2, false, ready)));
        }
    }

    @Test
    public void waitingViewingAndStartingNeverEnableTheButton() {
        assertFalse(RoomPanel.actionable(NONE));
        assertFalse(RoomPanel.actionable(START_ACCEPTED));
        assertTrue(RoomPanel.actionable(READY));
        assertTrue(RoomPanel.actionable(CANCEL_READY));
        assertTrue(RoomPanel.actionable(START));
    }
}
