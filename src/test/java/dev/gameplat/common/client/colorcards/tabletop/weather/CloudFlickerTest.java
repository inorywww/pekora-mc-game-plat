package dev.gameplat.common.client.colorcards.tabletop.weather;

import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexFormat;
import org.joml.Matrix4f;
import org.junit.Test;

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
            assertEquals(Math.max(0, p - 5), pulse.branches());
            double offset = Math.abs(pulse.yaw() - 1.25);
            assertTrue(offset >= .235 && offset <= .315);
            assertTrue(pulse.pitch() >= .255 && pulse.pitch() <= .325);
            assertEquals(pulses, cloud.sample(round, 115, p, .2, .37f));
            var peak = cloud.sample(round, 185, p, .2, .39f);
            assertEquals(p < 6 ? 1 : p < 8 ? 2 : 3, peak.size());
            for (int i = 1; i < peak.size(); i++) {
                assertNotEquals(pulse.yaw(), peak.get(i).yaw(), .1);
                assertTrue(peak.get(i).length() < pulse.length());
                assertTrue(peak.get(i).energy() < peak.get(0).energy());
            }
            assertTrue(cloud.sample(round, 510, p, .2, .39f).isEmpty());
            assertTrue(cloud.sample(new UUID(1, 2), 620, p, 1, -1).isEmpty());
        }
    }

    @Test
    public void briefIrregularBurstsKeepTheirIntervalsAndNeverRetriggerOnPass() {
        var rng = new SplittableRandom(1357);
        for (int p = 4; p <= 8; ++p) {
            int min = p < 6 ? 5000 : p == 6 ? 2500 : p == 7 ? 2000 : 1200;
            int max = p < 6 ? 8000 : p == 6 ? 4000 : p == 7 ? 3500 : 2600;
            var track = new CloudFlicker();
            long previous = -1;
            boolean lit = false;
            for (long now = 0; now < 120000; now++) {
                int delay = CloudFlicker.delay(rng, p);
                assertTrue(delay >= min && delay <= max);
                var pulse = track.sample(round, now, p, 0, (now % 1900) / 1900f);
                if (!pulse.isEmpty() && !lit) {
                    if (previous >= 0 && now - previous > 500) {
                        assertTrue(now - previous >= min - 1 && now - previous <= max + 1);
                    }
                    if (previous < 0 || now - previous > 500) previous = now;
                }
                lit = !pulse.isEmpty();
            }
            assertTrue(previous > 100000);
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
    public void flashesStayInSkyAboveTheHorizonAndNeverReachTheSeat() {
        int previous = 0;
        for (int p = 4; p <= 8; p++) {
            var cloud = new CloudFlicker();
            cloud.sample(round, 0, p, 0, .25f);
            var pulses = cloud.sample(round, 185, p, 0, .39f);
            var out = new BufferBuilder(4096);
            out.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
            for (var pulse : pulses) new SheetLightning(out, new Matrix4f(), new SkyLayers.Projection(26.5, 128), pulse).draw();
            var mesh = out.end();
            try {
                int size = mesh.drawState().vertexCount();
                assertEquals(0, size % 4);
                if (p >= 6) assertTrue(size > previous);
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
