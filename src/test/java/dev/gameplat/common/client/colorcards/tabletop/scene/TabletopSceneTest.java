package dev.gameplat.common.client.colorcards.tabletop.scene;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.gameplat.common.client.colorcards.tabletop.layout.TabletopLayout;
import dev.gameplat.common.client.colorcards.tabletop.playback.TabletopPlayback;
import dev.gameplat.common.game.colorcards.view.ColorCardsTabletop;
import dev.gameplat.common.game.colorcards.view.ColorCardsTabletop.Hand;
import dev.gameplat.common.game.colorcards.view.ColorCardsTabletop.Phase;
import dev.gameplat.engine.games.colorcards.event.CardEffect;
import dev.gameplat.engine.games.colorcards.event.PublicAction;
import dev.gameplat.engine.games.colorcards.event.PublicAction.*;
import dev.gameplat.engine.games.colorcards.view.PublicPiles;
import dev.gameplat.engine.games.colorcards.view.PublicTurn;
import net.minecraft.core.Direction;
import org.junit.Test;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static dev.gameplat.engine.games.colorcards.card.CardColor.*;
import static dev.gameplat.engine.games.colorcards.card.CardKind.*;
import static org.junit.Assert.*;

public class TabletopSceneTest {
    private static final UUID OWNER = new UUID(1, 1);
    private static final UUID OTHER = new UUID(2, 2);
    private final TabletopPlayback playback = new TabletopPlayback();

    @Test
    public void drawLeavesStockBeforeJoiningFanAndNeverShowsPrivateFace() {
        var before = view(7, 107, 1, 7);
        var after = view(8, 106, 1, 7);
        start(before, after, new Drew(20, 1));
        var scene = sample(125);
        assertEquals(106, scene.piles().stockSize());
        assertEquals(7, stationary(scene, OTHER));
        assertEquals(0, stationary(scene, OWNER));
        assertEquals(1, scene.flights().size());
        var flight = scene.flights().get(0);
        assertTrue(flight.face().isEmpty());
        assertEquals(7, flight.slot());
        assertEquals(107, flight.pileSize());
        flight.motion(TabletopLayout.forFacing(Direction.NORTH)).apply(new PoseStack(), flight.progress());
        assertStatic(after, 250);
    }

    @Test
    public void overlappingPlaysExposeOnlyLandedCardsAndSkipToLatestOnStall() {
        var before = view(7, 107, 1, 7);
        var after = view(4, 107, 4, 3);
        start(before, after, new Played(20, RED, NUMBER, 1), new Played(20, RED, NUMBER, 2),
                new Played(20, RED, NUMBER, 3));
        assertEquals(6, stationary(sample(30), OTHER));
        assertEquals(7, sample(299).piles().number());
        var scene = sample(310);
        assertEquals(1, scene.piles().number());
        assertEquals(2, scene.piles().discardSize());
        assertEquals(4, stationary(scene, OTHER));
        assertEquals(0, stationary(scene, OWNER));
        assertEquals(2, scene.flights().size());
        assertEquals(2, scene.flights().get(0).face().orElseThrow().number());
        assertEquals(4, scene.flights().get(1).pileSize());
        assertEquals(scene, sample(310));
        assertEquals(2, sample(380).piles().number());
        assertStatic(after, 5000);
    }

    @Test
    public void drawAcrossRecycleKeepsTopAndReservesCappedSlots() {
        var before = view(12, 1, 102, 7);
        var after = view(15, 99, 1, 7);
        start(before, after, new Drew(20, 1), new Recycled(101), new Drew(20, 2));
        assertEquals(11, stationary(sample(100), OTHER));
        var first = sample(700);
        assertEquals(100, first.piles().stockSize());
        assertEquals(1, first.flights().size());
        assertEquals(11, stationary(first, OTHER));
        var second = sample(800);
        assertEquals(99, second.piles().stockSize());
        assertEquals(1, second.piles().discardSize());
        assertEquals(7, second.piles().number());
        assertEquals(10, stationary(second, OTHER));
        assertEquals(2, second.flights().size());
        assertEquals(13, second.hands().get(0).count());
        assertStatic(after, 1050);
    }

