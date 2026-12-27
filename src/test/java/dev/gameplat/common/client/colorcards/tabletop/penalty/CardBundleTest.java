package dev.gameplat.common.client.colorcards.tabletop.penalty;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.gameplat.common.client.colorcards.tabletop.layout.TabletopLayout;
import dev.gameplat.common.client.colorcards.tabletop.scene.TabletopScene.PenaltyEffect;
import dev.gameplat.common.client.colorcards.tabletop.scene.TabletopScene.PenaltyMotion;
import dev.gameplat.common.client.colorcards.tabletop.style.PenaltyStyle;
import net.minecraft.core.Direction;
import org.joml.Quaternionf;
import org.junit.Test;

import static dev.gameplat.common.client.colorcards.tabletop.penalty.BundlePoseTest.effect;
import static dev.gameplat.common.client.colorcards.tabletop.scene.TabletopScene.PenaltyMotion.*;
import static dev.gameplat.engine.games.colorcards.card.CardColor.BLUE;
import static org.junit.Assert.*;

public class CardBundleTest {
    private final TabletopLayout layout = TabletopLayout.forFacing(Direction.NORTH);

    @Test
    public void sheenSweepsWhileBindingAndStopsBeforeWaiting() {
        for (var motion : new PenaltyMotion[]{LAUNCH, STACK}) {
            assertTrue(strap(motion, .43f, true).flashes > 0);
            assertTrue(strap(motion, .68f, true).flashes > 0);
            assertEquals(0, strap(motion, .43f, false).flashes);
            assertEquals(0, strap(motion, 1, true).flashes);
        }
        assertEquals(0, strap(REFLECT, .3f, true).flashes);
    }

    @Test
    public void brokenEndsSeparateOnTheSoundFrameAndCurlOutBeforeLanding() {
        float hit = PenaltyEffect.BREAK;
        assertEquals(0, strap(SNAP, hit - .001f, true).flashes);
        for (boolean decorate : new boolean[]{true, false}) {
            var broken = strap(SNAP, hit, decorate);
            assertTrue(broken.firstZ < 0 && broken.lastZ > 0);
            assertTrue(broken.innerGap > .01);
            var loose = strap(SNAP, .55f, decorate);
            assertTrue(loose.firstZ < broken.firstZ && loose.lastZ > broken.lastZ);
            assertTrue(loose.outerX > .15);
            assertEquals(0, strap(SNAP, 1, decorate).vertices);
        }
    }

    @Test
    public void onlyTheNewCapPopsAndTheSameNumberTravelsOnward() {
        double resting = numberWidth(STACK, 1);
        assertTrue(resting > .27);
        assertTrue(numberWidth(STACK, .55f) > resting * 1.15);
        assertEquals(resting, numberWidth(PASS, .55f), .001);
        assertEquals(resting, numberWidth(REFLECT, .55f), .001);
    }

    private Probe strap(PenaltyMotion motion, float time, boolean decorate) {
        var action = effect(motion, time, 0, 1, motion == LAUNCH ? 4 : 12, false);
        var state = BundlePose.sample(layout, action, time);
        var out = new Probe();
        var mesh = new PenaltyMesh(new PoseStack(), out, 0, 0, 1, null);
        BundleStrap.draw(mesh, mesh.facingCamera(), state, action.style(), .158, decorate);
        return out;
    }

    private double numberWidth(PenaltyMotion motion, float time) {
        var action = effect(motion, time, 0, 1, 12, false);
        var state = BundlePose.sample(layout, action, time);
        var out = new Probe();
        var mesh = new PenaltyMesh(new PoseStack(), out, 0, 0, 1, null);
        PenaltyDigits.draw(mesh, new Quaternionf(), state, action.style(), BLUE, false);
        return out.right - out.left;
    }

    private static final class Probe implements VertexConsumer {
        private static final int NUMBER = PenaltyStyle.of(12).rgb();
        int vertices, flashes;
        double x, z, firstZ, lastZ, outerX;
        double innerGap = 1, left = 10, right = -10;
        boolean bright;

        @Override public VertexConsumer vertex(double x, double y, double z) {
            this.x = x;
            this.z = z;
            vertices++;
            return this;
        }

        @Override public VertexConsumer color(int r, int g, int b, int a) {
            int rgb = r << 16 | g << 8 | b;
            bright = rgb == 0xFFFEDC;
            if (bright) {
                flashes++;
                firstZ = Math.min(firstZ, z);
                lastZ = Math.max(lastZ, z);
                outerX = Math.max(outerX, Math.abs(x));
                innerGap = Math.min(innerGap, Math.abs(z));
            }
            if (rgb == NUMBER) {
                left = Math.min(left, x);
                right = Math.max(right, x);
            }
            return this;
        }

        @Override public VertexConsumer uv2(int u, int v) {
            if (bright) assertEquals(0xF000F0, u | v << 16);
            return this;
        }
        @Override public VertexConsumer uv(float u, float v) { return this; }
        @Override public VertexConsumer overlayCoords(int u, int v) { return this; }
        @Override public VertexConsumer normal(float x, float y, float z) { return this; }
        @Override public void endVertex() {}
        @Override public void defaultColor(int r, int g, int b, int a) {}
        @Override public void unsetDefaultColor() {}
    }
}
