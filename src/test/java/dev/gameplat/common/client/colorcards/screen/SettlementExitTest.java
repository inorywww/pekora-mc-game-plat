package dev.gameplat.common.client.colorcards.screen;

import dev.gameplat.common.client.ClientColorCards;
import dev.gameplat.common.client.ClientRoom;
import dev.gameplat.common.game.colorcards.network.update.ColorCardsUpdate.Panel;
import dev.gameplat.common.game.colorcards.view.ColorCardsSnapshot;
import dev.gameplat.common.network.RoomUpdate;
import dev.gameplat.common.network.RoomView;
import dev.gameplat.engine.games.colorcards.view.Settlement;
import dev.gameplat.engine.games.colorcards.view.Settlement.Entry;
import dev.gameplat.engine.games.colorcards.view.Settlement.Outcome;
import dev.gameplat.engine.GameId;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import org.junit.After;
import org.junit.Test;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.Assert.*;

public class SettlementExitTest {
    private final UUID table = UUID.randomUUID(), round = UUID.randomUUID();
    private final UUID winner = UUID.randomUUID(), loser = UUID.randomUUID(), watcher = UUID.randomUUID();
    private final ResourceLocation dimension = ResourceLocation.tryParse("minecraft:overworld");
    private int stopped;

    private ColorCardsSnapshot show(UUID tableId, UUID roundId, Panel panel) {
        var result = new Settlement(roundId, List.of(new Entry(8, winner, Outcome.WIN, 0),
                new Entry(2, loser, Outcome.LOSS, 3)));
        var snapshot = new ColorCardsSnapshot(dimension, BlockPos.ZERO, tableId, roundId, List.of(),
                Optional.empty(), Optional.empty(), Optional.of(result), 0, Optional.empty());
        ClientColorCards.replace(Optional.of(snapshot), panel);
        return snapshot;
    }

    private void room(RoomUpdate.Panel panel) {
        ClientRoom.replace(Optional.of(new RoomView(dimension, BlockPos.ZERO, table,
                new GameId("color_cards"), 4, 3, List.of(), RoomView.Action.NONE, 0)), panel);
    }

    @After
    public void disconnect() {
        ClientRoom.replace(Optional.empty(), RoomUpdate.Panel.CLOSE);
        ClientColorCards.disconnect();
    }

    @Test
    public void winAndLossReturnEvenWhenRoomArrivesLater() {
        for (UUID player : List.of(winner, loser)) {
            var view = show(table, round, Panel.KEEP);
            var exit = SettlementExit.resolve(view, player, true);
            assertEquals(SettlementExit.ROOM, exit);
            exit.close(view, () -> stopped++);
            assertFalse(ClientColorCards.expanded());
            room(RoomUpdate.Panel.KEEP);
            assertTrue(ClientRoom.expanded());
            assertEquals(0, stopped);
            disconnect();
        }
    }

    @Test
    public void watchingOrLeavingDoesNotOpenTheUnderlyingRoom() {
        var view = show(table, round, Panel.KEEP);
        room(RoomUpdate.Panel.OPEN);
        assertEquals(SettlementExit.LEAVE, SettlementExit.resolve(view, winner, false));
        assertEquals(SettlementExit.LEAVE, SettlementExit.resolve(view, watcher, true));
        var exit = SettlementExit.resolve(view, watcher, false);
        assertEquals(SettlementExit.LEAVE, exit);
        exit.close(view, () -> stopped++);
        assertEquals(1, stopped);
        assertFalse(ClientRoom.expanded());
        assertTrue(ClientColorCards.current().isEmpty());
        show(table, round, Panel.OPEN);
        assertFalse(ClientColorCards.hasVisibleSettlement());
    }

    @Test
    public void dismissalIsScopedToTableRoundAndConnection() {
        var view = show(table, round, Panel.KEEP);
        SettlementExit.ROOM.close(view, () -> fail("unexpected unsubscribe"));
        show(table, round, Panel.KEEP);
        assertFalse(ClientColorCards.expanded());
        ClientColorCards.replace(Optional.empty(), Panel.CLOSE);
        show(UUID.randomUUID(), round, Panel.KEEP);
        assertTrue(ClientColorCards.hasVisibleSettlement());
        show(table, round, Panel.OPEN);
        assertFalse(ClientColorCards.expanded());
        show(table, UUID.randomUUID(), Panel.KEEP);
        assertTrue(ClientColorCards.expanded());
        disconnect();
        show(table, round, Panel.KEEP);
        assertTrue(ClientColorCards.expanded());
    }
}
