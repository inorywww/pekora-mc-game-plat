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

public class LightningModelTest {
    private static final TabletopLayout NORTH = TabletopLayout.forFacing(Direction.NORTH);

    @Test
    public void oppositeOrSparseSeatsKeepCloudAndShadowOnTheCorrectRim() {
        var center = NORTH.discard().anchor().base();
        for (boolean clockwise : new boolean[]{false, true}) {
            var state = new LightningState(LightningPhase.PASSING, 0, 2, clockwise, 4, false, .5f, false);
            var mid = StormFrame.sample(NORTH, state, null, null, false, 0);
            assertEquals(center.x + (clockwise ? 2 : -2), mid.cloud().x, .0001);
            assertEquals(center.x + (clockwise ? .7775 : -.7775), mid.foot().x, .0001);
            assertEquals(center.z, mid.cloud().z, .0001);
        }
        var longWay = new LightningState(LightningPhase.PASSING, 0, 3, true, 4, false, .5f, false);
        var shortWay = new LightningState(LightningPhase.PASSING, 0, 3, false, 4, false, .5f, false);
        var longMid = StormFrame.sample(NORTH, longWay, null, null, false, 0);
        var shortMid = StormFrame.sample(NORTH, shortWay, null, null, false, 0);
        assertTrue(longMid.cloud().x > center.x && longMid.cloud().z > center.z);
        assertTrue(shortMid.cloud().x < center.x && shortMid.cloud().z < center.z);
    }

    @Test
    public void summonDescendsOverRecipientAndMissRelaxesInPlaceWithoutAFakeStrike() {
        var forming = new LightningState(LightningPhase.PASSING, 3, 0, true, 2, false, .3f, true);
        var sky = StormFrame.sample(NORTH, forming, null, null, false, 0);
        var waiting = StormFrame.sample(NORTH, held(0, 3), null, null, false, 0);
        var miss = StormFrame.sample(NORTH, held(0, 3), new LightningCheck(0, 3, false, .75f), null, false, 0);
        assertEquals(waiting.cloud().x, sky.cloud().x, 0);
        assertEquals(waiting.cloud().z, sky.cloud().z, 0);
        assertTrue(sky.cloud().y > waiting.cloud().y + 1);
        assertEquals(waiting.foot(), miss.foot());
        assertTrue(miss.release() > .95 && miss.charge() < .02);
        assertEquals(3, miss.style().power());

        var a = draw(held(0, 2), new LightningCheck(0, 2, true, .49f), null, false, 120);
        var b = draw(held(0, 2), new LightningCheck(0, 2, false, .49f), null, false, 120);
        assertEquals("揭晓前顶点与颜色一致", a.fingerprint, b.fingerprint);
        var charged = draw(held(0, 2), new LightningCheck(0, 2, true, .94f), null, false, 120);
        assertEquals(0, charged.boltVertices);
        assertFalse(charged.digit || charged.icon);
    }

    @Test
    public void allCloudSizesFitEvenDuringSummonAndBurstAndFreezeOnPause() {
        for (int power = 2; power <= 8; power++) {
            var state = held(0, power);
            var frozen = draw(state, null, null, true, 120);
            assertEquals(frozen.fingerprint, draw(state, null, null, true, 1100).fingerprint);
            assertNotEquals(frozen.fingerprint, draw(state, null, null, false, 1100).fingerprint);
            assertEquals(state.style().width(), frozen.right - frozen.left, .001);
        }
        for (var facing : Direction.Plane.HORIZONTAL) {
            var layout = TabletopLayout.forFacing(facing);
            for (int chair = 0; chair < 8; chair++) {
                var camera = new Quaternionf().rotateY((float) layout.hand(chair).angle()).rotateX(.54f);
                for (float t : new float[]{0, .08f, .28f, .5f, .67f, .875f, 1}) {
                    for (boolean summon : new boolean[]{false, true}) {
                        var state = new LightningState(LightningPhase.PASSING, chair, (chair + 1) % 4 + (chair / 4) * 4,
                                false, 8, false, t, summon);
                        LightningModel.draw(layout, state, null, null, 0, false, true, 700, LightningModel.Cloud.GEOMETRY,
                                new PoseStack().last(), new Probe(), () -> { throw new AssertionError(); }, camera, 0);
                    }
                    var strike = new LightningStrike(chair, StrikeOutcome.HAND_STRIKE, 8, 8, t, true);
                    LightningModel.draw(layout, null, null, strike, 0, false, true, 700, LightningModel.Cloud.GEOMETRY,
                            new PoseStack().last(), new Probe(), Probe::new, camera, 0);
                }
            }
        }
    }

