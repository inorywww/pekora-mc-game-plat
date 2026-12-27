package dev.gameplat.common.client.colorcards.tabletop.weather;

import dev.gameplat.common.client.colorcards.tabletop.animation.PlaybackFrame;
import dev.gameplat.common.client.colorcards.tabletop.lightning.StrikePulse;
import dev.gameplat.common.client.colorcards.tabletop.playback.TabletopPlayback;
import dev.gameplat.common.client.colorcards.tabletop.scene.TabletopScene;
import dev.gameplat.common.client.colorcards.tabletop.scene.TabletopScene.LightningPhase;
import dev.gameplat.common.client.colorcards.tabletop.scene.TabletopScene.LightningState;
import dev.gameplat.common.client.colorcards.tabletop.scene.TabletopScene.LightningStrike;
import dev.gameplat.common.client.colorcards.tabletop.scene.TabletopScene.StrikeOutcome;
import dev.gameplat.common.game.colorcards.network.update.TabletopUpdate.Key;
import dev.gameplat.common.game.colorcards.session.WheelSessionFixture;
import dev.gameplat.common.game.colorcards.sync.ColorCardsSync;
import dev.gameplat.common.game.colorcards.view.ColorCardsSnapshot;
import dev.gameplat.common.game.colorcards.view.ColorCardsTabletop;
import dev.gameplat.engine.games.colorcards.Presence;
import dev.gameplat.engine.games.colorcards.view.Settlement;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import org.junit.Test;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static dev.gameplat.common.game.colorcards.session.WheelSessionFixture.*;
import static org.junit.Assert.*;

public class StormSkyTest {
    private static final ResourceLocation WORLD = ResourceLocation.tryParse("minecraft:overworld");

    private static final Key KEY = new Key(WORLD, BlockPos.ZERO, TABLE, ROUND);
    private static final float[] STRENGTH = {.45f, .52f, .60f, .68f, .76f, .83f, .90f};

    @Test
    public void onlyTheBoundSeatMayChangeItsSkyEvenWithTwoPublicTables() throws Exception {
        var game = WheelSessionFixture.start(3, 8, 3, () -> 0, 5, 40);
        var view = ColorCardsSync.project(WORLD, BlockPos.ZERO, game, B);
        var playing = game.tabletop();
        assertTrue(StormSky.matches(view, playing, WORLD, B));
        assertFalse(StormSky.matches(view, playing, WORLD, A));
        assertFalse(StormSky.matches(view, playing, ResourceLocation.tryParse("minecraft:the_end"), B));
        var other = new UUID(22, 2);
        var manager = ColorCardsSync.project(WORLD, BlockPos.ZERO, game, other, true, (a, b) -> true);
        assertFalse(StormSky.matches(manager, playing, WORLD, other));
        var settled = new ColorCardsSnapshot(WORLD, BlockPos.ZERO, TABLE, ROUND, view.seats(),
                view.table(), view.personal(), Optional.of(new Settlement(ROUND, List.of())), 0, Optional.empty());
        assertFalse(StormSky.matches(settled, playing, WORLD, B));
        for (var stale : List.of(
                new ColorCardsTabletop(other, ROUND, playing.phase(), playing.piles(), playing.hands(), playing.turn()),
                new ColorCardsTabletop(TABLE, other, playing.phase(), playing.piles(), playing.hands(), playing.turn()),
                new ColorCardsTabletop(TABLE, ROUND, ColorCardsTabletop.Phase.PAUSED,
                        playing.piles(), playing.hands(), playing.turn()),
                new ColorCardsTabletop(TABLE, ROUND, ColorCardsTabletop.Phase.SETTLED,
                        playing.piles(), playing.hands(), Optional.empty()))) {
            assertFalse(StormSky.matches(view, stale, WORLD, B));
        }
        for (var presence : List.of(Presence.AWAY, Presence.OFFLINE)) {
            game.updatePresence(B, presence);
            var away = ColorCardsSync.project(WORLD, BlockPos.ZERO, game, B);
            assertFalse(StormSky.matches(away, playing, WORLD, B));
        }
    }

