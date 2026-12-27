package dev.gameplat.common.client.colorcards.tabletop.lightning;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.gameplat.common.client.colorcards.tabletop.layout.TabletopLayout;
import dev.gameplat.common.client.colorcards.tabletop.scene.TabletopScene.LightningStrike;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.junit.Test;

import java.util.ArrayList;
import java.util.List;

import static dev.gameplat.common.client.colorcards.tabletop.scene.TabletopScene.StrikeOutcome.*;
import static org.junit.Assert.*;

public class StrikeModelTest {
    private static final TabletopLayout TABLE = TabletopLayout.forFacing(Direction.NORTH);

    @Test
    public void continuousWhiteCoreGrowsWithPowerAndForksStartAtFive() {
        double previous = 0;
        for (int power = 2; power <= 8; power++) {
            var out = draw(hit(power, .22f, power == 8), 0, new Quaternionf(), true);
            assertEquals(48 * 4, out.core.size());
            assertEquals(power < 5 ? 0 : power < 8 ? 2 : 3, out.forks / 4);
            assertEquals(Math.max(0, power - 5), out.twigStarts / 4);
            assertTrue(out.softEdge && !out.violet);
            var core = out.core;
            double width = core.get(0).distanceTo(core.get(3));
            assertTrue(width > previous && width < .029);
            if (power == 8) {
                double ratio = width / (2 * .0069 * 1.08);
                assertTrue(ratio >= 1.6 && ratio <= 2);
            }
            previous = width;
            for (int i = 4; i < core.size(); i += 4) {
                // 两条边逐段相接，不用方形补片掩盖拐角。
                assertEquals(core.get(i - 3), core.get(i));
                assertEquals(core.get(i - 2), core.get(i + 3));
            }
        }
    }

    @Test
    public void wheelEightSoftensTheReflectionAndShieldStopsAboveTheHand() {
        var camera = new Quaternionf().rotateY(.52f).rotateX(.47f);
        var full = draw(hit(8, .22f, true), 0, camera, true);
        var afterWheel = draw(hit(8, .22f, false), 0, camera, true);
        assertEquals(full.core, afterWheel.core);
        assertEquals(full.forks, afterWheel.forks);
        assertTrue(full.reflected > afterWheel.reflected && afterWheel.reflected > 0);
        assertEquals(0, full.firstRim + full.secondRim + afterWheel.firstRim + afterWheel.secondRim);
        assertFalse(full.corners || afterWheel.corners);

        var shield = new LightningStrike(0, SHIELD_BLOCKED, 8, 0, .35f, false);
        var blocked = draw(shield, 0, camera, true);
        assertEquals(0, blocked.forks + blocked.secondRim);
        assertFalse(blocked.corners);
        assertTrue(blocked.bottom > TABLE.hand(0).base().y + .35);
    }

    @Test
    public void tipStaysOnTheLiftedTargetAndEvenTheOuterGlowClearsTheCloth() {
        for (int pitch : new int[]{-15, 0, 24, 48, 85}) {
            for (int yaw = 0; yaw < 360; yaw += 45) {
                var camera = new Quaternionf().rotationYXZ((float) Math.toRadians(yaw),
                        (float) Math.toRadians(pitch), 0);
                for (double lift : new double[]{0, .46}) {
                    var strike = hit(8, .22f, true);
                    var out = draw(strike, lift, camera, true);
                    int size = out.core.size();
                    var tip = out.core.get(size - 3).lerp(out.core.get(size - 2), .5);
                    assertTrue(tip.distanceTo(LightningModel.strikeTarget(TABLE, strike).add(0, lift, 0)) < .00001);
                    assertTrue(out.bottom > TABLE.hand(0).base().y);
                }
            }
        }
    }

    @Test
    public void onlyLightLingersOnTheClothAfterTheLastPulse() {
        var camera = new Quaternionf();
        var main = draw(hit(8, .21f, true), 0, camera, true);
        var tail = draw(hit(8, .87f, true), 0, camera, true);
        assertTrue(main.sparks.isEmpty() && tail.sparks.isEmpty());
        assertTrue(tail.reflected > 0 && tail.reflected < main.reflected);
        assertTrue(tail.core.isEmpty());
    }

    @Test
    public void distantStrikeRetainsCoreAndImpactThenFadesCompletely() {
        var camera = new Quaternionf();
        var full = draw(hit(8, .28f, true), 0, camera, true);
        var far = draw(hit(8, .28f, true), 0, camera, false);
        assertEquals(full.core, far.core);
        assertEquals(full.secondRim, far.secondRim);
        assertTrue(far.vertices < full.vertices);
        assertTrue(draw(hit(8, .81f, true), 0, camera, true).core.isEmpty());
        assertEquals(0, draw(hit(8, 1, true), 0, camera, true).vertices);
    }

