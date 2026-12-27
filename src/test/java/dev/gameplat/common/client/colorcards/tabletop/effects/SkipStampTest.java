package dev.gameplat.common.client.colorcards.tabletop.effects;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.gameplat.common.client.colorcards.tabletop.layout.TabletopLayout;
import dev.gameplat.common.client.colorcards.tabletop.scene.TabletopScene.SkipEffect;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.junit.Test;

import static dev.gameplat.common.client.colorcards.tabletop.scene.TabletopScene.SkipEffect.STAMP;
import static org.junit.Assert.*;

public class SkipStampTest {
    private static final TabletopLayout TABLE = TabletopLayout.forFacing(Direction.NORTH);

    @Test
    public void imprintAppearsOnContactThenBreaksUpOnlyInTheLastPart() {
        assertEquals(0, sample(STAMP - .001f, true).ink);
        var impact = sample(STAMP, true);
        assertTrue(impact.ink > 0);
        assertTrue(impact.brass > 0);
        // 木柄在触桌后 45% 的余时内收完（全程 67%），在回弹峰值仍须可见。
        assertTrue(sample(STAMP + .17f, true).brass > 0);
        var rebound = sample(.68f, true);
        assertEquals(impact.ink, rebound.ink);
        assertEquals(0, rebound.brass);
        var tail = sample(.94f, true);
        assertTrue(tail.ink > 0 && tail.ink < impact.ink);
        assertEquals(0, sample(1, true).vertices);
        var basic = sample(STAMP, false);
        assertEquals(impact.ink, basic.ink);
        assertTrue(basic.brass > 0 && basic.vertices < impact.vertices);
    }

    @Test
    public void skippedSeatKeepsClearanceAndLightEndsAtTheActualNextChair() {
        var center = TABLE.discard().anchor().base();
        for (int target = 0; target < 4; ++target) {
            int source = (target + 2) % 4;
            for (boolean clockwise : new boolean[]{true, false}) {
                int next = (target + (clockwise ? 1 : 3)) % 4;
                var skip = new SkipEffect(source, target, false, 0, STAMP, next, clockwise);
                var last = SkipStamp.leap(TABLE, skip, 1);
                assertEquals(0, last.distanceTo(TABLE.hand(next).offset(0, .9375 - .79, .19)), .00001);
                for (int i = 0; i <= 8; ++i) {
                    float t = STAMP + i * .01f;
                    var light = SkipStamp.leap(TABLE, skip, t).subtract(center);
                    // 从目标席看，光点先从印章上方越席，再从侧边落下。
                    double side = light.dot(TABLE.hand(next).base().subtract(center).normalize());
                    var mark = sample(t, true);
                    assertTrue(light.y + center.y - .071 > mark.top || side - .071 > mark.width / 2);
                }
            }
        }
    }

    @Test
    public void stampFitsBetweenTheStockAndTheCornerHand() {
        var probe = new Probe();
        var skip = new SkipEffect(1, 5, false, 0, STAMP, 2, true);
        SkipStamp.draw(TABLE, skip, false, new PoseStack(), probe, 0, 0, new Quaternionf());
        assertTrue(probe.brass > 0);
        assertTrue(probe.inner > 1.01);
        assertTrue(probe.outer < 1.225);
    }

    @Test
    public void tabletopInkIsFlatFacesItsSeatAndClearsBothPilesAndTheFanAtAllEightChairs() {
        for (var facing : Direction.Plane.HORIZONTAL) {
            var table = TabletopLayout.forFacing(facing);
            for (int chair = 0; chair < 8; chair++) {
                var pose = new PoseStack();
                var probe = new Probe();
                var hand = table.hand(chair);
                probe.stock = table.stock().anchor().base();
                SkipStamp.imprint(table, chair, .5f, pose, probe, 0);
                assertTrue(pose.clear());
                assertTrue(probe.ink > 0);
                assertEquals(128, probe.maxAlpha);
                // 圆环最内沿在方向箭头之外，最外沿与牌背根部相距至少 0.1 格。
                assertTrue(probe.inner > .385);
                assertTrue(probe.outer < hand.radius() - .1);
                double inset = hand.diagonal() && hand.base().distanceToSqr(probe.stock) < 1 ? .23 : .34;
                var center = hand.offset(0, inset, .004);
                assertEquals(center.x, (probe.minX + probe.maxX) / 2, .00001);
                assertEquals(center.z, (probe.minZ + probe.maxZ) / 2, .00001);
                var gone = new Probe();
                SkipStamp.imprint(table, chair, 0, pose, gone, 0);
                assertEquals(0, gone.vertices);
            }
        }
    }

