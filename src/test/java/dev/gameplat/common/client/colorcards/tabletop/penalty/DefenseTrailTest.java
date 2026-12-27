package dev.gameplat.common.client.colorcards.tabletop.penalty;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.gameplat.common.client.colorcards.tabletop.layout.TabletopLayout;
import dev.gameplat.common.client.colorcards.tabletop.scene.TabletopScene.PenaltyEffect;
import dev.gameplat.common.client.colorcards.tabletop.scene.TabletopScene.PenaltyMotion;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.junit.Test;

import java.util.ArrayList;
import java.util.List;

import static dev.gameplat.common.client.colorcards.tabletop.penalty.BundlePoseTest.effect;
import static dev.gameplat.common.client.colorcards.tabletop.scene.TabletopScene.PenaltyMotion.*;
import static org.junit.Assert.*;

public class DefenseTrailTest {
    private final TabletopLayout layout = TabletopLayout.forFacing(Direction.NORTH);

    @Test
    public void contactTightensAndLitArrowsStayBentAcrossRelease() {
        for (boolean large : new boolean[]{false, true}) {
            var open = draw(PRESS, .53f, large, false);
            var loaded = draw(PRESS, 1, large, false);
            assertTrue(open.height() > loaded.height() + .04);
            assertEquals(loaded.points, draw(REFLECT, 0, large, false).points);
            var face = draw(PRESS, 1, large, true);
            int shaft = draw(PRESS, .44f, large, true).lit;
            assertTrue(shaft > 0 && face.lit > shaft);
            assertEquals(face.points, draw(REFLECT, 0, large, true).points);
            assertEquals(0, draw(PRESS, .28f, large, true).lit);
        }
    }

    @Test
    public void frontEchoFadesWhenItWouldCoverTheCurrentNumber() {
        var camera = new Quaternionf();
        var head = Vec3.ZERO;
        assertEquals(0, DefenseTrail.echoVisibility(camera, head, new Vec3(0, 0, -.4)), 0);
        assertEquals(0, DefenseTrail.echoVisibility(camera, head, new Vec3(.11, .025, -.32)), 0);
        assertEquals(1, DefenseTrail.echoVisibility(camera, head, new Vec3(.09, 0, -.005)), 0);
        assertEquals(1, DefenseTrail.echoVisibility(camera, head, new Vec3(.35, 0, -.4)), 0);
        assertEquals(1, DefenseTrail.echoVisibility(camera, head, new Vec3(0, 0, .4)), 0);
        assertEquals(1, DefenseTrail.echoVisibility(camera.rotateY(1.57f), head, new Vec3(0, 0, -.4)), .001f);
    }

    @Test
    public void nearSeatDoesNotSubmitEvenFaintOverlappingEchoesOnTakeoff() {
        for (int to : new int[]{1, 2}) {
            var action = effect(REFLECT, .36f, 0, to, 12, true);
            // 邻座复现联调时的平视镜头。隔桌时转向另一席位的牌束中心。
            var direction = BundlePose.seat(layout, to).subtract(BundlePose.seat(layout, 0));
            var source = new Quaternionf();
            if (to == 2) source.rotateY((float) Math.atan2(direction.x, direction.z));
            var receiver = new Quaternionf(source).rotateY((float) Math.PI);
            var head = BundlePose.sample(layout, action, .36f).center();
            for (int i = 1; i <= 3; i++) {
                for (float offset : new float[]{.064f, .081f}) {
                    var echo = BundlePose.sample(layout, action, .36f - i * offset).center();
                    assertEquals(0, DefenseTrail.echoVisibility(source, head, echo), 0);
                    assertEquals(1, DefenseTrail.echoVisibility(receiver, head, echo), 0);
                }
            }
        }
    }

