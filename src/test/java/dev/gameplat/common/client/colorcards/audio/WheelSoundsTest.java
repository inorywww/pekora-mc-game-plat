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
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static dev.gameplat.common.client.colorcards.audio.CardCue.*;
import static dev.gameplat.engine.games.colorcards.card.CardColor.*;
import static dev.gameplat.engine.games.colorcards.view.PublicWheel.Stage.DEAL;
import static dev.gameplat.engine.games.colorcards.view.PublicWheel.Stage.PASS;
import static dev.gameplat.engine.games.colorcards.view.PublicWheel.Stage.SODA;
import static dev.gameplat.engine.games.colorcards.view.PublicWheel.Stage.SPIN;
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
        var bolt = hit ? Optional.<PublicTurn.Bolt>empty() : Optional.of(new PublicTurn.Bolt(8, RED, false));
        int cards = 5 + (wheel.stage().spinning() ? 0 : Wheel.amount(wheel.sector())) + (hit ? 8 : 0);
        var turn = new PublicTurn(wheel.actingSeat(), false, true, 0, bolt, wheel.durationMillis(), Optional.of(wheel));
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
        float previousGain = 0;
        var brake = wheel(Stage.BRAKE, 0, NONE);
        for (int ms = 0; ms <= 3000; ms += 50) {
            var sample = ms <= 2000 ? spin.withElapsed(ms) : brake.withElapsed(ms - 2000);
            var sound = track.pointer(sample);
            if (sound.isPresent()) {
                clicks.add(ms);
                assertEquals(RATCHET, sound.get().sample());
                assertTrue(sound.get().gain() > previousGain);
                previousGain = sound.get().gain();
            }
            assertTrue(track.pointer(sample).isEmpty());
        }
        assertEquals(350, clicks.get(0).intValue());
        assertEquals(24, clicks.stream().filter(t -> t <= 2000).count());
        assertEquals(8, clicks.stream().filter(t -> t > 2000).count());
        assertTrue(clicks.get(31) - clicks.get(30) > clicks.get(25) - clicks.get(24));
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
        for (int ms = 0; ms <= after.durationMillis(); ms += 50) {
            if (ms == 200) playback.receive(update, batch, ms);
            track.landing(ms).ifPresent(sounds::add);
            assertTrue(track.landing(ms).isEmpty());
            playback.wheelAt(ms).flatMap(track::pointer).ifPresent(sounds::add);
            playback.sample(ms).flatMap(track::stop).ifPresent(sounds::add);
            assertTrue(playback.sample(ms).flatMap(track::stop).isEmpty());
            playback.sample(ms).flatMap(track::poll).ifPresent(sounds::add);
            assertTrue(playback.sample(ms).flatMap(track::poll).isEmpty());
        }
        return sounds;
    }

    private static void checkEight(Tone effect, List<Tone> sounds) {
        assertEquals(effect, sounds.get(0));
        var samples = sounds.stream().map(Tone::sample).toList();
        assertEquals(1, Collections.frequency(samples, effect.sample()));
        assertEquals(1, Collections.frequency(samples, DRAW));
        assertEquals(1, Collections.frequency(samples, RECYCLE));
        assertEquals(1, Collections.frequency(samples, CATCH));
        assertEquals(CATCH, samples.get(samples.size() - 1));
        // 压缩阶段的多个拨纸落点可能落在同一个客户端刻，仅响一次。
        int cards = Collections.frequency(samples, CardCue.DEAL);
        assertTrue(cards > 0 && cards <= 7);
        assertEquals(4 + cards, samples.size());
    }

    @Test
    public void twoDrawsAreSeparateAndEachBatchSoundsOnceEvenAcrossRecycleAndDuplicateUpdates() {
        var track = new TableSounds();
        var brake = wheel(Stage.BRAKE, 0, NONE);
        var deal = wheel(DEAL, 0, NONE);
        var pass = wheel(PASS, 0, NONE);
        var storm = wheel(SODA, 0, RED);
        var first = new PublicAction.Event[]{new WheelStopped(3, 0), new PublicAction.Drew(3, 2),
                new PublicAction.Recycled(32), new PublicAction.Drew(3, 6)};
        checkEight(new Tone(LOCK_EIGHT), stage(track, brake, deal, first));
        assertTrue(stage(track, brake, deal, first).isEmpty());
        assertEquals(List.of(new Tone(CLOUD)), stage(track, deal, pass, new LightningEffect.Passed(8, 3, true, 8)));
        var hit = new PublicAction.Event[]{new LightningEffect.Checked(3, RED, RED, 8),
                new LightningEffect.Accepted(3, 8), new PublicAction.Drew(3, 1),
                new PublicAction.Recycled(19), new PublicAction.Drew(3, 7)};
        var second = stage(track, pass, storm, hit);
        assertEquals(new Tone(CHARGE), second.get(0));
        checkEight(new Tone(THUNDER_SHORT), second.subList(1, second.size()));
        assertTrue(stage(track, pass, storm, hit).isEmpty());
        assertTrue(stage(track, brake, deal, first).isEmpty());
    }

    @Test
    public void zeroHasAResultButNoPaperSoundAndAMissNeverBursts() {
        var track = new TableSounds();
        assertEquals(List.of(new Tone(LOCK_ZERO)),
                stage(track, wheel(Stage.BRAKE, 2, NONE), wheel(DEAL, 2, NONE), new WheelStopped(3, 2)));
        assertEquals(List.of(new Tone(CHARGE), new Tone(FIZZLE)), stage(track, wheel(PASS, 2, NONE),
                wheel(SODA, 2, BLUE), new LightningEffect.Checked(3, RED, BLUE, 8)));
        var two = stage(new TableSounds(), wheel(Stage.BRAKE, 1, NONE), wheel(DEAL, 1, NONE),
                new WheelStopped(3, 1), new PublicAction.Drew(3, 2));
        assertEquals(List.of(LOCK_TWO, DRAW, TAP, CATCH), two.stream().map(Tone::sample).toList());
        assertEquals(.25f, two.get(1).gain(), 0);
        var four = stage(new TableSounds(), wheel(Stage.BRAKE, 3, NONE), wheel(DEAL, 3, NONE),
                new WheelStopped(3, 3), new PublicAction.Drew(3, 4));
        assertEquals(List.of(LOCK_FOUR, DRAW, TAP, TAP, TAP, CATCH), four.stream().map(Tone::sample).toList());
    }

    @Test
    public void firstClientTickAfterCompressedLightningAndDrawStillPlaysTheAttack() {
        var track = new TableSounds();
        var playback = new TabletopPlayback();
        playback.receive(view(table, Phase.PLAYING, wheel(PASS, 0, NONE)), List.of(), 0);
        var hit = new PublicAction(List.of(new LightningEffect.Checked(3, RED, RED, 8),
                new LightningEffect.Accepted(3, 8), new PublicAction.Drew(3, 1),
                new PublicAction.Recycled(19), new PublicAction.Drew(3, 7)));
        playback.receive(view(table, Phase.PLAYING, wheel(SODA, 0, RED)), List.of(hit), 0);
        // 判定 300 ms，剩余 1650 ms 压到 700 ms。雷声和首张摸牌各在开始 49 ms 后首次采样。
        assertEquals(THUNDER_SHORT, playback.sample(349).flatMap(track::poll).orElseThrow().sample());
        assertEquals(DRAW, playback.sample(518).flatMap(track::poll).orElseThrow().sample());
    }

    private void show(Key key, Phase phase, PublicWheel state) {
        ClientTabletops.receive(connection, WORLD,
                new TabletopUpdate(++sequence, key, Optional.of(view(key, phase, state))));
    }

    @Test
    public void stoppedAndFirstDrawOrRecycleShareOneTickWithoutReplacingTheAttack() {
        ClientTabletops.connect(connection);
        for (boolean recycle : List.of(false, true)) {
            var key = new Key(WORLD, BlockPos.ZERO, UUID.randomUUID(), UUID.randomUUID());
            show(key, Phase.PLAYING, wheel(Stage.BRAKE, 0, NONE));
            var events = new ArrayList<PublicAction.Event>();
            events.add(new WheelStopped(3, 0));
            if (recycle) events.add(new PublicAction.Recycled(111));
            events.add(new PublicAction.Drew(3, 8));
            var after = view(key, Phase.PLAYING, wheel(DEAL, 0, NONE));
            ClientTabletops.receive(connection, WORLD, new TabletopUpdate(++sequence, key, Optional.of(after),
                    List.of(new PublicAction(events))));
            var arrivals = ClientTabletops.landings(WORLD, key.center()).orElseThrow().forSeat(3, 13);
            long start = arrivals.get(7) - (recycle ? 850 : 600);
            var mix = new TableMix();
            var sounds = mix.sample(WORLD, start);
            assertEquals(new Tone(LOCK_EIGHT), sounds.get(new TableMix.Voice(key, false)));
            var light = sounds.get(new TableMix.Voice(key, true));
            assertEquals(recycle ? RECYCLE : DRAW, light.sample());
            assertEquals(recycle ? .65f : .25f, light.gain(), 0);
            assertTrue(mix.sample(WORLD, start).isEmpty());
            assertTrue(new TableMix().sample(WORLD, start + 165).isEmpty());
        }
    }

    @Test
    public void compressedStrikeKeepsTheDrawOnsetUntilTheFirstCardLands() {
        var playback = new TabletopPlayback();
        playback.receive(view(table, Phase.PLAYING, wheel(PASS, 0, NONE)), List.of(), 0);
        var hit = new PublicAction(List.of(new LightningEffect.Checked(3, RED, RED, 8),
                new LightningEffect.Accepted(3, 8), new PublicAction.Drew(3, 3),
                new PublicAction.Recycled(19), new PublicAction.Drew(3, 5)));
        playback.receive(view(table, Phase.PLAYING, wheel(SODA, 0, RED)), List.of(hit), 0);
        // 30 FPS 客户端相邻两次采样可能相隔约 69 ms。洗牌使后半段加速到两倍以上。
        var track = new TableSounds();
        assertEquals(CHARGE, playback.sample(0).flatMap(track::poll).orElseThrow().sample());
        assertEquals(THUNDER_SHORT, playback.sample(310).flatMap(track::poll).orElseThrow().sample());
        assertTrue(playback.sample(451).flatMap(track::poll).isEmpty());
        var drawing = playback.sample(520).orElseThrow();
        assertEquals(2, drawing.eventIndex());
        assertTrue(drawing.elapsedMillis() >= TableSounds.ONSET_WINDOW_MS);
        assertEquals(65, drawing.wallElapsedMillis());
        assertEquals(DRAW, track.poll(drawing).orElseThrow().sample());
        assertTrue(track.poll(drawing).isEmpty());
        // 跳到首张已落地时只收落牌声，不能补起音。跨洗牌也不再重新起音。
        var landed = playback.sample(560).orElseThrow();
        assertEquals(CardCue.DEAL, new TableSounds().poll(landed).orElseThrow().sample());
        assertEquals(RECYCLE, playback.sample(650).flatMap(track::poll).orElseThrow().sample());
        assertTrue(playback.sample(780).flatMap(track::poll).isEmpty());
    }

    @Test
    public void fullPowerAfterSmallerWheelResultKeepsItsNormalTail() {
        var sounds = stage(new TableSounds(), wheel(PASS, 3, NONE), wheel(SODA, 3, RED),
                new LightningEffect.Checked(3, RED, RED, 8), new LightningEffect.Accepted(3, 8),
                new PublicAction.Drew(3, 8));
        assertEquals(new Tone(CHARGE), sounds.get(0));
        assertEquals(new Tone(THUNDER), sounds.get(1));
        assertEquals(DRAW, sounds.get(2).sample());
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
        assertTrue(mix.sample(WORLD, end).containsKey(new TableMix.Voice(table, false)));
        assertTrue(mix.sample(WORLD, end).isEmpty());
        show(table, Phase.PAUSED, spin.withElapsed(800));
        assertTrue(mix.sample(WORLD, end).isEmpty());
        show(table, Phase.PLAYING, spin.withElapsed(800));
        assertTrue(mix.sample(WORLD, 0).isEmpty());
        assertTrue(mix.sample(WORLD, end).containsKey(new TableMix.Voice(table, false)));
        var other = new Key(WORLD, BlockPos.ZERO, UUID.randomUUID(), UUID.randomUUID());
        show(other, Phase.PLAYING, spin.withElapsed(1000));
        assertTrue(mix.sample(WORLD, 0).isEmpty());
        assertEquals(List.of(new TableMix.Voice(other, false)), List.copyOf(mix.sample(WORLD, end).keySet()));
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