    private static TabletopPlayback turn(int power, int seed, boolean spin, int stock) throws Exception {
        long[] clock = {0};
        var game = WheelSessionFixture.start(3, power, seed, () -> clock[0], 5, stock);
        var playback = new TabletopPlayback();
        playback.receive(game.tabletop(), List.of(), 0);
        var token = game.view(A).personal().orElseThrow().decision().orElseThrow().token();
        assertTrue(game.play(A, token, List.of(spin ? WHEEL : "red/1/1")).accepted());
        playback.receive(game.tabletop(), game.drainFrame().actions(), 0);
        if (spin) {
            for (int step : List.of(2000, 1000, 1500, 1000)) {
                clock[0] += step;
                assertTrue(game.tick());
                playback.receive(game.tabletop(), game.drainFrame().actions(), clock[0]);
            }
        }
        return playback;
    }

    @Test
    public void aMissNeverLightensTheHeldOrMovingStormAtAnyPowerEvenWhenCapped() throws Exception {
        for (int power = 2; power <= 8; power++) {
            var miss = turn(power, 2, false, 40);
            float last = STRENGTH[power - 2];
            float peak = 0;
            boolean passed = false;
            for (int ms = 0; ms <= 2000; ms += 5) {
                var scene = miss.scene(ms);
                var sky = StormSky.sample(scene);
                if (scene.lightning().orElseThrow().phase() == LightningPhase.PASSING) {
                    assertEquals(STRENGTH[power - 2], sky.intensity(), .0001f);
                    passed = true;
                }
                assertEquals(0, sky.flash(), 0);
                assertEquals(1, sky.visibility(), 0);
                assertTrue(sky.intensity() >= last && sky.intensity() - last < .008f);
                last = sky.intensity();
                peak = Math.max(peak, sky.gather());
            }
            assertTrue(passed && peak > .99f);
            var held = StormSky.sample(miss.scene(60_000));
            assertEquals(Math.min(power + 1, 8), held.power(), 0);
            assertEquals(STRENGTH[Math.min(power - 1, 6)], held.intensity(), .0001f);
            assertEquals(0, held.gather(), 0);
            assertEquals(held, StormSky.sample(miss.scene(600_000)));
        }
    }

    @Test
    public void theSkyClearsAlongsideTheDrawAndDoesNotDelayInput() throws Exception {
        for (boolean wheel : List.of(false, true)) {
            int from = wheel ? 5500 : 0;
            int until = wheel ? 6500 : 2000;
            for (int power = 2; power <= 8; power++) {
                var hit = turn(power, 3, wheel, 40);
                var track = new StormRecovery();
                int strike = -1;
                boolean flashed = false, dealt = false;
                float previous = 1;
                for (int ms = from; ms <= until + 2000; ms += 5) {
                    var scene = hit.scene(ms);
                    long age = hit.sample(ms).map(PlaybackFrame::wallElapsedMillis).orElse(0L);
                    var sky = track.sample(KEY, 13, scene, ms, age);
                    if (scene.lightningStrike().isPresent()) {
                        if (strike < 0) strike = ms - (int) age;
                        assertEquals(power == 8 && !wheel, scene.lightningStrike().get().showpiece());
                        flashed |= sky.flash() > .90f;
                    } else assertEquals(0, sky.flash(), 0);
                    if (scene.flights().stream().anyMatch(f -> f.face().isEmpty())) {
                        assertTrue(strike >= 0 && sky.intensity() > 0);
                        dealt = true;
                    }
                    if (strike < 0) assertEquals(STRENGTH[power - 2], sky.intensity(), .0001f);
                    assertTrue(sky.visibility() <= previous);
                    previous = sky.visibility();
                    if (ms == until) assertTrue(sky.visibility() > 0);
                    if (strike >= 0 && ms - strike >= StormRecovery.DURATION_MS) assertEquals(StormSky.CLEAR, sky);
                }
                assertTrue(flashed && dealt);
            }
        }
    }

