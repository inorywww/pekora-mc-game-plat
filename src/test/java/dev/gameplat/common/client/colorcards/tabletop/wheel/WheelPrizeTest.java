package dev.gameplat.common.client.colorcards.tabletop.wheel;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.gameplat.common.client.colorcards.tabletop.layout.TabletopLayout;
import dev.gameplat.engine.games.colorcards.card.CardColor;
import dev.gameplat.engine.games.colorcards.rules.Wheel;
import dev.gameplat.engine.games.colorcards.view.PublicWheel;
import net.minecraft.core.Direction;
import org.junit.Test;

import java.util.ArrayList;

import static org.junit.Assert.*;

public class WheelPrizeTest {
    @Test
    public void sweepStaysOutsideTheSectorsAndLightOnlyRunsInwardAfterStopping() {
        var spin = face(-1, 1200);
        assertTrue(spin.has(0xFFFFED));
        for (var p : spin.points) {
            if (p.rgb == 0xFFFFED) assertTrue(p.radius() >= 43);
        }
        for (int ms : new int[]{600, 1500, 1850, 1999, 2000}) {
            var waiting = face(-1, ms);
            assertFalse(waiting.has(0xFFFFEB));
            assertTrue(waiting.has(0xD13831)); // 盘心的苹果。
            for (int value : new int[]{0, 2, 4, 8}) {
                assertFalse(waiting.has(WheelFace.accent(value) & 0xFFFFFF));
            }
        }
        // 选两格同为 +2 的落点，辐条只点亮指针下的那一格。
        for (int sector : new int[]{1, 6}) {
            assertTrue(face(sector, 0).firstLight() > 37);
            assertEquals(27.61, face(sector, 50).firstLight(), .1);
            assertTrue(face(sector, 100).firstLight() < 18);
            assertFalse(face(sector, 120).has(0xFFFFEB));
            assertFalse(face(sector, 0).has(0xD13831));
        }
    }

    @Test
    public void eachResultHasItsOwnFlourishBesideTheRimAndLeavesTheReadingTimeClear() {
        int[] colors = {0x72FFB1, 0x50C7FF, 0xFFA52C, 0xFF5532};
        for (int sector = 0; sector < Wheel.SECTORS; sector++) {
            int amount = Wheel.amount(sector);
            int expected = colors[amount == 8 ? 3 : amount / 2];
            var burst = face(sector, 310);
            var held = face(sector, 620);
            assertTrue(burst.has(expected));
            assertEquals(amount == 0, burst.has(0x79F477));
            assertEquals(amount == 0, held.has(0x10352D));
            for (int color : colors) {
                assertEquals(color == expected, burst.has(color));
                assertFalse(held.has(color));
            }
            for (var p : burst.points) {
                if (p.rgb == expected) {
                    assertTrue(p.radius() > 44);
                    assertTrue(Math.abs(p.x) < 68 && Math.abs(p.y) < 45);
                }
            }
            assertTrue(held.has(WheelFace.accent(amount) & 0xFFFFFF));
        }
    }

    @Test
    public void secondJackpotWaveLagsBehindAndBothWavesStayOnTheTable() {
        assertTrue(wave(0).points.isEmpty());
        var first = wave(.1f);
        assertTrue(first.has(0xFF432D));
        assertFalse(first.has(0xFFBF2C));
        for (float progress : new float[]{.21f, .42f, .85f}) {
            var both = wave(progress);
            assertTrue(both.has(0xFFBF2C));
            assertTrue(both.outerRadius(0xFF432D) > both.outerRadius(0xFFBF2C));
            assertTrue(both.has(0xFFE362));
            for (var p : both.points) {
                assertTrue(Math.hypot(p.x - .5, p.z - .5) < 1.4);
                assertTrue(p.y > 15.0 / 16 && p.y < 1.3);
            }
        }
        assertTrue(wave(1).points.isEmpty());
    }

    private static Probe face(int sector, int ms) {
        var phase = sector < 0 ? PublicWheel.Stage.SPIN : PublicWheel.Stage.DEAL;
        var wheel = new PublicWheel(9, 0, 1, phase, ms, sector, 0, CardColor.NONE);
        var pose = new PoseStack().last();
        var probe = new Probe();
        new WheelFace(pose, pose.normal(), probe, 0, 0).draw(WheelMotion.sample(wheel));
        assertEquals(0, probe.points.size() % 4);
        return probe;
    }

    private static Probe wave(float t) {
        var probe = new Probe();
        WheelWave.draw(t, TabletopLayout.forFacing(Direction.EAST), new PoseStack().last(), probe, 0);
        assertEquals(0, probe.points.size() % 4);
        return probe;
    }

    private record Point(double x, double y, double z, int rgb) {
        double radius() { return Math.hypot(x, y); }
    }

    private static final class Probe implements VertexConsumer {
        final ArrayList<Point> points = new ArrayList<>();
        double x, y, z;

        boolean has(int rgb) {
            return points.stream().anyMatch(p -> p.rgb == rgb);
        }

        double firstLight() {
            return points.stream().filter(p -> p.rgb == 0xFFFFEB && p.y < 0)
                    .mapToDouble(Point::radius).min().orElseThrow();
        }

        double outerRadius(int rgb) {
            return points.stream().filter(p -> p.rgb == rgb)
                    .mapToDouble(p -> Math.hypot(p.x - .5, p.z - .5)).max().orElseThrow();
        }

        @Override public VertexConsumer vertex(double x, double y, double z) {
            this.x = x;
            this.y = y;
            this.z = z;
            return this;
        }
        @Override public VertexConsumer color(int r, int g, int b, int a) {
            points.add(new Point(x, y, z, r << 16 | g << 8 | b));
            return this;
        }
        @Override public VertexConsumer uv(float u, float v) { return this; }
        @Override public VertexConsumer overlayCoords(int u, int v) { return this; }
        @Override public VertexConsumer uv2(int u, int v) { return this; }
        @Override public VertexConsumer normal(float x, float y, float z) { return this; }
        @Override public void endVertex() {}
        @Override public void defaultColor(int r, int g, int b, int a) {}
        @Override public void unsetDefaultColor() {}
    }
}