    @Test
    public void leaderExtendsBeforeImpactThenOnlyTheChannelBrightensAgain() {
        var camera = new Quaternionf();
        var start = draw(hit(8, .035f, true), 0, camera, true);
        var extending = draw(hit(8, .075f, true), 0, camera, true);
        assertTrue(start.leader > 0 && extending.leader > start.leader && extending.tipY < start.tipY);
        assertEquals(0, extending.core.size() + extending.firstRim + extending.secondRim);
        assertEquals(0, start.forks);
        assertEquals(2 * 4, extending.forks);
        assertEquals(0, extending.reflected);
        assertFalse(extending.corners);
        for (double t : new double[]{.22, .45, .63}) {
            var bright = draw(hit(8, (float) t, false), 0, camera, true);
            assertEquals(48 * 4, bright.core.size());
            assertEquals(0, bright.firstRim);
            assertTrue(bright.reflected > 0);
            assertEquals(0, bright.secondRim);
        }
        var after = draw(hit(8, .84f, true), 0, camera, true);
        assertTrue(after.core.isEmpty() && after.reflected > 0);
    }

    @Test
    public void numberOfPulsesDependsOnPowerButNotOnSamplingOrder() {
        for (int power = 2; power <= 8; power++) {
            int peaks = 0;
            boolean bright = false;
            double previous = 0;
            for (int index = 0; index <= 400; index++) {
                double t = index / 400.0;
                var pulse = StrikePulse.sample(power, t);
                assertEquals(pulse, StrikePulse.sample(power, t));
                assertTrue(pulse.reach() >= previous && pulse.reach() <= 1);
                assertTrue(pulse.light() >= 0 && pulse.light() <= 1);
                assertTrue(pulse.impact() >= 0 && pulse.impact() <= 1);
                if (pulse.reach() < 1) assertEquals(0, pulse.light() + pulse.impact(), 0);
                if (pulse.light() > .45 && !bright) peaks++;
                bright = pulse.light() > .45;
                previous = pulse.reach();
            }
            assertEquals(power < 5 ? 1 : power < 8 ? 2 : 3, peaks);
            assertEquals(0, StrikePulse.sample(power, 1).light(), 0);
            assertEquals(1, StrikePulse.sample(power, 1).impact(), 0);
        }
    }

    private LightningStrike hit(int power, float progress, boolean showpiece) {
        return new LightningStrike(0, HAND_STRIKE, power, power, progress, showpiece);
    }

    private Probe draw(LightningStrike strike, double lift, Quaternionf camera, boolean decorate) {
        var out = new Probe();
        var mesh = new StormMesh(new PoseStack().last(), out, camera, 0);
        var frame = StormFrame.sample(TABLE, null, null, strike, false, 500);
        StrikeModel.draw(mesh, frame, strike, LightningModel.strikeTarget(TABLE, strike).add(0, lift, 0),
                decorate, () -> mesh);
        assertEquals(0, out.vertices % 4);
        return out;
    }

    private static final class Probe implements VertexConsumer {
        final List<Vec3> core = new ArrayList<>();
        final List<Vec3> sparks = new ArrayList<>();
        Vec3 current;
        int vertices, forks, twigStarts, secondRim, leader, firstRim, reflected;
        double tipY = 100;
        boolean corners, softEdge, violet;
        double bottom = 10;

        @Override public VertexConsumer vertex(double x, double y, double z) {
            current = new Vec3(x, y, z);
            bottom = Math.min(bottom, y);
            vertices++;
            return this;
        }

        @Override public VertexConsumer color(int r, int g, int b, int a) {
            int rgb = (r << 16) | (g << 8) | b;
            if (rgb == 0xFCFDFF) core.add(current);
            if (rgb == 0xC8DCF4) {
                leader++;
                tipY = Math.min(current.y, tipY);
            }
            if (rgb == 0xDAFAFF) firstRim++;
            if (rgb == 0xFAFCFF) reflected = Math.max(reflected, a);
            if (rgb == 0xFFFEF4) sparks.add(current);
            if (rgb == 0xF3F7FF) forks++;
            if (rgb == 0xD9E7FA) twigStarts++;
            if (rgb == 0xCCCAFF) secondRim++;
            corners |= rgb == 0xAD4139;
            softEdge |= rgb == 0xD3DFFF && a > 0;
            violet |= rgb == 0x3B66FC && a > 0;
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