    @Test
    public void fullStrikeSharesTheDealWithoutStartingAnotherFlashClockOrDelayingAnyCard() throws Exception {
        for (boolean spin : List.of(false, true)) {
            for (boolean recycle : List.of(false, true)) {
                int start = spin ? 5500 : 0;
                int end = spin ? 6500 : 2000;
                var track = turn(8, 3, spin, recycle ? (spin ? 10 : 2) : 40);
                int strikeStart = -1, contact = -1, firstFlight = -1, firstReveal = -1;
                boolean overlapsFlight = false, overlapsRecycle = false;
                float previous = -1;
                var recovery = new StormRecovery();
                for (int ms = start; ms < end; ms++) {
                    var scene = track.scene(ms);
                    if (firstReveal < 0 && scene.lightningCheck().filter(TabletopScene.LightningCheck::hit).isPresent()) {
                        firstReveal = ms;
                    }
                    if (firstFlight < 0 && !scene.flights().isEmpty() && firstReveal >= 0) firstFlight = ms;
                    var hit = scene.lightningStrike().orElse(null);
                    if (hit == null) continue;
                    if (strikeStart < 0) strikeStart = ms;
                    assertTrue(hit.progress() >= previous);
                    previous = hit.progress();
                    assertEquals(ms - strikeStart, hit.ageMillis());
                    if (contact < 0 && StrikePulse.sample(8, hit.progress()).reach() == 1) contact = ms;
                    if (!scene.flights().isEmpty() || scene.recycleStack().isPresent()) {
                        assertTrue(hit.afterglow() && hit.progress() >= .4f);
                        overlapsFlight |= !scene.flights().isEmpty();
                        overlapsRecycle |= scene.recycleStack().isPresent();
                    }
                    var frame = track.sample(ms).orElseThrow();
                    var sky = recovery.sample(KEY, 13, scene, ms, frame.wallElapsedMillis());
                    assertEquals(1 - StormSky.ease((ms - strikeStart) / 1750f), sky.visibility(), .0001f);
                }
                assertTrue(firstReveal > start && strikeStart > firstReveal);
                assertTrue(contact > strikeStart && firstFlight > contact);
                assertTrue(overlapsFlight);
                assertEquals(recycle, overlapsRecycle);
                assertTrue(previous > .99f);
                assertTrue(track.scene(end).lightningStrike().isEmpty());
                assertTrue(track.scene(end).flights().isEmpty());
                if (!recycle) {
                    assertEquals(spin ? 700 : 800, end - strikeStart);
                    assertEquals(spin ? 105 : 120, contact - strikeStart);
                    assertEquals(spin ? 280 : 320, firstFlight - strikeStart);
                }
            }
        }
    }

    private static TabletopScene scene(LightningState cloud, LightningStrike strike) {
        return new TabletopScene(null, List.of(), List.of(), Optional.empty(), Optional.empty(), Optional.empty(),
                Optional.empty(), Optional.empty(), Optional.empty(), Optional.empty(), Optional.empty(), Optional.empty(),
                Optional.empty(), Optional.empty(), Optional.ofNullable(cloud), Optional.empty(),
                Optional.ofNullable(strike), Optional.empty(), Optional.empty(), Optional.empty(), null);
    }

