package dev.gameplat.common.client.colorcards.tabletop.weather;

import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.server.packs.PathPackResources;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceProvider;
import org.joml.Matrix4f;
import org.junit.Test;

import java.io.ByteArrayInputStream;
import java.nio.file.Path;
import java.util.Optional;
import java.util.function.Consumer;

import static org.junit.Assert.*;

public class StormDomeTest {
    private static final Matrix4f POSE = new Matrix4f();

    private static StormView view(float power, float flash, long time) {
        return new StormView(StormSky.of(power, .7f, flash, 1), 1, 0, time);
    }

    @Test
    public void skyAndWeatherUseTheSameCameraRotationExactlyOnce() {
        for (int yaw = -180; yaw <= 180; yaw += 15) {
            var view = new Matrix4f().rotateX(.23f).rotateY((float) Math.toRadians(yaw));
            var sky = StormDome.transform(view, false);
            var weather = new Matrix4f(view).mul(StormDome.transform(view, true));
            assertTrue(view.equals(sky, .00001f));
            assertTrue(sky.equals(weather, .00001f));
        }
    }

    @Test
    public void cloudLayerFollowsTheVanillaCeilingAndLeavesGroundAtFullDistance() {
        var projection = new SkyLayers.Projection(26.5, 128);
        assertEquals(128, projection.scale(-.5) * 19, 1e-5);
        assertEquals(128, projection.scale(0) * 19, 1e-5);
        for (int y = 1; y <= 19; ++y) {
            double scale = projection.scale(y);
            assertEquals(Math.min(y * 128.0 / 19, 26.5), y * scale, 1e-5);
            assertEquals(1, SkyLayers.Projection.SKY.scale(y), 1e-5);
        }
    }

    @Test
    public void changingPowerNeverShiftsOrResetsTheSky() {
        for (boolean near : new boolean[]{false, true}) {
            var low = sample(true, out -> SkyLayers.banks(out, POSE, view(2, 0, 9317), near, SkyLayers.Projection.SKY));
            var high = sample(true, out -> SkyLayers.banks(out, POSE, view(8, 1, 9317), near, SkyLayers.Projection.SKY));
            assertEquals(low, high);
            var next = sample(true, out -> SkyLayers.banks(out, POSE, view(6, 0, 9333), near, SkyLayers.Projection.SKY));
            assertTrue(next.startU > high.startU && next.startU - high.startU < .00011f);
            long wrap = near ? 165000 : 360000;
            var before = sample(true, out -> SkyLayers.banks(out, POSE, view(8, 0, wrap - 1), near, SkyLayers.Projection.SKY));
            var after = sample(true, out -> SkyLayers.banks(out, POSE, view(8, 0, wrap), near, SkyLayers.Projection.SKY));
            assertEquals(before.startU, after.startU + 1, .00001f);
        }
    }

    @Test
    public void farAndNearCloudsHaveIndependentSpeedsAndClosedSeams() {
        var v = view(6, 0, 21000);
        var far = sample(true, out -> SkyLayers.banks(out, POSE, v, false, SkyLayers.Projection.SKY));
        var near = sample(true, out -> SkyLayers.banks(out, POSE, v, true, SkyLayers.Projection.SKY));
        assertTrue(near.startU > far.startU);
        for (var layer : new Sample[]{near, far}) {
            assertEquals(1, layer.endU - layer.startU, .0001f);
            assertEquals(layer.lowU, layer.startU, 0);
            assertEquals(layer.highU, layer.endU, 0);
        }
    }

    @Test
    public void nightAndRainKeepFogBrighterThanTheUpperSkyAndNeverHideTheTable() {
        for (float light : new float[] {.2f, 1}) {
            for (float rain : new float[] {0, 1}) {
                var v = new StormView(StormSky.of(8, 1, 0, 1), light, rain, 25000);
                var base = sample(false, out -> StormDome.backdrop(out, POSE, v, true));
                assertEquals((13 + 28 * 4) * 4, base.count);
                assertTrue(base.horizon > base.zenith);
            }
        }
    }

    @Test
    public void backgroundLightChangesGraduallyEvenAtMaximumPower() {
        double last = view(8, 0, 0).sheetLight();
        for (int time = 16; time < 66000; time += 16) {
            var sample = view(8, 0, time);
            assertTrue(sample.sheetLight() >= 0 && sample.sheetLight() <= .045);
            assertEquals(0, view(3, 0, time).sheetLight(), 0);
            assertTrue(Math.abs(sample.sheetLight() - last) < .01);
            assertEquals(sample.sheetLight() + .14, view(8, 1, time).sheetLight(), .0001);
            last = sample.sheetLight();
        }
    }

