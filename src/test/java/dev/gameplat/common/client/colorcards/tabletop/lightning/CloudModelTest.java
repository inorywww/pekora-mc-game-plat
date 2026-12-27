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
    public void hiddenResultCannotChangeCloudOrItsInnerLight() {
        for (int power = 2; power <= 8; power++) {
            for (float t : new float[]{0, .25f, Math.nextDown(LightningCheck.REVEAL)}) {
                var hit = charging(power, true, t, true);
                var miss = charging(power, false, t, true);
                assertEquals(hit.hash, miss.hash);
                assertFalse(hit.spiral);
            }
            assertFalse(charging(power, true, .72f, true).spiral);
        }
    }

    @Test
    public void flashComesFromInsideTheCloudOnlyOnARealHit() {
        for (int power = 2; power <= 8; power++) {
            var burst = strike(power, true, false, .22f);
            var afterWheel = strike(power, false, false, .22f);
            assertFalse(burst.spiral);
            assertEquals(burst.hash, afterWheel.hash);
            assertTrue(burst.bellyLight > strike(power, false, true, .22f).bellyLight);
            assertEquals(0, strike(power, false, false, 1).vertices);
        }
    }

    @Test
    public void distantCloudRetainsItsSizeWithFewerVertices() {
        var near = charging(8, true, .32f, true);
        var far = charging(8, true, .32f, false);
        assertTrue(far.vertices > 0 && far.vertices < near.vertices / 2);
        assertEquals(near.width(), far.width(), .025);
        assertEquals(3.6, near.width(), .025);
        assertTrue(near.vertices < 11500);
        assertTrue(far.vertices < 2700);
    }

    @Test
    public void geometryFallbackScalesAboutTheSameBaseAsTheSoftCloud() {
        var held = new LightningState(LightningPhase.HELD, 0, -1, true, 8, false, 0, false);
        var frame = StormFrame.sample(LAYOUT, held, null, null, false, 0);
        for (double scale : new double[]{.82, 1, 1.14}) {
            var cloud = render(frame, true, scale);
            assertEquals(3.6 * scale, cloud.width(), .001);
            assertEquals(frame.cloud().y, cloud.bottom, .001);
        }
    }

    @Test
    public void cloudFormsAboveTargetWithoutAProjectile() {
        assertEquals(0, summon(0).vertices);
        var early = summon(.11f);
        var mid = summon(.48f);
        var late = summon(.95f);
        assertTrue(early.vertices > 0 && early.width() < mid.width());
        assertTrue(mid.width() < late.width());
        assertTrue(early.bottom > mid.bottom && mid.bottom > late.bottom);
        assertTrue(late.bottom > 3.8);
    }

    @Test
    public void driftKeepsTheCloudInBoundsWithoutLeavingAnElectricTrail() {
        for (boolean clockwise : new boolean[]{false, true}) {
            for (int target = 1; target <= 3; target++) {
                for (int i = 0; i <= 20; i++) {
                    var state = new LightningState(LightningPhase.PASSING, 0, target, clockwise, 8, false, i / 20f, false);
                    var frame = StormFrame.sample(LAYOUT, state, null, null, false, 1600);
                    for (boolean detailed : new boolean[]{false, true}) {
                        var cloud = render(frame, detailed);
                        assertFalse(cloud.trail);
                        assertTrue(cloud.bottom > 3.8);
                    }
                }
            }
        }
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
        return render(frame, decorate, 1);
    }

    private static Probe render(StormFrame frame, boolean decorate, double scale) {
        var out = new Probe();
        var mesh = new StormMesh(new PoseStack().last(), out, new Quaternionf().rotateX(.32f), 0);
        CloudModel.draw(mesh, frame, decorate, scale);
        assertEquals(0, out.vertices % 4);
        return out;
    }

    private static final class Probe implements VertexConsumer {
        double left = 10, right = -10;
        boolean spiral, trail;
        double bottom = 10;
        long hash, position;
        int vertices;
        long bellyLight;
        double lastY;

        double width() { return right - left; }

        @Override public VertexConsumer vertex(double x, double y, double z) {
            assertTrue(Math.abs(x - .5) < 6 && Math.abs(z - .5) < 6 && y > 3.8 && y < 8);
            lastY = y;
            bottom = Math.min(y, bottom);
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
            spiral |= rgb == 0xCAF9FF;
            // 比较云腹的整体亮度，忽略云内细弧的白色峰值。
            if (lastY < 4.25 && rgb != 0xFFFFFF && rgb != 0xDDE8FC && rgb != 0xDEE7FA) {
                bellyLight += (long) a * (r + g + b);
            }
            trail |= rgb == 0xA1ECFF;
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