    @Test
    public void theCastFadesInAndAnyNewCastImmediatelyReplacesThePreviousStrike() {
        var track = new StormRecovery();
        var old = scene(null, new LightningStrike(3, StrikeOutcome.HAND_STRIKE, 8, 8, .22f, true));
        assertTrue(track.sample(KEY, 13, old, 50, 40).flash() > .9);
        float last = 0;
        for (int i = 0; i <= 100; i++) {
            var cast = scene(new LightningState(LightningPhase.PASSING, 3, 0, true, 2, false, i / 100f, true), null);
            var sky = track.sample(KEY, 13, cast, 500 + i, 0);
            assertTrue(sky.intensity() >= last);
            assertEquals(0, sky.flash(), 0);
            last = sky.intensity();
        }
        assertEquals(.45f, last, .0001f);
        assertEquals(StormSky.CLEAR, track.sample(KEY, 13, scene(null, null), 601, 0));
    }

    @Test
    public void aLateSampleCannotExtendTheFadeOrCarryItAcrossSeatsTablesRoundsOrDisconnects() {
        var impact = scene(null, new LightningStrike(0, StrikeOutcome.SHIELD_BLOCKED, 6, 0, .22f, false));
        var empty = scene(null, null);
        var track = new StormRecovery();
        assertEquals(0, track.sample(KEY, 13, impact, 250, 250).flash(), 0);
        assertEquals(track.sample(KEY, 13, impact, 300, 300).visibility(),
                track.sample(KEY, 13, empty, 300, 0).visibility(), 0);
        assertTrue(track.sample(KEY, 13, empty, 1650, 0).visibility() > 0);
        assertEquals(StormSky.CLEAR, track.sample(KEY, 13, empty, 1750, 0));
        var other = new UUID(123, 987);
        for (var changed : List.of(new Key(WORLD, BlockPos.ZERO, TABLE, other),
                new Key(WORLD, BlockPos.ZERO, other, ROUND), new Key(WORLD, BlockPos.ZERO.above(), TABLE, ROUND))) {
            track.sample(KEY, 13, impact, 100, 70);
            assertEquals(StormSky.CLEAR, track.sample(changed, 13, empty, 101, 0));
            assertEquals(StormSky.CLEAR, track.sample(KEY, 13, empty, 102, 0));
        }
        track.sample(KEY, 13, impact, 100, 70);
        assertEquals(StormSky.CLEAR, track.sample(KEY, 42, empty, 101, 0));
        track.sample(KEY, 13, impact, 100, 70);
        track.clear();
        assertEquals(StormSky.CLEAR, track.sample(KEY, 13, empty, 101, 0));
    }

    @Test
    public void chargeClockMatchesFrameForFrameWithOrWithoutAHitEvenAcrossARecycle() throws Exception {
        for (boolean spin : List.of(false, true)) {
            int start = spin ? 5500 : 0;
            var hit = turn(8, 3, spin, 40);
            var recycled = turn(8, 3, spin, spin ? 10 : 2);
            var miss = turn(8, 2, spin, 40);
            // 此牌例出牌后还剩一张，会穿插报单。直接以首个公开结果帧为对照终点。
            int reveal = -1;
            for (int dt = 0; dt < (spin ? 1000 : 2000); dt++) {
                var expected = miss.scene(start + dt);
                if (expected.lightningCheck().filter(c -> c.progress() >= TabletopScene.LightningCheck.REVEAL).isPresent()) {
                    reveal = dt;
                    break;
                }
                for (var track : List.of(hit, recycled)) {
                    var scene = track.scene(start + dt);
                    assertEquals(expected.lightning(), scene.lightning());
                    assertEquals(expected.lightningCheck(), scene.lightningCheck());
                    assertEquals(StormSky.sample(expected), StormSky.sample(scene));
                    assertTrue(scene.lightningStrike().isEmpty());
                }
            }
            assertTrue(reveal > 0);
            if (spin) assertEquals(150, reveal);
            assertTrue(hit.scene(start + reveal).lightningCheck().orElseThrow().hit());
            assertTrue(recycled.scene(start + reveal).lightningCheck().orElseThrow().hit());
            assertFalse(miss.scene(start + reveal).lightningCheck().orElseThrow().hit());
        }
    }
}