    @Test
    public void rainAlreadyDrawnUnderTheCloudsRemainsVisibleDuringTheStorm() {
        var ceiling = new SkyLayers.Projection(26.5, 128);
        for (float visibility : new float[]{0, .5f, 1}) {
            var sky = StormSky.of(8, 0, 0, visibility);
            for (float rain : new float[]{0, .5f, 1}) {
                var view = new StormView(sky, .4f, rain, 0);
                assertEquals(visibility, SkyLayers.Projection.SKY.opacity(view), 1e-6);
                assertEquals(visibility * (1 - .38 * rain), ceiling.opacity(view), 1e-6);
            }
        }
    }

    @Test
    public void blueDaylightBlendsOutAsPowerIncreasesAndClearsWithTheStorm() {
        int daylight = maxSkylightAlpha(2, 1);
        assertTrue(daylight > 100 && daylight < 135);
        assertEquals(daylight / 2.0, maxSkylightAlpha(2, .5f), 1);
        assertTrue(maxSkylightAlpha(6, 1) < daylight / 4);
        assertEquals(0, maxSkylightAlpha(8, 1));
        assertEquals(0, maxSkylightAlpha(2, 0));
    }

    private static int maxSkylightAlpha(int power, float visibility) {
        var v = new StormView(StormSky.of(power, 0, 0, visibility), 1, 0, 0);
        var out = new BufferBuilder(32768);
        out.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
        SkyLayers.skylight(out, POSE, v, SkyLayers.Projection.SKY);
        var mesh = out.end();
        try {
            int high = 0;
            var vertices = mesh.vertexBuffer();
            for (int i = 0; i < mesh.drawState().vertexCount(); i++) {
                int offset = i * DefaultVertexFormat.POSITION_COLOR.getVertexSize();
                int alpha = vertices.get(offset + 15) & 255;
                high = Math.max(high, alpha);
                if (vertices.getFloat(offset + 4) < -3) assertEquals(0, alpha);
            }
            return high;
        } finally {
            mesh.release();
        }
    }

    @Test
    public void resourceReloadDropsOnlyTheInvalidLayers() {
        var pack = new PathPackResources("test", Path.of("src/main/resources"), true);
        ResourceProvider all = id -> Optional.of(new Resource(pack, () ->
                getClass().getResourceAsStream("/assets/" + id.getNamespace() + "/" + id.getPath())));
        var art = StormTextures.load(all);
        assertTrue(art.banks().isPresent() && art.scud().isPresent() && art.billow().isPresent());
        var noBillow = StormTextures.load(id -> id.equals(art.billow().get()) ? Optional.empty() : all.getResource(id));
        assertTrue(noBillow.billow().isEmpty());
        assertEquals(art.banks(), noBillow.banks());
        assertEquals(art.scud(), noBillow.scud());
        var partial = StormTextures.load(id -> id.equals(art.banks().get()) ? Optional.of(new Resource(pack,
                        () -> new ByteArrayInputStream(new byte[]{1, 2}))) : all.getResource(id));
        assertTrue(partial.banks().isEmpty());
        assertTrue(StormTextures.load(id -> Optional.empty()).scud().isEmpty());
        assertEquals(art.scud(), partial.scud());
        assertEquals(art, StormTextures.load(all));
    }

    private record Sample(int count, int horizon, int zenith, float startU, float endU, float lowU, float highU) {}

    private static Sample sample(boolean textured, Consumer<BufferBuilder> emit) {
        var out = new BufferBuilder(16384);
        var format = textured ? DefaultVertexFormat.POSITION_TEX_COLOR : DefaultVertexFormat.POSITION_COLOR;
        out.begin(VertexFormat.Mode.QUADS, format);
        emit.accept(out);
        var mesh = out.end();
        try {
            int count = mesh.drawState().vertexCount();
            var data = mesh.vertexBuffer();
            int stride = format.getVertexSize();
            float low = 1, high = 0;
            for (int i = 0; i < count; i++) {
                int offset = i * stride;
                for (int j = 0; j < 3; j++) assertTrue(Math.abs(data.getFloat(offset + j * 4)) < 32);
                if (textured) {
                    float u = data.getFloat(offset + 12);
                    low = Math.min(u, low);
                    high = Math.max(u, high);
                }
            }
            int horizon = 0, zenith = 0;
            if (!textured && count == (13 + 28 * 4) * 4) {
                horizon = data.get(2 * stride + 14) & 255;
                zenith = data.get(12 * 4 * stride + 14) & 255;
                for (int i = 0; i < count; i++) {
                    int alpha = data.get(i * stride + 15) & 255;
                    assertTrue(alpha > 0 && alpha < 255);
                }
            }
            return new Sample(count, horizon, zenith, textured ? data.getFloat(12) : 0,
                    textured ? data.getFloat((count - 2) * stride + 12) : 0, low, high);
        } finally {
            mesh.release();
        }
    }
}
