package dev.gameplat.common.client.colorcards.audio;

import dev.gameplat.common.client.ClientTabletops;
import dev.gameplat.common.client.colorcards.audio.TableSounds.Tone;
import dev.gameplat.common.client.colorcards.tabletop.playback.TabletopPlayback;
import dev.gameplat.common.game.colorcards.network.update.TabletopUpdate;
import dev.gameplat.common.game.colorcards.network.update.TabletopUpdate.Key;
import dev.gameplat.common.game.colorcards.view.ColorCardsTabletop;
import dev.gameplat.common.game.colorcards.view.ColorCardsTabletop.Hand;
import dev.gameplat.common.game.colorcards.view.ColorCardsTabletop.Phase;
import dev.gameplat.engine.games.colorcards.card.CardColor;
import dev.gameplat.engine.games.colorcards.card.CardKind;
import dev.gameplat.engine.games.colorcards.event.CardEffect.WheelStopped;
import dev.gameplat.engine.games.colorcards.event.LightningEffect;
import dev.gameplat.engine.games.colorcards.event.PublicAction;
import dev.gameplat.engine.games.colorcards.rules.Wheel;
import dev.gameplat.engine.games.colorcards.view.PublicPiles;
import dev.gameplat.engine.games.colorcards.view.PublicTurn;
import dev.gameplat.engine.games.colorcards.view.PublicWheel;
import dev.gameplat.engine.games.colorcards.view.PublicWheel.Stage;
import net.minecraft.core.BlockPos;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.resources.ResourceLocation;
import org.junit.After;
import org.junit.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static dev.gameplat.common.client.colorcards.audio.CardCue.DRAW;
import static dev.gameplat.common.client.colorcards.audio.CardCue.SHIELD;
import static dev.gameplat.engine.games.colorcards.card.CardColor.*;
import static dev.gameplat.engine.games.colorcards.view.PublicWheel.Stage.*;
import static org.junit.Assert.*;

public class WheelSoundsTest {
    private static final ResourceLocation WORLD = ResourceLocation.tryParse("minecraft:overworld");
    private final Key table = new Key(WORLD, BlockPos.ZERO, UUID.randomUUID(), UUID.randomUUID());
    private final Connection connection = new Connection(PacketFlow.CLIENTBOUND);
    private long sequence;

    private static PublicWheel wheel(Stage stage, int sector, CardColor rolled) {
        return new PublicWheel(7, 8, 3, stage, 0, sector, 8, rolled);
    }

    private static ColorCardsTabletop view(Key key, Phase phase, PublicWheel wheel) {
        boolean hit = wheel.rolled() == RED;
        var bottle = hit ? Optional.<PublicTurn.Bolt>empty() : Optional.of(new PublicTurn.Bolt(8, RED, false));
        int cards = 5 + (wheel.stage() == SPIN ? 0 : Wheel.amount(wheel.sector())) + (hit ? 8 : 0);
        var turn = new PublicTurn(wheel.actingSeat(), false, true, 0, bottle, wheel.durationMillis(), Optional.of(wheel));
        return new ColorCardsTabletop(key.tableId(), key.roundId(), phase,
                new PublicPiles(116 - cards, hit ? 2 : 1, CardKind.WHEEL, -1, NONE, false),
                List.of(new Hand(8, 0, Optional.empty(), 6), new Hand(3, 2, Optional.empty(), cards)),
                Optional.of(turn));
    }

    @After
    public void reset() {
        ClientTabletops.disconnect();
    }

    @Test
    public void pointerWaitsForLandingAndSlowsDownWithTheActualRim() {
        var track = new TableSounds();
        var spin = wheel(SPIN, -1, NONE);
        var clicks = new ArrayList<Integer>();
        for (int ms = 0; ms <= 2000; ms += 50) {
            var sample = spin.withElapsed(ms);
            var sound = track.pointer(sample);
            if (sound.isPresent()) {
                clicks.add(ms);
                assertEquals(new Tone(SHIELD, .22f, 2f), sound.get());
            }
            assertTrue(track.pointer(sample).isEmpty());
        }
        assertEquals(350, clicks.get(0).intValue());
        assertEquals(14, clicks.stream().filter(t -> t <= 1000).count());
        assertEquals(8, clicks.stream().filter(t -> t > 1000 && t <= 1500).count());
        assertEquals(2, clicks.stream().filter(t -> t > 1500).count());
        assertTrue(track.pointer(spin.withElapsed(1600)).isEmpty());
        assertTrue(track.pointer(spin.withElapsed(2000)).isEmpty());
        assertTrue(track.pointer(wheel(DEAL, 0, NONE)).isEmpty());
        assertTrue(track.pointer(spin).isEmpty());
        var next = new PublicWheel(9, 8, 3, SPIN, 900, -1, 0, NONE);
        assertTrue(track.pointer(next).isEmpty());
        assertTrue(track.pointer(next.withElapsed(1550)).isPresent());
        assertTrue(track.pointer(next.withElapsed(1550)).isEmpty());
    }

