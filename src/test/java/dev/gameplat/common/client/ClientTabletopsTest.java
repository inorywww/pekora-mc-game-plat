package dev.gameplat.common.client;

import dev.gameplat.common.game.colorcards.network.update.ColorCardsUpdate.Panel;
import dev.gameplat.common.game.colorcards.network.update.TabletopUpdate;
import dev.gameplat.common.game.colorcards.sync.TabletopTracker;
import dev.gameplat.common.game.colorcards.view.ColorCardsSnapshot;
import dev.gameplat.common.game.colorcards.view.ColorCardsTabletop;
import dev.gameplat.engine.games.colorcards.card.CardColor;
import dev.gameplat.engine.games.colorcards.card.CardKind;
import dev.gameplat.engine.games.colorcards.event.PublicAction;
import dev.gameplat.engine.games.colorcards.view.PublicPiles;
import dev.gameplat.engine.games.colorcards.view.PublicTurn;
import net.minecraft.core.BlockPos;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.Assert.*;

public class ClientTabletopsTest {
    private static final ResourceLocation WORLD = ResourceLocation.tryParse("minecraft:overworld");
    private static final ResourceLocation OTHER = ResourceLocation.tryParse("minecraft:the_nether");
    private static final BlockPos POS = new BlockPos(1, 65, -2);
    private static final BlockPos NEXT = POS.east(5);
    private final Connection connection = new Connection(PacketFlow.CLIENTBOUND);
    private final ColorCardsTabletop first = view(1, 1);
    private final ColorCardsTabletop second = view(2, 2);

    @Before
    public void connect() {
        ClientTabletops.connect(connection);
    }

    @After
    public void reset() {
        ClientTabletops.disconnect();
        ClientColorCards.replace(Optional.empty(), Panel.CLOSE);
    }

    @Test
    public void passerbySceneFollowsDistanceAndLoadedTablesWithoutOpeningPanel() {
        var tracker = new TabletopTracker();
        var inside = Vec3.atCenterOf(POS).add(7.999, 0, 0);
        assertTrue(TabletopTracker.nearby(WORLD, inside, WORLD, POS));
        assertTrue(TabletopTracker.nearby(WORLD, inside, WORLD, NEXT));
        tracker.observe(WORLD, POS, first);
        tracker.observe(WORLD, NEXT, second);
        flush(tracker);
        var scene = ClientTabletops.sceneAt(WORLD, POS, 100).orElseThrow();
        assertEquals(first.piles(), scene.piles());
        assertEquals(first.hands(), scene.hands());
        assertTrue(scene.flights().isEmpty());
        assertTrue(ClientColorCards.current().isEmpty());
        assertFalse(ClientColorCards.expanded());

        var edge = Vec3.atCenterOf(POS).add(8, 0, 0);
        assertFalse(TabletopTracker.nearby(WORLD, edge, WORLD, POS));
        assertTrue(TabletopTracker.nearby(WORLD, edge, WORLD, NEXT));
        tracker.observe(WORLD, NEXT, second);
        flush(tracker);
        assertTrue(ClientTabletops.sceneAt(WORLD, POS, 101).isEmpty());
        assertTrue(ClientTabletops.sceneAt(WORLD, NEXT, 101).isPresent());

        // 区块卸载或拆桌后，停止 observe，最后一张桌的视图和动画也应被撤走。
        flush(tracker);
        assertTrue(ClientTabletops.sceneAt(WORLD, NEXT, 102).isEmpty());
        assertTrue(ClientTabletops.playbackAt(WORLD, NEXT, 102).isEmpty());
        tracker.observe(WORLD, NEXT, second);
        flush(tracker);
        assertTrue(ClientTabletops.sceneAt(WORLD, NEXT, 103).orElseThrow().flights().isEmpty());
        assertFalse(ClientColorCards.expanded());
    }

    @Test
    public void decorationLimitOnlyDropsExtrasAndReleasesIdleTables() {
        var camera = Vec3.atCenterOf(POS);
        var positions = List.of(NEXT, POS, POS.west(5));
        var play = new PublicAction(List.of(new PublicAction.Played(10, CardColor.RED, CardKind.NUMBER, 7)));
        int seq = 0;
        for (var pos : positions) {
            var table = view(seq + 1, 1);
            var key = new TabletopUpdate.Key(WORLD, pos, table.tableId(), table.roundId());
            ClientTabletops.receive(connection, WORLD, new TabletopUpdate(++seq, key, Optional.of(table)), 0);
            ClientTabletops.receive(connection, WORLD, new TabletopUpdate(++seq, key, Optional.of(table), List.of(play)), 1);
        }
        assertTrue(ClientTabletops.showDecorations(WORLD, POS, camera, 10));
        assertTrue(ClientTabletops.showDecorations(WORLD, POS.west(5), camera, 10));
        assertFalse(ClientTabletops.showDecorations(WORLD, NEXT, camera, 10));
        assertTrue(ClientTabletops.playbackAt(WORLD, NEXT, 10).isPresent());
        assertTrue(ClientTabletops.showDecorations(WORLD, NEXT, camera, 1000));
        assertFalse(ClientTabletops.showDecorations(WORLD, NEXT, camera.add(-1, 0, 0), 1000));
    }

