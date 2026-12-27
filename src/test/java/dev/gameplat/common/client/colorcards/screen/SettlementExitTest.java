package dev.gameplat.common.client.colorcards.screen;

import dev.gameplat.common.client.ClientColorCards;
import dev.gameplat.common.client.ClientRoom;
import dev.gameplat.common.client.colorcards.input.CardInputMode.Surface;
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
            assertEquals(Surface.SCREEN, ClientColorCards.surface(player, true, false, false));
            SettlementPanel.close(view);
            assertFalse(ClientColorCards.expanded());
            room(RoomUpdate.Panel.KEEP);
            assertTrue(ClientRoom.expanded());
            disconnect();
        }
    }

    @Test
    public void nonParticipantAndDismountedPlayerHaveNoSettlementOrReturnAction() {
        show(table, round, Panel.KEEP);
        room(RoomUpdate.Panel.CLOSE);
        assertEquals(Surface.NONE, ClientColorCards.surface(winner, false, false, false));
        assertEquals(Surface.NONE, ClientColorCards.surface(watcher, true, true, true));
        assertEquals(Surface.NONE, ClientColorCards.surface(watcher, false, false, true));
        assertFalse(ClientRoom.expanded());
    }

    @Test
    public void dismissalIsScopedToTableRoundAndConnection() {
        var view = show(table, round, Panel.KEEP);
        SettlementPanel.close(view);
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
