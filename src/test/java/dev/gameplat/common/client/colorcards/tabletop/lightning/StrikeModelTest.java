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
            assertEquals(12 * 4, out.core.size());
            assertEquals(power < 5 ? 0 : power < 8 ? 2 : 4, out.forks / 4);
            assertEquals(Math.max(0, power - 5), out.twigStarts / 4);
            assertTrue(out.blue && out.violet);
            var core = out.core;
            double width = core.get(0).distanceTo(core.get(3));
            assertTrue(width > previous);
            previous = width;
            for (int i = 4; i < core.size(); i += 4) {
                // 两条边逐段相接，不用方形补片掩盖拐角。
                assertEquals(core.get(i - 3), core.get(i));
                assertEquals(core.get(i - 2), core.get(i + 3));
            }
        }
    }

    @Test
    public void wheelEightSuppressesOnlyTheDelayedRimAndShieldStopsAboveTheHand() {
        var camera = new Quaternionf().rotateY(.52f).rotateX(.47f);
        var first = draw(hit(8, .15f, true), 0, camera, true);
        assertEquals(0, first.secondRim);
        var full = draw(hit(8, .35f, true), 0, camera, true);
        var afterWheel = draw(hit(8, .35f, false), 0, camera, true);
        assertEquals(24 * 4, full.secondRim);
        assertEquals(0, afterWheel.secondRim);
        assertEquals(full.core, afterWheel.core);
        assertEquals(full.forks, afterWheel.forks);
        assertTrue(afterWheel.corners);
        assertEquals(24 * 3 * 4, full.vertices - afterWheel.vertices);

        var shield = new LightningStrike(0, SHIELD_BLOCKED, 8, 0, .35f, false);
        var blocked = draw(shield, 0, camera, true);
        assertEquals(0, blocked.secondRim);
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
    public void sparksTowardPowerBadgeSkimTheTableWhileOthersStillRise() {
        var hit = hit(8, .36f, true);
        var target = LightningModel.strikeTarget(TABLE, hit);
        var frame = StormFrame.sample(TABLE, null, null, hit, false, 500);
        var towardBadge = StormFrame.ray(frame.angle() - Math.PI / 2);
        var sparks = draw(hit, 0, new Quaternionf(), true).sparks;
        assertEquals(16 * 4, sparks.size());
        boolean low = false, high = false;
        for (int i = 0; i < sparks.size(); i += 4) {
            var offset = sparks.get(i).lerp(sparks.get(i + 2), .5).subtract(target);
            if (offset.dot(towardBadge) > .70 * offset.horizontalDistance()) {
                assertTrue(offset.y <= .121);
                low = true;
            } else if (offset.y > .25) high = true;
        }
        assertTrue(low && high);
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

    private LightningStrike hit(int power, float progress, boolean showpiece) {
        return new LightningStrike(0, HAND_STRIKE, power, power, progress, showpiece);
    }

    private Probe draw(LightningStrike strike, double lift, Quaternionf camera, boolean decorate) {
        var out = new Probe();
        var mesh = new StormMesh(new PoseStack().last(), out, camera, 0, 0);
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
        int vertices, forks, twigStarts, secondRim;
        boolean corners, blue, violet;
        double bottom = 10;

        @Override public VertexConsumer vertex(double x, double y, double z) {
            current = new Vec3(x, y, z);
            bottom = Math.min(bottom, y);
            vertices++;
            return this;
        }

        @Override public VertexConsumer color(int r, int g, int b, int a) {
            int rgb = (r << 16) | (g << 8) | b;
            if (rgb == 0xFFFFDC) core.add(current);
            if (rgb == 0xFFFEF4) sparks.add(current);
            if (rgb == 0xDBF6FF) forks++;
            if (rgb == 0xCACDFF) twigStarts++;
            if (rgb == 0xCCCAFF) secondRim++;
            corners |= rgb == 0xAD4139;
            blue |= rgb == 0x8BC9FF && a > 0;
            violet |= rgb == 0x6550F9 && a > 0;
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
