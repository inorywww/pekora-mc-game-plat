package dev.gameplat.common.client;

import dev.gameplat.common.client.room.RoomPanelLayout;
import dev.gameplat.common.game.colorcards.network.update.CardDelivery;
import dev.gameplat.common.game.colorcards.network.update.ColorCardsUpdate;
import dev.gameplat.common.game.colorcards.network.update.OutsideManagement;
import dev.gameplat.common.client.room.LeaderboardLayout;
import dev.gameplat.common.network.ReadyRequest;
import dev.gameplat.common.network.RoomUpdate;
import dev.gameplat.common.network.RoomUpdate.Panel;
import dev.gameplat.common.network.RoomView;
import dev.gameplat.common.network.StartRequest;
import dev.gameplat.common.network.StopWatchingRequest;
import dev.gameplat.engine.GameId;
import io.netty.buffer.Unpooled;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import org.junit.After;
import org.junit.Test;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.Assert.*;

public class ClientRoomTest {
    private final UUID table = UUID.randomUUID();

    @Test
    public void collapseReleasesInputAtOnceAndCannotFadeOverAnotherTable() {
        receive(view(table, 3), Panel.OPEN);
        long now = 100;
        ClientRoom.collapse(now);
        assertFalse(ClientRoom.expanded());
        assertTrue(ClientRoom.closingOpacity(now) > 0);
        assertEquals(0, ClientRoom.closingOpacity(now + 160), 0);
        receive(view(UUID.randomUUID(), 3), Panel.KEEP);
        assertEquals(0, ClientRoom.closingOpacity(now), 0);
        receive(view(table, 3), Panel.OPEN);
        ClientRoom.collapse();
        assertEquals(0, ClientRoom.closingOpacity(now), 0);
    }

    @Test
    public void closingSettlementReturnsOnlyToMatchingRoomBeforeOrAfterRoomSync() {
        ClientRoom.returnToTable(table);
        receive(view(table, 3), Panel.KEEP);
        assertTrue(ClientRoom.expanded());
        ClientRoom.collapse();
        receive(view(table, 3), Panel.KEEP);
        assertFalse(ClientRoom.expanded());
        ClientRoom.returnToTable(table);
        assertTrue(ClientRoom.expanded());
        receive(Optional.empty(), Panel.CLOSE);
        ClientRoom.returnToTable(table);
        receive(view(UUID.randomUUID(), 3), Panel.KEEP);
        assertFalse(ClientRoom.expanded());
    }

    @Test
    public void leaderboardFitsSmallWindowAndScaledHitAreasStaySeparate() {
        for (int[] size : new int[][]{{320, 240}, {854, 480}, {1920, 1080}}) {
            var room = RoomPanelLayout.fit(size[0], size[1]);
            int x = (room.left() + 10) * room.scale();
            int y = (room.top() - 12) * room.scale();
            assertTrue(y > 0);
            assertTrue(room.onLeaderboard(x, y));
            assertFalse(room.onButton(x, y));
            assertFalse(room.onLeaderboard(x, (room.buttonTop() + 5) * room.scale()));
            var board = LeaderboardLayout.fit(size[0], size[1]);
            assertTrue(board.left() >= 0 && board.top() >= 0);
            assertTrue((board.left() + LeaderboardLayout.WIDTH) * board.scale() <= size[0]);
            assertTrue((board.top() + LeaderboardLayout.HEIGHT) * board.scale() <= size[1]);
            assertTrue(board.onBack((board.left() + 235) * board.scale(), (board.top() + 10) * board.scale()));
            assertFalse(board.onBack(board.left() * board.scale(), board.top() * board.scale()));
        }
    }

    @After
    public void logout() {
        ClientRoom.replace(Optional.empty(), Panel.CLOSE);
        ClientColorCards.disconnect();
    }