    private List<Tone> stage(TableSounds track, PublicWheel before, PublicWheel after, PublicAction.Event... events) {
        var playback = new TabletopPlayback();
        playback.receive(view(table, Phase.PLAYING, before), List.of(), 0);
        var update = view(table, Phase.PLAYING, after);
        var batch = List.of(new PublicAction(List.of(events)));
        playback.receive(update, batch, 0);
        var sounds = new ArrayList<Tone>();
        for (int ms = 0; ms < after.durationMillis(); ms += 50) {
            if (ms == 200) playback.receive(update, batch, ms);
            playback.wheelAt(ms).flatMap(track::pointer).ifPresent(sounds::add);
            playback.sample(ms).flatMap(track::poll).ifPresent(sounds::add);
            assertTrue(playback.sample(ms).flatMap(track::poll).isEmpty());
        }
        return sounds;
    }

    @Test
    public void twoDrawsAreSeparateAndEachBatchSoundsOnceEvenAcrossRecycleAndDuplicateUpdates() {
        var track = new TableSounds();
        var spin = wheel(SPIN, -1, NONE);
        var deal = wheel(DEAL, 0, NONE);
        var pass = wheel(PASS, 0, NONE);
        var soda = wheel(SODA, 0, RED);
        var first = new PublicAction.Event[]{new WheelStopped(3, 0), new PublicAction.Drew(3, 2),
                new PublicAction.Recycled(32), new PublicAction.Drew(3, 6)};
        assertEquals(List.of(new Tone(SHIELD, 1f, .72f), new Tone(DRAW)), stage(track, spin, deal, first));
        assertTrue(stage(track, spin, deal, first).isEmpty());
        assertTrue(stage(track, deal, pass, new LightningEffect.Passed(8, 3, true, 8)).isEmpty());
        var hit = new PublicAction.Event[]{new LightningEffect.Checked(3, RED, RED, 8),
                new LightningEffect.Accepted(3, 8), new PublicAction.Drew(3, 1),
                new PublicAction.Recycled(19), new PublicAction.Drew(3, 7)};
        assertEquals(List.of(new Tone(CardCue.SODA), new Tone(DRAW)), stage(track, pass, soda, hit));
        assertTrue(stage(track, pass, soda, hit).isEmpty());
        assertTrue(stage(track, spin, deal, first).isEmpty());
    }

    @Test
    public void zeroHasAResultButNoPaperSoundAndAMissNeverBursts() {
        var track = new TableSounds();
        var spin = wheel(SPIN, -1, NONE);
        assertEquals(List.of(new Tone(SHIELD, .72f, 1.62f)),
                stage(track, spin, wheel(DEAL, 2, NONE), new WheelStopped(3, 2)));
        assertTrue(stage(track, wheel(PASS, 2, NONE), wheel(SODA, 2, BLUE),
                new LightningEffect.Checked(3, RED, BLUE, 8)).isEmpty());
        assertEquals(List.of(new Tone(SHIELD, .72f, 1.25f), new Tone(DRAW)),
                stage(new TableSounds(), spin, wheel(DEAL, 1, NONE),
                        new WheelStopped(3, 1), new PublicAction.Drew(3, 2)));
        assertEquals(List.of(new Tone(SHIELD, .85f, 1f), new Tone(DRAW)),
                stage(new TableSounds(), spin, wheel(DEAL, 3, NONE),
                        new WheelStopped(3, 3), new PublicAction.Drew(3, 4)));
    }

    private void show(Key key, Phase phase, PublicWheel state) {
        ClientTabletops.receive(connection, WORLD,
                new TabletopUpdate(++sequence, key, Optional.of(view(key, phase, state))));
    }

    @Test
    public void spinWithoutActionFramesSkipsPastTicksOnPauseReplacementAndReconnect() {
        ClientTabletops.connect(connection);
        var mix = new TableMix();
        var spin = wheel(SPIN, -1, NONE);
        // 0 取收包时的快照，远未来取段尾，不依赖测试机的运行速度。
        long end = Long.MAX_VALUE / 2;
        show(table, Phase.PLAYING, spin.withElapsed(750));
        assertTrue(mix.sample(WORLD, 0).isEmpty());
        assertTrue(mix.sample(WORLD, end).containsKey(table));
        assertTrue(mix.sample(WORLD, end).isEmpty());
        show(table, Phase.PAUSED, spin.withElapsed(800));
        assertTrue(mix.sample(WORLD, end).isEmpty());
        show(table, Phase.PLAYING, spin.withElapsed(800));
        assertTrue(mix.sample(WORLD, 0).isEmpty());
        assertTrue(mix.sample(WORLD, end).containsKey(table));
        var other = new Key(WORLD, BlockPos.ZERO, UUID.randomUUID(), UUID.randomUUID());
        show(other, Phase.PLAYING, spin.withElapsed(1000));
        assertTrue(mix.sample(WORLD, 0).isEmpty());
        assertEquals(List.of(other), List.copyOf(mix.sample(WORLD, end).keySet()));
        ClientTabletops.disconnect();
        assertTrue(mix.sample(WORLD, end).isEmpty());
        ClientTabletops.connect(connection);
        sequence = 0;
        show(other, Phase.PLAYING, wheel(DEAL, 0, NONE));
        assertTrue(mix.sample(WORLD, 0).isEmpty());
        show(other, Phase.PLAYING, wheel(SODA, 0, RED));
        assertTrue(mix.sample(WORLD, end).isEmpty());
    }
}