    @Test
    public void lightCrossesTheFrontThroughItsTwoCornerSeats() {
        for (boolean clockwise : new boolean[]{true, false}) {
            int from = clockwise ? 7 : 4;
            int next = clockwise ? 4 : 7;
            var skip = new SkipEffect(from, 0, false, 0, STAMP, next, clockwise);
            var center = TABLE.discard().anchor().base();
            var halfway = SkipStamp.leap(TABLE, skip, STAMP / 2).subtract(center);
            assertEquals(Math.cos(Math.PI / 8), halfway.dot(TABLE.hand(0).outward()) / halfway.horizontalDistance(), .0001);
            assertEquals(0, SkipStamp.leap(TABLE, skip, 1)
                    .distanceTo(TABLE.hand(next).offset(0, .1475, .19)), .0001);
        }
    }

    @Test
    public void completeAndReducedEffectsFitTheTableAndDoNotDrawForDefensiveTransfers() {
        for (int i = 1; i < 100; ++i) {
            for (boolean full : new boolean[]{true, false}) {
                var frame = sample(i / 100f, full);
                assertTrue(frame.vertices > 0);
                assertEquals(0, frame.vertices % 4);
            }
        }
        var bypass = new Probe();
        SkipStamp.draw(TABLE, new SkipEffect(1, 3, true, 4, STAMP, 2, false), true,
                new PoseStack(), bypass, 0, 0, new Quaternionf());
        assertEquals(0, bypass.vertices);
    }

    private static Probe sample(float t, boolean decorate) {
        var probe = new Probe();
        var pose = new PoseStack();
        var skip = new SkipEffect(3, 0, false, 0, t, 3, true);
        SkipStamp.draw(TABLE, skip, decorate, pose, probe, 0, 0, new Quaternionf());
        assertTrue(pose.clear());
        return probe;
    }

    private static final class Probe implements VertexConsumer {
        int vertices, ink, brass, maxAlpha;
        Vec3 stock;
        double minX = 2, minZ = 2, maxX = -1, maxZ = -1;
        double lastX, lastY, top, width;
        double inner = Double.MAX_VALUE, outer;

        @Override public VertexConsumer vertex(double x, double y, double z) {
            if (!(x >= -1 && x <= 2 && z >= -1 && z <= 2 && y >= .939 && y <= 1.75)) {
                fail("跳过特效越界 " + x + ", " + y + ", " + z);
            }
            if (stock != null) {
                assertEquals(stock.y + .004, y, .00001);
                assertTrue(Math.hypot(x - stock.x, z - stock.z) > .22);
                minX = Math.min(minX, x);
                minZ = Math.min(minZ, z);
                maxX = Math.max(maxX, x);
                maxZ = Math.max(maxZ, z);
            }
            vertices++;
            if (y < 1.14) {
                double radius = Math.hypot(x - .5, z - .5);
                inner = Math.min(inner, radius);
                outer = Math.max(outer, radius);
            }
            lastX = x;
            lastY = y;
            return this;
        }

        @Override public VertexConsumer color(int r, int g, int b, int a) {
            maxAlpha = Math.max(maxAlpha, a);
            int rgb = r << 16 | g << 8 | b;
            if (rgb == 0xFF2414 && a > 0) ink++;
            if (rgb == 0xFFD148 && a > 0) brass++;
            if (rgb == 0xFF7E18) {
                top = Math.max(top, lastY);
                width = Math.max(width, Math.abs(lastX - .5) * 2);
            }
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
