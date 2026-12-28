package dev.gameplat.common.client;

import dev.gameplat.common.game.colorcards.network.update.TabletopUpdate;
import dev.gameplat.common.game.colorcards.view.ColorCardsSnapshot;
import dev.gameplat.common.game.colorcards.view.ColorCardsTabletop;
import dev.gameplat.common.game.colorcards.view.ColorCardsTabletop.Phase;
import dev.gameplat.engine.games.colorcards.card.CardColor;
import dev.gameplat.engine.games.colorcards.card.CardKind;
import dev.gameplat.engine.games.colorcards.event.CardEffect;
import dev.gameplat.engine.games.colorcards.event.PublicAction;
import dev.gameplat.engine.games.colorcards.event.PublicAction.*;
import dev.gameplat.engine.games.colorcards.view.PublicPiles;
import dev.gameplat.engine.games.colorcards.view.PublicTurn;
import net.minecraft.core.BlockPos;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.resources.ResourceLocation;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.UUID;

import static org.junit.Assert.*;

public class ClientTabletopPlaybackTest {
    private static final ResourceLocation WORLD = ResourceLocation.tryParse("minecraft:overworld");
    private static final BlockPos A = BlockPos.ZERO;
    private static final BlockPos B = A.east(4);
    private static final PublicAction DRAW = new PublicAction(List.of(new Drew(10, 1)));
    private final Connection connection = new Connection(PacketFlow.CLIENTBOUND);
    private long now;

    @Before
    public void connect() {
        ClientTabletops.connect(connection);
    }

    @After
    public void disconnect() {
        ClientTabletops.disconnect();
    }

    @Test
    public void identicalOpeningRefreshKeepsOriginalFlightAndGapCancelsIt() {
        var base = view(1, 7, Phase.PLAYING);
        var opening = new ColorCardsTabletop(base.tableId(), base.roundId(), Phase.PLAYING,
                base.piles(), base.hands(), Optional.of(new PublicTurn(20, true, true, 0, Optional.empty())));
        var key = key(A, opening);
        ClientTabletops.receive(connection, WORLD,
                new TabletopUpdate(1, key, Optional.of(opening), List.of(), true), 100);
        var baseline = ClientTabletops.landings(WORLD, A).orElseThrow();
        var viewer = new ColorCardsSnapshot(WORLD, A, key.tableId(), key.roundId(), List.of(),
                Optional.empty(), Optional.empty(), Optional.empty(), 0, Optional.empty());
        for (int sequence = 2; sequence <= 3; sequence++) {
            ClientTabletops.receive(connection, WORLD,
                    new TabletopUpdate(sequence, key, Optional.of(opening), List.of(), sequence == 3), 250);
            var scene = ClientTabletops.sceneAt(WORLD, A, 300).orElseThrow();
            assertEquals(5, scene.flights().size());
            assertEquals(scene.hands(), ClientTabletops.openingHands(viewer, 300));
            assertEquals(1, ClientTabletops.openingHands(viewer, 350).get(1).count());
            assertEquals(.8f, scene.flights().get(0).progress(), 0);
            assertSame(baseline, ClientTabletops.landings(WORLD, A).orElseThrow());
        }
        ClientTabletops.receive(connection, WORLD, new TabletopUpdate(5, key, Optional.of(opening)), 310);
        assertTrue(ClientTabletops.sceneAt(WORLD, A, 320).orElseThrow().flights().isEmpty());
        assertTrue(ClientTabletops.openingHands(viewer, 350).isEmpty());
        assertTrue(baseline.interrupted());
    }

    @Test
    public void openingRequiresFreshOrderedPacketAndDoesNotRestartOnDuplicateOrReconnect() {
        var base = view(1, 7, Phase.PLAYING);
        var opening = new ColorCardsTabletop(base.tableId(), base.roundId(), Phase.PLAYING,
                base.piles(), base.hands(), Optional.of(new PublicTurn(20, true, true, 0, Optional.empty())));
        var packet = new TabletopUpdate(1, key(A, opening), Optional.of(opening), List.of(), true);
        ClientTabletops.receive(connection, WORLD, packet, 0);
        ClientTabletops.receive(connection, WORLD, packet, 300);
        var scene = ClientTabletops.sceneAt(WORLD, A, 300).orElseThrow();
        assertEquals(115, scene.piles().stockSize());
        assertEquals(0, scene.piles().discardSize());
        assertEquals(opening, ClientTabletops.at(WORLD, A).orElseThrow());
        ClientTabletops.receive(connection, WORLD,
                new TabletopUpdate(3, key(B, opening), Optional.of(opening), List.of(), true), 310);
        assertEquals(opening.piles(), ClientTabletops.sceneAt(WORLD, A, 320).orElseThrow().piles());
        assertEquals(opening.piles(), ClientTabletops.sceneAt(WORLD, B, 320).orElseThrow().piles());
        var next = new Connection(PacketFlow.CLIENTBOUND);
        ClientTabletops.connect(next);
        ClientTabletops.receive(next, WORLD, new TabletopUpdate(1, key(A, opening), Optional.of(opening)), 400);
        assertEquals(opening.piles(), ClientTabletops.sceneAt(WORLD, A, 400).orElseThrow().piles());
        assertThrows(IllegalArgumentException.class, () ->
                new TabletopUpdate(2, key(A, base), Optional.of(base), List.of(), true));
    }