    @Test
    public void reflectedEchoUsesTheSampledCenterAndTheFirstHeavyReturnAddsLongerTrails() {
        var action = effect(REFLECT, .72f, 0, 2, 8, false);
        var shortTrail = draw(action, false);
        assertFalse(shortTrail.points.isEmpty());
        var center = BundlePose.sample(layout, action, action.progress() - .081f).center();
        assertTrue(shortTrail.points.stream().allMatch(point -> point.distanceTo(center) < .21));
        assertTrue(draw(REFLECT, .72f, true, false).points.size() > shortTrail.points.size());
        for (boolean large : new boolean[]{false, true}) {
            assertTrue(draw(PRESS, 0, large, false).points.isEmpty());
            assertTrue(draw(REFLECT, 1, large, false).points.isEmpty());
            assertTrue(draw(REFLECT, 1, large, true).points.isEmpty());
        }
    }

    @Test
    public void bothSpringboardRibbonsStartOnImpactAndFollowTheBundleAcrossEmptyChairs() {
        assertTrue(draw(PASS, PenaltyEffect.IMPACT, false, false).points.isEmpty());
        assertTrue(draw(PASS, 1, false, false).points.isEmpty());
        assertTrue(draw(PASS, 1, false, true).points.isEmpty());
        for (int from = 0; from < 4; from++) {
            for (int to = 0; to < 4; to++) {
                if (from == to) continue;
                var action = effect(PASS, .65f, from, to, 8, false);
                var at = BundlePose.sample(layout, action, action.progress()).center();
                var ray = BundlePose.seat(layout, to).subtract(BundlePose.seat(layout, from)).normalize();
                var ribbon = draw(action, false);
                assertEquals(ribbon.points.size(), ribbon.lit);
                for (int side : new int[]{-1, 1}) {
                    var edge = at.add(.099 * side * ray.z, .032 * side - .022, -.099 * side * ray.x);
                    assertTrue(ribbon.points.stream().anyMatch(p -> p.distanceTo(edge) < 1e-5));
                }
                assertTrue(ribbon.points.stream().allMatch(p -> p.subtract(at).dot(ray) < 1e-5));
            }
        }
    }

    private Probe draw(PenaltyMotion motion, float t, boolean large, boolean card) {
        return draw(effect(motion, t, 0, 2, 8, large), card);
    }

    private Probe draw(PenaltyEffect action, boolean card) {
        var pose = new PoseStack();
        var initial = pose.last();
        var out = new Probe();
        var mesh = new PenaltyMesh(pose, out, 0, 0, 1, null);
        var state = BundlePose.sample(layout, action, action.progress());
        if (card) DefenseCard.draw(mesh, layout, action, state);
        else DefenseTrail.draw(mesh, layout, action, state, new Quaternionf().rotateY((float) Math.PI));
        assertSame(initial, pose.last());
        assertEquals(0, out.points.size() % 4);
        return out;
    }

    private static final class Probe implements VertexConsumer {
        final List<Vec3> points = new ArrayList<>();
        int lit;
        boolean bright;

        double height() {
            var range = points.stream().mapToDouble(p -> p.y).summaryStatistics();
            return range.getMax() - range.getMin();
        }

        @Override public VertexConsumer vertex(double x, double y, double z) {
            assertTrue(Math.abs(x - .5) < 1.5 && Math.abs(z - .5) < 1.5 && y > .937 && y < 1.75);
            points.add(new Vec3(x, y, z));
            return this;
        }
        @Override public VertexConsumer color(int r, int g, int b, int a) { return this; }
        @Override public VertexConsumer uv(float u, float v) { return this; }
        @Override public VertexConsumer overlayCoords(int u, int v) { return this; }
        @Override public VertexConsumer uv2(int u, int v) {
            bright = u == 240 && v == 240;
            if (bright) lit++;
            return this;
        }
        @Override public VertexConsumer normal(float x, float y, float z) {
            if (bright) assertEquals(1, y, .0001);
            return this;
        }
        @Override public void endVertex() {}
        @Override public void defaultColor(int r, int g, int b, int a) {}
        @Override public void unsetDefaultColor() {}
    }
}