    @Test
    public void closingRoomAtStartNeverCreatesAMatchViewAndIndependentManagementDoesNotReopenIt() {
        receive(view(table, 3), Panel.OPEN);
        assertTrue(ClientRoom.expanded());
        receive(Optional.empty(), Panel.CLOSE);
        assertFalse(ClientRoom.expanded());
        assertTrue(ClientColorCards.current().isEmpty());
        assertTrue(ClientColorCards.management().isEmpty());

        var management = new OutsideManagement(ResourceLocation.tryParse("minecraft:overworld"), BlockPos.ZERO,
                table, UUID.randomUUID(), 1, UUID.randomUUID(), true, List.of());
        ClientColorCards.receive(new CardDelivery(1, 0, CardDelivery.Result.UPDATE,
                new ColorCardsUpdate(Optional.empty(), ColorCardsUpdate.Panel.CLOSE, Optional.of(management))), 100);
        assertTrue(ClientRoom.current().isEmpty());
        assertFalse(ClientRoom.expanded());
        assertTrue(ClientColorCards.closeManagement(management));
        receive(view(table, 3), Panel.KEEP);
        assertFalse(ClientRoom.expanded());
    }

    @Test
    public void initialSyncAndExplicitCloseDoNotRequestCursor() {
        receive(view(table, 1), Panel.KEEP);
        assertFalse(ClientRoom.expanded());
        receive(view(table, 1), Panel.CLOSE);
        assertFalse(ClientRoom.expanded());
        assertTrue(ClientRoom.current().isPresent());
    }

    @Test
    public void firstSeatOpensAndOnlySameTableKeepsManualCollapse() {
        receive(view(table, 1), Panel.OPEN);
        receive(view(table, 3), Panel.KEEP);
        assertTrue(ClientRoom.expanded());
        ClientRoom.collapse();
        receive(view(table, 5), Panel.KEEP);
        assertFalse(ClientRoom.expanded());
        var next = UUID.randomUUID();
        receive(view(next, 3), Panel.OPEN);
        assertEquals(next, ClientRoom.current().orElseThrow().tableId());
        assertTrue(ClientRoom.expanded());
    }

    @Test
    public void ordinaryChangesDoNotReopenButExplicitInspectionDoes() {
        receive(view(table, 1), Panel.OPEN);
        assertTrue(ClientRoom.expanded());
        ClientRoom.collapse();
        receive(view(table, 3), Panel.KEEP);
        assertFalse(ClientRoom.expanded());
        assertEquals(3, ClientRoom.current().orElseThrow().chairMask());
        receive(view(table, 3), Panel.OPEN);
        assertTrue(ClientRoom.expanded());
    }

    @Test
    public void replacementAtSamePositionDoesNotInheritExpandedState() {
        receive(view(table, 3), Panel.OPEN);
        receive(view(UUID.randomUUID(), 3), Panel.KEEP);
        assertFalse(ClientRoom.expanded());
    }

    @Test
    public void revocationClearsViewAndOpenState() {
        receive(view(table, 1), Panel.OPEN);
        receive(Optional.empty(), Panel.CLOSE);
        assertFalse(ClientRoom.expanded());
        assertTrue(ClientRoom.current().isEmpty());
    }

    @Test
    public void onlyGuestActionsProduceReadyRequests() {
        assertTrue(ReadyRequest.from(view(table, 3, RoomView.Action.NONE)).isEmpty());
        assertTrue(ReadyRequest.from(view(table, 3, RoomView.Action.START)).isEmpty());
        for (var action : List.of(RoomView.Action.READY, RoomView.Action.CANCEL_READY)) {
            receive(Optional.of(view(table, 3, action)), Panel.OPEN);
            var request = ClientRoom.current().flatMap(ReadyRequest::from).orElseThrow();
            var buffer = new FriendlyByteBuf(Unpooled.buffer());
            try {
                request.encode(buffer);
                assertEquals(new ReadyRequest(table, 42, action == RoomView.Action.READY), ReadyRequest.decode(buffer));
                assertEquals(0, buffer.readableBytes());
                assertTrue(ClientRoom.expanded());
            } finally {
                buffer.release();
            }
        }
    }