    @Test
    public void preservesRequestOrderAndSkipsElapsedEffectsWithoutWaitingForFrames() {
        var before = view(1, 7, Phase.PLAYING);
        var after = view(1, 6, Phase.PLAYING);
        var latest = view(1, 7, Phase.PLAYING);
        send(1, A, before);
        var cards = new PublicAction(List.of(new Played(10, CardColor.RED, CardKind.NUMBER, 7),
                new Played(10, CardColor.BLUE, CardKind.NUMBER, 7), new Recycled(12)));
        send(2, A, after, cards, DRAW);
        now = 50;
        send(3, A, latest, DRAW);
        assertSame(latest, ClientTabletops.at(WORLD, A).orElseThrow());
        var first = ClientTabletops.playbackAt(WORLD, A, 190).orElseThrow();
        assertEquals(cards.events().subList(0, 2), first.events());
        assertEquals(0.5f, first.progress(), 0.0001f);
        assertEquals(before, first.batch().before());
        assertEquals(after, first.batch().after());
        assertEquals(first, ClientTabletops.playbackAt(WORLD, A, 190).orElseThrow());
        assertEquals(List.of(new Recycled(12)), ClientTabletops.playbackAt(WORLD, A, 380).orElseThrow().events());
        var next = ClientTabletops.playbackAt(WORLD, A, 900).orElseThrow();
        assertEquals(1, next.actionIndex());
        assertEquals(120, next.elapsedMillis());
        assertEquals(after, ClientTabletops.playbackAt(WORLD, A, 1030).orElseThrow().batch().before());
        assertTrue(ClientTabletops.playbackAt(WORLD, A, 1280).isEmpty());
        assertSame(latest, ClientTabletops.at(WORLD, A).orElseThrow());
    }

    @Test
    public void globalSequenceHandlesInterleavingDuplicatesAndMissingUpdates() {
        var view = view(1, 7, Phase.PLAYING);
        var other = view(2, 6, Phase.PLAYING);
        send(1, A, view);
        send(2, B, other);
        send(3, A, view, DRAW);
        send(4, B, other, DRAW);
        now = 100;
        send(4, B, view, DRAW);
        send(3, A, other, DRAW);
        for (var pos : List.of(A, B)) {
            assertEquals(100, ClientTabletops.playbackAt(WORLD, pos, now).orElseThrow().elapsedMillis());
        }
        send(6, A, other, DRAW);
        send(5, B, view, DRAW);
        assertSame(other, ClientTabletops.at(WORLD, A).orElseThrow());
        assertSame(other, ClientTabletops.at(WORLD, B).orElseThrow());
        assertTrue(ClientTabletops.playbackAt(WORLD, A, now).isEmpty());
        assertTrue(ClientTabletops.playbackAt(WORLD, B, now).isEmpty());
        send(7, B, other, DRAW);
        assertTrue(ClientTabletops.playbackAt(WORLD, B, now).isEmpty());
        send(8, B, other, DRAW);
        assertTrue(ClientTabletops.playbackAt(WORLD, B, now).isPresent());
    }

    @Test
    public void newBaselineAfterRemovalRematchUnloadOrReconnectNeverReplays() {
        var view = view(1, 7, Phase.PLAYING);
        var next = view(2, 7, Phase.PLAYING);
        send(1, A, view, DRAW);
        assertTrue(ClientTabletops.playbackAt(WORLD, A, now).isEmpty());
        send(2, A, view, DRAW);
        assertTrue(ClientTabletops.playbackAt(WORLD, A, now).isPresent());
        send(3, A, next, DRAW);
        assertTrue(ClientTabletops.playbackAt(WORLD, A, now).isEmpty());
        send(4, A, next, DRAW);
        ClientTabletops.receive(connection, WORLD, new TabletopUpdate(5, key(A, view), Optional.empty()), now);
        assertTrue(ClientTabletops.playbackAt(WORLD, A, now).isPresent());
        ClientTabletops.receive(connection, WORLD, new TabletopUpdate(6, key(A, next), Optional.empty()), now);
        assertTrue(ClientTabletops.playbackAt(WORLD, A, now).isEmpty());
        send(7, A, next, DRAW);
        assertTrue(ClientTabletops.playbackAt(WORLD, A, now).isEmpty());
        send(8, A, next, DRAW);
        ClientTabletops.unload(WORLD);
        assertTrue(ClientTabletops.playbackAt(WORLD, A, now).isEmpty());
        send(9, A, next);
        send(10, A, next, DRAW);
        ClientTabletops.connect(new Connection(PacketFlow.CLIENTBOUND));
        send(11, A, next, DRAW);
        assertTrue(ClientTabletops.playbackAt(WORLD, A, now).isEmpty());
    }

