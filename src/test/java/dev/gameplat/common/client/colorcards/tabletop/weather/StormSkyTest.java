package dev.gameplat.common.client.colorcards.tabletop.weather;

import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexFormat;
import dev.gameplat.common.client.colorcards.tabletop.playback.TabletopPlayback;
import dev.gameplat.common.client.colorcards.tabletop.scene.TabletopScene;
import dev.gameplat.common.game.colorcards.session.WheelSessionFixture;
import dev.gameplat.common.game.colorcards.sync.ColorCardsSync;
import dev.gameplat.common.game.colorcards.view.ColorCardsTabletop;
import dev.gameplat.engine.games.colorcards.Presence;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import org.joml.Matrix4f;
import org.junit.Test;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static dev.gameplat.common.game.colorcards.session.WheelSessionFixture.*;
import static org.junit.Assert.*;

public class StormSkyTest {
    private static final ResourceLocation WORLD = ResourceLocation.tryParse("minecraft:overworld");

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
            for (int step : List.of(2000, 1500, 1000)) {
                clock[0] += step;
                assertTrue(game.tick());
                playback.receive(game.tabletop(), game.drainFrame().actions(), clock[0]);
            }
        }
        return playback;
    }

    @Test
    public void theSameCloudHasTheSameLightAndPowerBeforeRevealAndStrikeFadesByTheDraw() throws Exception {
        float previous = 0;
        for (int power = 2; power <= 8; power++) {
            var hit = turn(power, 3, false, 40);
            var miss = turn(power, 2, false, 40);
            var held = StormSky.sample(miss.scene(0));
            assertTrue(held.intensity() > 0);
            float peak = 0;
            boolean charge = false, strike = false;
            for (int t = 0; t < 2000; t += 5) {
                var scene = hit.scene(t);
                var sky = StormSky.sample(scene);
                assertTrue(sky.intensity() >= 0 && sky.intensity() <= 1);
                if (scene.lightningCheck().filter(c -> c.progress() < TabletopScene.LightningCheck.REVEAL).isPresent()) {
                    charge = true;
                    assertFalse(scene.lightningCheck().get().hit());
                    assertEquals(power, scene.lightningCheck().get().powerAfter());
                    peak = Math.max(peak, sky.intensity());
                }
                if (scene.lightningStrike().isPresent()) {
                    strike = true;
                    assertEquals(power == 8, scene.lightningStrike().get().showpiece());
                }
                if (scene.flights().stream().anyMatch(f -> f.face().isEmpty())) {
                    assertTrue(strike);
                    assertEquals(StormSky.CLEAR, sky);
                }
            }
            assertTrue(charge && strike && peak > previous && peak > held.intensity());
            previous = peak;
            assertEquals(held, StormSky.sample(miss.scene(2000)));
            assertEquals(StormSky.CLEAR, StormSky.sample(hit.scene(2000)));
        }
    }

    @Test
    public void chargeClockMatchesFrameForFrameWithOrWithoutAHitEvenAcrossARecycle() throws Exception {
        for (boolean spin : List.of(false, true)) {
            int start = spin ? 4500 : 0;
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

    @Test
    public void theSkyAndDistantBanksRemainTranslucentAndInsideTheNearRenderDistance() {
        var data = new BufferBuilder(4096);
        data.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
        StormDome.build(data, new Matrix4f(), new StormSky(1, 1));
        var mesh = data.end();
        try {
            var bytes = mesh.vertexBuffer();
            // 三段天色、顶盖和两圈云。雾带亮于顶盖，云下银边必须比云腹更通透。
            int skyFaces = 4 * 3 + 1;
            int stride = DefaultVertexFormat.POSITION_COLOR.getVertexSize();
            assertEquals((skyFaces + 28 * 4) * 4, mesh.drawState().vertexCount());
            assertTrue((bytes.get(2 * stride + 14) & 255) > (bytes.get(12 * 4 * stride + 14) & 255));
            for (int i = 0; i < 28; i++) {
                int lip = (skyFaces + i * 4 + 3) * 4 * stride;
                assertTrue((bytes.get(lip + 15) & 255) < (bytes.get(lip - 4 * stride + 15) & 255));
            }
            for (int i = 0; i < mesh.drawState().vertexCount(); i++) {
                int offset = i * DefaultVertexFormat.POSITION_COLOR.getVertexSize();
                for (int j = 0; j < 3; j++) assertTrue(Math.abs(bytes.getFloat(offset + j * 4)) < 32);
                int alpha = bytes.get(offset + 15) & 255;
                assertTrue(alpha > 0 && alpha < 255);
            }
        } finally {
            mesh.release();
        }
    }
}