    @Test
    public void onlyStartActionCarriesAUsableStartRequest() {
        for (var action : RoomView.Action.values()) {
            receive(Optional.of(view(table, 3, action)), Panel.OPEN);
            var request = ClientRoom.current().flatMap(StartRequest::from);
            if (action != RoomView.Action.START) {
                assertTrue(request.isEmpty());
                continue;
            }
            var buffer = new FriendlyByteBuf(Unpooled.buffer());
            try {
                request.orElseThrow().encode(buffer);
                assertEquals(new StartRequest(table, 42, 0), StartRequest.decode(buffer));
                assertEquals(0, buffer.readableBytes());
            } finally {
                buffer.release();
            }
        }
    }

    @Test
    public void fillUsesOnlyCurrentHostPermissionsAndTheExactObservedChairPositions() {
        for (var action : RoomView.Action.values()) {
            var room = view(table, 0b1010, action);
            receive(Optional.of(room), Panel.OPEN);
            var request = StartRequest.from(ClientRoom.current().orElseThrow(), true);
            if (action != RoomView.Action.START && action != RoomView.Action.FILL_ONLY) {
                assertTrue(request.isEmpty());
                continue;
            }
            var buffer = new FriendlyByteBuf(Unpooled.buffer());
            try {
                request.orElseThrow().encode(buffer);
                var received = StartRequest.decode(buffer);
                assertEquals(new StartRequest(table, 42, 0b1010), received);
                assertTrue(received.fill());
                assertEquals(0, buffer.readableBytes());
                assertNotEquals(request, StartRequest.from(room));
                assertNotEquals(request, StartRequest.from(view(table, 0b1100, action), true));
                assertNotEquals(request, StartRequest.from(view(table, 0b1111, action), true));
                assertNotEquals(request, StartRequest.from(view(UUID.randomUUID(), 0b1010, action), true));
            } finally {
                buffer.release();
            }
        }
    }

    @Test
    public void stopWatchingRequestRoundTripsEmptyPayload() {
        var buffer = new FriendlyByteBuf(Unpooled.buffer());
        try {
            StopWatchingRequest.INSTANCE.encode(buffer);
            assertEquals(0, buffer.readableBytes());
            assertEquals(StopWatchingRequest.INSTANCE, StopWatchingRequest.decode(buffer));
        } finally {
            buffer.release();
        }
    }

    @Test
    public void scaledHitBoxMatchesButtonAndExcludesEdges() {
        for (int width : List.of(320, 854, 1920, 2560)) {
            var box = RoomPanelLayout.fit(width, width * 3 / 4);
            int left = (box.left() + RoomPanelLayout.PADDING) * box.scale();
            int top = box.buttonTop() * box.scale();
            int right = (box.right() - RoomPanelLayout.PADDING) * box.scale();
            int bottom = top + RoomPanelLayout.BUTTON_HEIGHT * box.scale();
            assertTrue(box.onButton(left, top));
            assertTrue(box.onButton(right - 0.1, bottom - 0.1));
            assertFalse(box.onButton(left - 0.1, top));
            assertFalse(box.onButton(right, top));
            assertFalse(box.onButton(left, bottom));
        }
    }

    private static Optional<RoomView> view(UUID id, int mask) {
        return Optional.of(view(id, mask, RoomView.Action.NONE));
    }

    private static RoomView view(UUID id, int mask, RoomView.Action action) {
        return new RoomView(ResourceLocation.tryParse("minecraft:overworld"), BlockPos.ZERO,
                id, new GameId("color_cards"), 4, mask, List.of(), action, 42);
    }

    private static void receive(Optional<RoomView> view, Panel panel) {
        var buffer = new FriendlyByteBuf(Unpooled.buffer());
        try {
            var sent = new RoomUpdate(view, panel);
            sent.encode(buffer);
            var update = RoomUpdate.decode(buffer);
            assertEquals(sent, update);
            assertEquals(0, buffer.readableBytes());
            ClientRoom.replace(update.view(), update.panel());
        } finally {
            buffer.release();
        }
    }
}