    @Test
    public void passerbyNeverGetsTheSeatCloudOrItsShadowButKeepsPublicImpact() {
        var out = new Probe();
        LightningModel.draw(NORTH, held(0, 8), null, null, 0, false, true, 0, LightningModel.Cloud.HIDDEN,
                new PoseStack().last(), out, Probe::new, new Quaternionf(), 0);
        assertEquals(0, out.count);
        var strike = new LightningStrike(0, StrikeOutcome.HAND_STRIKE, 8, 8, .28f, true);
        LightningModel.draw(NORTH, null, null, strike, 0, false, true, 0, LightningModel.Cloud.HIDDEN,
                new PoseStack().last(), out, Probe::new, new Quaternionf(), 0);
        assertTrue(out.boltVertices > 0);
        assertFalse(out.cloud || out.shadow);
    }

    @Test
    public void halosUseASeparateLayerAfterCoresAndNoWorldBadgeRemains() {
        var solid = new Probe();
        var glow = new Probe();
        var strike = new LightningStrike(0, StrikeOutcome.HAND_STRIKE, 8, 8, .28f, true);
        LightningModel.draw(NORTH, null, null, strike, 0, false, true, 0, LightningModel.Cloud.GEOMETRY,
                new PoseStack().last(), solid, () -> {
                    assertFalse(solid.icon || solid.digit);
                    assertTrue(solid.boltVertices > 0);
                    assertEquals(3 * 4, solid.forks);
                    assertEquals(0, glow.count);
                    return glow;
                }, new Quaternionf(), 0);
        assertTrue(glow.count > 0);
        assertTrue(glow.reflection);
        assertFalse(solid.reflection);
        assertEquals(0, glow.boltVertices + glow.secondRingVertices + glow.forks);
        assertFalse(glow.digit || glow.icon);
    }

    @Test
    public void cloudBottomAndShadowJoinTheFollowingHeldFrameWithoutAJump() {
        var pass = new LightningState(LightningPhase.PASSING, 1, 3, true, 8, false, 1, false);
        var end = StormFrame.sample(NORTH, pass, null, null, false, 1300);
        var held = StormFrame.sample(NORTH, held(3, 8), null, null, false, 1300);
        assertEquals(0, held.cloud().distanceTo(end.cloud()), .00001);
        assertEquals(0, held.foot().distanceTo(end.foot()), .00001);
        assertEquals(3.01, held.cloud().y - NORTH.discard().anchor().base().y, .028);
    }

    @Test
    public void strikesEndCleanlyWithoutCardCornersOrRings() {
        for (var outcome : StrikeOutcome.values()) {
            for (boolean showpiece : new boolean[]{false, true}) {
                var hit = draw(null, null, new LightningStrike(2, outcome, 8, 8, .24f, showpiece), false, 0);
                assertTrue(hit.boltVertices > 0);
                assertFalse(hit.corners || hit.digit || hit.icon);
                assertEquals(0, hit.secondRingVertices);
            }
        }
        var end = draw(null, null, new LightningStrike(2, StrikeOutcome.HAND_STRIKE, 8, 8, 1, true), false, 0);
        assertEquals(0, end.count);
    }

    private static LightningState held(int chair, int power) {
        return new LightningState(LightningPhase.HELD, chair, -1, true, power, false, 0, false);
    }

    private static Probe draw(LightningState state, LightningCheck check, LightningStrike strike, boolean pause, long ms) {
        var probe = new Probe();
        LightningModel.draw(NORTH, state, check, strike, 0, pause, true, ms, LightningModel.Cloud.GEOMETRY,
                new PoseStack().last(), probe, () -> probe, new Quaternionf(), 0);
        return probe;
    }

    private static final class Probe implements VertexConsumer {
        private long fingerprint;
        private int count, boltVertices, secondRingVertices, forks;
        private boolean corners, icon, digit, reflection, cloud, shadow;
        private double left = 10, right = -10;

        @Override public VertexConsumer vertex(double x, double y, double z) {
            if (Math.abs(x - .5) >= 6 || Math.abs(z - .5) >= 6 || y <= .937 || y >= 8) {
                fail("模型超出云团包围盒或穿入桌面 " + x + ", " + y + ", " + z);
            }
            // 主雷从云底发出，云顶才是仅本桌可见的部分。
            cloud |= y > 4.25;
            if (y > 1.95) {
                left = Math.min(left, x);
                right = Math.max(right, x);
            }
            count++;
            fingerprint = 31 * fingerprint + Double.doubleToLongBits(x);
            fingerprint = 31 * fingerprint + Double.doubleToLongBits(y);
            fingerprint = 31 * fingerprint + Double.doubleToLongBits(z);
            return this;
        }
        @Override public VertexConsumer color(int r, int g, int b, int a) {
            int rgb = (r << 16) | (g << 8) | b;
            fingerprint = 31 * fingerprint + ((a << 24) | rgb);
            if (rgb == 0xFCFDFF) boltVertices++;
            if (rgb == 0xF3F7FF) forks++;
            reflection |= rgb == 0xFAFCFF;
            shadow |= rgb == 0x152232;
            if (rgb == 0xCCCAFF) secondRingVertices++;
            corners |= rgb == 0xAD4139;
            icon |= rgb == 0xFFCD43;
            digit |= rgb == 0xFFFBED;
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