    @Test
    public void pauseAndSnapshotOnlyCorrectionsInterruptButFinalActionCanPlay() {
        var view = view(1, 7, Phase.PLAYING);
        send(1, A, view);
        send(2, A, view, DRAW);
        send(3, A, view(1, 7, Phase.PAUSED), DRAW);
        assertTrue(ClientTabletops.playbackAt(WORLD, A, now).isEmpty());
        send(4, A, view);
        send(5, A, view, DRAW);
        send(6, A, view);
        assertTrue(ClientTabletops.playbackAt(WORLD, A, now).isEmpty());
        var win = new PublicAction(List.of(new RoundEnded(OptionalInt.of(10))));
        send(7, A, view(1, 0, Phase.SETTLED), win);
        assertEquals(win.events(), ClientTabletops.playbackAt(WORLD, A, 999).orElseThrow().events());
        assertTrue(ClientTabletops.sceneAt(WORLD, A, 999).orElseThrow().roundEndEffect().isPresent());
        now = 1100;
        send(8, A, view(1, 0, Phase.SETTLED));
        assertEquals(1499, ClientTabletops.playbackAt(WORLD, A, 1499).orElseThrow().elapsedMillis());
        assertTrue(ClientTabletops.sceneAt(WORLD, A, 1499).orElseThrow().roundEndEffect().isPresent());
        assertTrue(ClientTabletops.playbackAt(WORLD, A, 1500).isEmpty());
        assertTrue(ClientTabletops.sceneAt(WORLD, A, 1500).isEmpty());
        assertTrue(ClientTabletops.at(WORLD, A).isPresent());
        now = 1600;
        send(9, A, view(1, 0, Phase.SETTLED), win);
        assertTrue(ClientTabletops.sceneAt(WORLD, A, 1600).isEmpty());
    }

    @Test
    public void penaltyCompressionStopsAtDoubleSpeedAndPreservesAnimationTime() {
        var before = view(1, 7, Phase.PLAYING);
        var latest = view(1, 8, Phase.PLAYING);
        var penalty = new PublicAction(List.of(new CardEffect.PenaltyAccepted(10, 2), new Drew(10, 2)));
        send(1, A, before);
        // 7 段共 7000 ms，超出两倍速上限。丢弃动画后下一批可以正常播放。
        send(2, A, latest, penalty, penalty, penalty, penalty, penalty, penalty, penalty);
        assertTrue(ClientTabletops.playbackAt(WORLD, A, 0).isEmpty());
        assertSame(latest, ClientTabletops.at(WORLD, A).orElseThrow());
        // 6 次断带各 600 ms，摸牌各 400 ms，合计 6000 ms，恰好压到 3000 ms。
        send(3, A, latest, penalty, penalty, penalty, penalty, penalty, penalty);
        var last = ClientTabletops.playbackAt(WORLD, A, 2999).orElseThrow();
        assertEquals(5, last.actionIndex());
        assertEquals(1, last.eventIndex());
        assertEquals(398, last.elapsedMillis());
        assertEquals(400, last.durationMillis());
        assertTrue(ClientTabletops.playbackAt(WORLD, A, 3000).isEmpty());
    }

    @Test
    public void backlogAndLongFrameStallFallBackToLatestSnapshot() {
        var view = view(1, 7, Phase.PLAYING);
        var latest = view(1, 8, Phase.PLAYING);
        send(1, A, view);
        send(2, A, view, DRAW);
        send(3, A, latest, new PublicAction(Collections.nCopies(12, new Drew(10, 1))));
        assertTrue(ClientTabletops.playbackAt(WORLD, A, now).isEmpty());
        assertSame(latest, ClientTabletops.at(WORLD, A).orElseThrow());
        send(4, A, latest, DRAW);
        now = 10000;
        assertTrue(ClientTabletops.playbackAt(WORLD, A, now).isEmpty());
        send(5, A, latest, DRAW);
        assertEquals(0, ClientTabletops.playbackAt(WORLD, A, now).orElseThrow().elapsedMillis());
    }

    private void send(long sequence, BlockPos pos, ColorCardsTabletop view, PublicAction... actions) {
        ClientTabletops.receive(connection, WORLD,
                new TabletopUpdate(sequence, key(pos, view), Optional.of(view), List.of(actions)), now);
    }

    private static TabletopUpdate.Key key(BlockPos pos, ColorCardsTabletop view) {
        return new TabletopUpdate.Key(WORLD, pos, view.tableId(), view.roundId());
    }

    private static ColorCardsTabletop view(int round, int count, Phase phase) {
        return new ColorCardsTabletop(new UUID(1, 1), new UUID(2, round), phase,
                new PublicPiles(114 - count, 1, CardKind.NUMBER, 7, CardColor.RED, false),
                List.of(new ColorCardsTabletop.Hand(10, 0, Optional.empty(), count),
                        new ColorCardsTabletop.Hand(20, 2, Optional.empty(), 7)),
                phase == Phase.SETTLED ? Optional.empty() : Optional.of(new PublicTurn(10, false, true, 0, Optional.empty())));
    }
}
