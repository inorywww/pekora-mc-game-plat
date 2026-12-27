package dev.gameplat.common.client.colorcards.tabletop.lightning;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.gameplat.common.client.colorcards.tabletop.layout.TabletopLayout;
import dev.gameplat.common.client.colorcards.tabletop.scene.TabletopScene.LightningCheck;
import dev.gameplat.common.client.colorcards.tabletop.scene.TabletopScene.LightningPhase;
import dev.gameplat.common.client.colorcards.tabletop.scene.TabletopScene.LightningState;
import dev.gameplat.common.client.colorcards.tabletop.scene.TabletopScene.LightningStrike;
import dev.gameplat.common.client.colorcards.tabletop.scene.TabletopScene.StrikeOutcome;
import net.minecraft.core.Direction;
import org.joml.Quaternionf;
import org.junit.Test;

import static org.junit.Assert.*;

public class CloudModelTest {
    private static final TabletopLayout LAYOUT = TabletopLayout.forFacing(Direction.NORTH);

    @Test
    public void hiddenResultCannotChangeCloudOrStartTheVortex() {
        for (int power = 2; power <= 8; power++) {
            for (float t : new float[]{0, .25f, Math.nextDown(LightningCheck.REVEAL)}) {
                var hit = charging(power, true, t, true);
                var miss = charging(power, false, t, true);
                assertEquals(hit.hash, miss.hash);
                assertFalse(hit.spiral);
            }
            var lit = charging(power, true, .68f, true);
            assertEquals(power - 1, lit.arcs / 4);
            assertEquals(power >= 5, lit.fork);
            assertFalse(lit.spiral);
            assertEquals(0, charging(power, false, .75f, true).arcs);
        }
    }

    @Test
    public void onlyCappedHandStrikesWhirlIncludingAfterTheWheelShowpiece() {
        for (int power = 2; power <= 8; power++) {
            var burst = strike(power, true, false, .32f);
            var afterWheel = strike(power, false, false, .32f);
            assertEquals(power == 8, burst.spiral);
            assertEquals(burst.hash, afterWheel.hash);
            assertFalse(strike(power, false, true, .32f).spiral);
            assertEquals(0, strike(power, false, false, 1).vertices);
        }
        assertNotEquals(strike(8, true, false, .23f).spiralHash, strike(8, true, false, .36f).spiralHash);
    }

    @Test
    public void distantCloudRetainsItsBodyAndArcsWithFewerVertices() {
        var near = charging(8, true, .32f, true);
        var far = charging(8, true, .32f, false);
        assertTrue(far.vertices > 0 && far.vertices < near.vertices / 2);
        assertTrue(far.arcs > 0);
        assertFalse(far.fork);
        assertEquals(near.width(), far.width(), .001);
        assertEquals(4, near.width(), .001);
    }

    @Test
    public void flashLeavesTheCardBeforeTheCloudGathers() {
        assertEquals(0, summon(0).vertices);
        var early = summon(.11f);
        assertTrue(early.flash);
        assertEquals(0, early.arcs);
        var both = summon(.49f);
        assertTrue(both.flash && both.arcs > 0);
        var late = summon(.98f);
        assertFalse(late.flash);
        assertTrue(late.arcs > 0);
    }

    private static Probe summon(float t) {
        var state = new LightningState(LightningPhase.PASSING, 3, 0, true, 2, false, t, true);
        return render(StormFrame.sample(LAYOUT, state, null, null, false, 200), true);
    }

    private static Probe charging(int power, boolean hit, float t, boolean decorate) {
        var state = new LightningState(LightningPhase.HELD, 0, -1, true, power, false, 0, false);
        var check = new LightningCheck(0, hit ? power : Math.min(8, power + 1), hit, t);
        return render(StormFrame.sample(LAYOUT, state, check, null, false, 200), decorate);
    }

    private static Probe strike(int power, boolean showpiece, boolean shield, float t) {
        var strike = new LightningStrike(0, shield ? StrikeOutcome.SHIELD_BLOCKED : StrikeOutcome.HAND_STRIKE,
                power, shield ? 0 : power, t, showpiece);
        return render(StormFrame.sample(LAYOUT, null, null, strike, false, 200), true);
    }

    private static Probe render(StormFrame frame, boolean decorate) {
        var out = new Probe();
        var mesh = new StormMesh(new PoseStack().last(), out, new Quaternionf().rotateX(.32f), 0, 0);
        CloudModel.draw(mesh, frame, LAYOUT.discard().anchor().base(), decorate);
        assertEquals(0, out.vertices % 4);
        return out;
    }

    private static final class Probe implements VertexConsumer {
        double left = 10, right = -10;
        boolean spiral, fork, flash;
        long hash, position, spiralHash;
        int vertices, arcs;

        double width() { return right - left; }

        @Override public VertexConsumer vertex(double x, double y, double z) {
            assertTrue(Math.abs(x - .5) < 5 && Math.abs(z - .5) < 5 && y > .937 && y < 6.5);
            position = 31 * Double.doubleToLongBits(x) + Double.doubleToLongBits(z);
            hash = 31 * hash + position;
            hash = 31 * hash + Double.doubleToLongBits(y);
            left = Math.min(x, left);
            right = Math.max(x, right);
            vertices++;
            return this;
        }
        @Override public VertexConsumer color(int r, int g, int b, int a) {
            int rgb = (r << 16) | (g << 8) | b;
            hash = 31 * hash + ((a << 24) | rgb);
            if (rgb == 0xCAF9FF) {
                spiral = true;
                spiralHash = 31 * spiralHash + position;
            }
            if (rgb == 0xBEDAFF) arcs++;
            fork |= rgb == 0xACAAFF;
            flash |= rgb == 0xFFF0BB;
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
