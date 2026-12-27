package dev.gameplat.common.client.colorcards.tabletop.weather;

import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexFormat;
import dev.gameplat.common.client.colorcards.tabletop.scene.TabletopScene.LightningCheck;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.junit.Test;

import java.util.LinkedHashSet;
import java.util.SplittableRandom;
import java.util.UUID;

import static org.junit.Assert.*;

public class CloudFlickerTest {
    private final UUID round = new UUID(317, 48);

    @Test
    public void cloudCoverAndBrightnessSeparateAllThreeStagesAndInterpolateSmoothly() {
        for (boolean near : new boolean[]{false, true}) {
            double previous = 0, light = 1;
            for (int i = 0; i <= 600; i++) {
                float level = i / 600f;
                var alpha = SkyLayers.coverage(level, near);
                var shade = SkyLayers.brightness(level, near);
                assertTrue(alpha >= previous && alpha <= 1);
                assertTrue(light >= shade && shade < 1 && shade >= .50);
                if (i > 0) assertTrue(alpha - previous < .004 && light - shade < .004);
                previous = alpha;
                light = shade;
            }
            assertTrue(SkyLayers.brightness(0, near) - SkyLayers.brightness(2f / 3, near) > .11);
            assertTrue(SkyLayers.brightness(2f / 3, near) - SkyLayers.brightness(1, near) > .11);
        }
    }

    @Test
    public void stagesControlTheLengthAndBranchCountWithoutFollowingTheCamera() {
        for (int p = 2; p <= 8; p++) {
            var cloud = new CloudFlicker();
            assertTrue(cloud.sample(round, 0, p, 1.25, .25f).isEmpty());
            var pulses = cloud.sample(round, 115, p, 2.75, .37f);
            if (p < 4) {
                assertTrue(pulses.isEmpty());
                continue;
            }
            var pulse = pulses.get(0);
            assertTrue(pulse.energy() > 0 && pulse.energy() <= 1);
            assertEquals(Math.max(1, p - 5), pulse.branches());
            double offset = Math.abs(pulse.yaw() - 1.25);
            assertTrue(offset >= .235 && offset <= .315);
            assertTrue(pulse.pitch() >= .255 && pulse.pitch() <= .325);
            assertEquals(pulses, cloud.sample(round, 115, p, .2, .37f));
            var peak = cloud.sample(round, 185, p, .2, .39f);
            for (int i = 1; i < peak.size(); i++) {
                assertTrue(peak.get(i).length() < pulse.length());
                assertTrue(peak.get(i).energy() < pulse.energy());
            }
            if (peak.size() > 1) assertNotEquals(pulse.yaw(), peak.get(1).yaw(), .1);
            assertTrue(cloud.sample(new UUID(1, 2), 620, p, 1, -1).isEmpty());
        }
    }

    @Test
    public void briefIrregularBurstsKeepTheirIntervalsAndNeverRetriggerOnPass() {
        var rng = new SplittableRandom(1357);
        int[] min = {4000, 4000, 2500, 2500, 1500, 1100, 800};
        int[] max = {6000, 6000, 4000, 4000, 2400, 1900, 1500};
        int[] minCount = {1, 1, 1, 1, 3, 3, 4};
        int[] maxCount = {1, 1, 2, 2, 3, 4, 6};
        for (int i = 0; i < min.length; ++i) {
            int p = i + 2;
            var track = new CloudFlicker();
            long first = -1, last = -1;
            var seeds = new LinkedHashSet<Double>();
            for (long now = 0; now < 120000; now++) {
                int delay = CloudFlicker.delay(rng, p);
                assertTrue(delay >= min[i] && delay <= max[i]);
                for (var pulse : track.sample(round, now, p, 0, (now % 1900) / 1900f)) {
                    if (seeds.contains(pulse.seed())) continue;
                    if (first < 0 || now - first >= min[i]) {
                        if (first >= 0) {
                            assertTrue(now - first <= max[i] + 1);
                            assertTrue(seeds.size() >= minCount[i] && seeds.size() <= maxCount[i]);
                            // 次弧与主弧亮度不同，达到可见阈值约有 1～2 毫秒偏差。
                            if (p == 8) assertTrue(last - first >= 448 && last - first <= 702);
                        }
                        first = now;
                        seeds.clear();
                    }
                    if (p < 4) {
                        assertEquals(0, pulse.branches());
                        assertTrue(pulse.energy() < .31f);
                    } else assertTrue(pulse.branches() > 0);
                    last = now;
                    seeds.add(pulse.seed());
                }
            }
            assertTrue(first > 100000);
        }
        for (boolean echo : new boolean[]{false, true}) {
            assertEquals(0, CloudFlicker.envelope(0, echo), 0);
            assertEquals(0, CloudFlicker.envelope(500, echo), 0);
            for (int t = 1; t < 501; t++) {
                assertTrue(Math.abs(CloudFlicker.envelope(t, echo) - CloudFlicker.envelope(t - 1, echo)) < .02);
            }
        }
    }

    @Test
    public void gatheringOnlyUsesTheIncomingPowerAndNeverSignalsTheRoll() {
        for (var target : new Vec3[]{new Vec3(-.3, 2.6, 5), new Vec3(.01, 2.6, -.02)}) {
            for (float t : new float[]{.25f, .5f, .75f}) {
                var hit = gather(new LightningCheck(3, 7, true, t, 7), target);
                var miss = gather(new LightningCheck(3, 8, false, t, 7), target);
                assertArrayEquals(hit, miss);
            }
        }
    }

    private static byte[] gather(LightningCheck check, Vec3 target) {
        var out = new BufferBuilder(4096);
        out.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
        SheetLightning.gather(out, new Matrix4f(), SkyLayers.Projection.SKY, check, target);
        var mesh = out.end();
        try {
            assertEquals(2 * 32 * 4, mesh.drawState().vertexCount());
            var vertices = mesh.vertexBuffer();
            byte[] data = new byte[vertices.remaining()];
            vertices.get(data);
            return data;
        } finally {
            mesh.release();
        }
    }

    @Test
    public void flashesStayInSkyAboveTheHorizonAndNeverReachTheSeat() {
        int previous = 0;
        for (int p = 4; p <= 8; p++) {
            var cloud = new CloudFlicker();
            cloud.sample(round, 0, p, 0, .25f);
            var pulses = cloud.sample(round, 60, p, 0, .39f);
            var out = new BufferBuilder(4096);
            out.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
            for (var pulse : pulses) new SheetLightning(out, new Matrix4f(), new SkyLayers.Projection(26.5, 128), pulse).draw();
            var mesh = out.end();
            try {
                int size = mesh.drawState().vertexCount();
                assertEquals(0, size % 4);
                assertTrue(size > 128);
                if (p >= 7) assertTrue(size > previous);
                previous = size;
                var vertices = mesh.vertexBuffer();
                for (int i = 0; i < size; i++) {
                    double y = vertices.getFloat(i * 16 + 4);
                    assertTrue(y > 8 && y < 26.51);
                }
            } finally {
                mesh.release();
            }
        }
    }
}