    @Test
    public void interruptionAndPauseDiscardAllReservations() {
        var before = view(7, 107, 1, 7);
        var after = view(6, 107, 2, 4);
        start(before, after, new Played(20, RED, NUMBER, 4));
        assertEquals(7, sample(100).piles().number());
        playback.interrupt();
        assertStatic(after, 101);
        start(before, after, new Played(20, RED, NUMBER, 4));
        var paused = new ColorCardsTabletop(after.tableId(), after.roundId(), Phase.PAUSED,
                after.piles(), after.hands(), after.turn());
        playback.receive(paused, List.of(), 120);
        assertStatic(paused, 121);
    }

    @Test
    public void queuedFrameUsesCurrentOperatorAndCannotReplaceTopWhenShieldBlocksLightning() {
        var before = view(7, 106, 1, 7);
        var after = view(6, 106, 3, 7);
        start(before, after, new Played(20, NONE, SHIELD, -1),
                new CardEffect.Shielded(20, CardEffect.ShieldUse.LIGHTNING));
        var replaced = new ColorCardsTabletop(after.tableId(), after.roundId(), Phase.PLAYING,
                after.piles(), List.of(new Hand(20, 3, Optional.of(OTHER), 6), after.hands().get(1)), after.turn());
        var scene = SceneSampler.sample(replaced, playback.sample(150));
        assertEquals(0, stationary(scene, OTHER));
        assertEquals(6, stationary(scene, OWNER));
        assertEquals(after.piles(), sample(300).piles());
    }

    @Test
    public void queuedDrawStartsFromLandedPlayAndSkipsDirectlyToLatestOnCorrection() {
        var before = view(7, 107, 1, 7);
        var afterPlay = view(6, 107, 2, 1);
        var afterDraw = view(7, 106, 2, 1);
        start(before, afterPlay, new Played(20, RED, NUMBER, 1));
        playback.receive(afterDraw, List.of(new PublicAction(List.of(new Drew(20, 1)))), 40);
        assertEquals(before.piles(), sample(200).piles());
        var scene = sample(310);
        assertEquals(afterDraw.piles(), scene.piles());
        assertEquals(6, stationary(scene, OTHER));
        assertTrue(scene.flights().get(0).face().isEmpty());
        playback.receive(afterDraw, List.of(), 320);
        assertStatic(afterDraw, 320);
    }

    @Test
    public void inconsistentSourceFallsBackWithoutInventingCards() {
        var latest = view(7, 0, 108, 7);
        start(latest, latest, new Drew(20, 1));
        assertStatic(latest, 100);
    }

    private void start(ColorCardsTabletop before, ColorCardsTabletop after, Event... events) {
        playback.receive(before, List.of(), 0);
        playback.receive(after, List.of(new PublicAction(List.of(events))), 0);
    }

    private TabletopScene sample(long now) {
        return SceneSampler.sample(playback.latest(), playback.sample(now));
    }

    private void assertStatic(ColorCardsTabletop latest, long now) {
        assertEquals(new TabletopScene(latest.piles(), latest.hands(), List.of()), sample(now));
    }

    private static int stationary(TabletopScene scene, UUID viewer) {
        return scene.stationary(scene.hands().get(0), viewer).size();
    }

    private static ColorCardsTabletop view(int count, int stock, int discard, int number) {
        return new ColorCardsTabletop(new UUID(3, 1), new UUID(4, 1), Phase.PLAYING,
                new PublicPiles(stock, discard, NUMBER, number, RED, false),
                List.of(new Hand(20, 3, Optional.of(OWNER), count), new Hand(10, 1, Optional.of(OTHER), 7)),
                Optional.of(new PublicTurn(20, false, true, 0, Optional.empty())));
    }
}