    @Test
    public void independentlyTracksNearbyTablesAcrossDepartureAndReturn() {
        var tracker = new TabletopTracker();
        tracker.observe(WORLD, POS, first);
        tracker.observe(WORLD, NEXT, second);
        flush(tracker);
        assertEquals(first, ClientTabletops.at(WORLD, POS).orElseThrow());
        assertEquals(second, ClientTabletops.at(WORLD, NEXT).orElseThrow());

        tracker.observe(WORLD, NEXT, second);
        flush(tracker);
        assertTrue(ClientTabletops.at(WORLD, POS).isEmpty());
        assertEquals(second, ClientTabletops.at(WORLD, NEXT).orElseThrow());
        flush(tracker);
        assertTrue(ClientTabletops.at(WORLD, NEXT).isEmpty());
        tracker.observe(WORLD, POS, first);
        flush(tracker);
        assertEquals(first, ClientTabletops.at(WORLD, POS).orElseThrow());
    }

    @Test
    public void rejectsDuplicatesLatePacketsAndMismatchedRemovalsAfterRematchOrReplacement() {
        var rematch = view(1, 2);
        receive(1, first);
        receive(2, rematch);
        receive(2, first);
        receive(1, first);
        assertEquals(rematch, ClientTabletops.at(WORLD, POS).orElseThrow());
        remove(3, first);
        assertEquals(rematch, ClientTabletops.at(WORLD, POS).orElseThrow());
        receive(4, second);
        remove(5, rematch);
        assertEquals(second, ClientTabletops.at(WORLD, POS).orElseThrow());
        remove(6, second);
        receive(4, second);
        assertTrue(ClientTabletops.at(WORLD, POS).isEmpty());
        assertThrows(IllegalArgumentException.class,
                () -> new TabletopUpdate(7, key(WORLD, first), Optional.of(second)));
    }

    @Test
    public void dimensionChangeClearsOldWorldButKeepsConnectionSequence() {
        receive(10, first);
        assertTrue(ClientTabletops.at(OTHER, POS).isEmpty());
        ClientTabletops.unload(WORLD);
        assertTrue(ClientTabletops.at(WORLD, POS).isEmpty());
        ClientTabletops.receive(connection, OTHER, packet(9, OTHER, first));
        assertTrue(ClientTabletops.at(OTHER, POS).isEmpty());
        ClientTabletops.receive(connection, OTHER, packet(11, OTHER, second));
        ClientTabletops.receive(connection, OTHER, packet(12, WORLD, first));
        ClientTabletops.unload(WORLD);
        assertTrue(ClientTabletops.at(WORLD, POS).isEmpty());
        assertEquals(second, ClientTabletops.at(OTHER, POS).orElseThrow());
    }

    @Test
    public void reconnectAcceptsNewSequenceAndIgnoresQueuedOldConnection() {
        receive(50, first);
        ClientTabletops.disconnect();
        receive(51, first);
        assertTrue(ClientTabletops.at(WORLD, POS).isEmpty());
        var next = new Connection(PacketFlow.CLIENTBOUND);
        ClientTabletops.connect(next);
        ClientTabletops.receive(next, WORLD, packet(1, WORLD, second));
        receive(52, first);
        assertEquals(second, ClientTabletops.at(WORLD, POS).orElseThrow());
        ClientTabletops.receive(next, WORLD, packet(2, WORLD, first));
        assertEquals(first, ClientTabletops.at(WORLD, POS).orElseThrow());
    }

    @Test
    public void publicUpdatesAndPersonalPanelNeverClearEachOther() {
        var snapshot = new ColorCardsSnapshot(WORLD, POS, first.tableId(), first.roundId(), List.of(),
                Optional.empty(), Optional.empty(), Optional.empty(), 0, Optional.empty());
        ClientColorCards.replace(Optional.of(snapshot), Panel.OPEN);
        receive(1, first);
        remove(2, first);
        assertTrue(ClientColorCards.expanded());
        assertEquals(snapshot, ClientColorCards.current().orElseThrow());
        receive(3, first);
        ClientColorCards.collapse();
        ClientColorCards.replace(Optional.empty(), Panel.CLOSE);
        assertEquals(first, ClientTabletops.at(WORLD, POS).orElseThrow());
        receive(4, second);
        assertTrue(ClientColorCards.current().isEmpty());
        assertFalse(ClientColorCards.expanded());
    }

    private void flush(TabletopTracker tracker) {
        tracker.flush(update -> ClientTabletops.receive(connection, WORLD, update));
    }

    private void receive(long sequence, ColorCardsTabletop view) {
        ClientTabletops.receive(connection, WORLD, packet(sequence, WORLD, view));
    }

    private void remove(long sequence, ColorCardsTabletop view) {
        ClientTabletops.receive(connection, WORLD,
                new TabletopUpdate(sequence, key(WORLD, view), Optional.empty()));
    }

    private static TabletopUpdate packet(long sequence, ResourceLocation dimension, ColorCardsTabletop view) {
        return new TabletopUpdate(sequence, key(dimension, view), Optional.of(view));
    }

    private static TabletopUpdate.Key key(ResourceLocation dimension, ColorCardsTabletop view) {
        return new TabletopUpdate.Key(dimension, POS, view.tableId(), view.roundId());
    }

    private static ColorCardsTabletop view(long table, long round) {
        return new ColorCardsTabletop(new UUID(1, table), new UUID(2, round), ColorCardsTabletop.Phase.PLAYING,
                new PublicPiles(107, 1, CardKind.NUMBER, 7, CardColor.RED, false),
                List.of(new ColorCardsTabletop.Hand(10, 0, Optional.empty(), 7),
                        new ColorCardsTabletop.Hand(20, 2, Optional.empty(), 7)),
                Optional.of(new PublicTurn(10, false, true, 0, Optional.empty())));
    }
}
