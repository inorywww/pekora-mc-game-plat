package dev.gameplat.common.client.colorcards.tabletop.penalty;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.gameplat.common.client.colorcards.hand.HandArea;
import dev.gameplat.common.client.colorcards.tabletop.layout.TabletopLayout;
import dev.gameplat.common.client.colorcards.tabletop.scene.TabletopScene.PenaltyMotion;
import dev.gameplat.common.client.colorcards.tabletop.style.PenaltyStyle;
import dev.gameplat.engine.games.colorcards.card.CardColor;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.junit.Test;

import java.util.List;

import static dev.gameplat.common.client.colorcards.tabletop.penalty.BundlePoseTest.effect;
import static dev.gameplat.common.client.colorcards.tabletop.scene.TabletopScene.PenaltyMotion.*;
import static dev.gameplat.engine.games.colorcards.card.CardColor.*;
import static org.junit.Assert.*;

public class PenaltyModelTest {
    @Test
    public void nearSeatMaxClearsTheAcceptButtonAtTheBottomOfTheHover() {
        // 三端反制场景，眼高 1.595，距桌心两格，向下约 9.8°。用实际提交的字模算屏幕下沿。
        var layout = TabletopLayout.forFacing(Direction.SOUTH);
        var camera = camera(Direction.NORTH, (float) Math.toDegrees(Math.atan((1.595 - 1.25) / 2)));
        var out = new View();
        out.origin = new Vec3(.5, 1.595, 2.5);
        out.inverse = new Quaternionf(camera).conjugate();
        new PenaltyModel(new PoseStack(), out, 0, 0, camera, true)
                .steady(layout, 0, PenaltyStyle.of(12), RED, false, 1, 1350);
        assertTrue(out.max && out.clasp.depth > 0);
        var hand = HandArea.fit(427, 240, 3);
        double half = hand.height() / 2.0;
        double bottom = half + half * out.clasp.bottom / (out.clasp.depth * Math.tan(Math.toRadians(35)));
        assertTrue("MAX 下沿 " + bottom, bottom + 3 < HandArea.buttonY(hand.baseY()));
    }

    @Test
    public void projectedPlusTwelveAndMaxRemainReadableAndSeparatedFromEverySeatAndAbove() {
        assertEquals("MAX", PenaltyDigits.CLASP);
        var layout = TabletopLayout.forFacing(Direction.NORTH);
        var pose = new PoseStack();
        var base = pose.last();
        for (int chair = 0; chair < 8; chair++) {
            for (var side : Direction.Plane.HORIZONTAL) {
                for (int pitch : new int[]{-10, 15, 50, 87}) {
                    var camera = camera(side, pitch);
                    var out = new View();
                    out.origin = BundlePose.seat(layout, chair);
                    out.inverse = new Quaternionf(camera).conjugate();
                    var model = new PenaltyModel(pose, out, 0, 0, camera, false);
                    model.steady(layout, chair, PenaltyStyle.of(12), YELLOW, true, 1, 0);
                    assertSame(base, pose.last());
                    assertTrue(out.number.width() > .27 && out.number.height() > .11);
                    assertTrue(out.clasp.width() > .17 && out.clasp.height() > .07);
                    assertTrue(out.number.bottom < out.clasp.top - .025);
                    assertTrue(out.clasp.depth < -.23);
                    assertTrue(out.number.depth < -.05);
                    assertTrue(out.yellow);
                }
            }
        }
    }

    @Test
    public void loosePagesLeaveSpaceForTheCounterAndClaspAsTheCameraTilts() {
        var layout = TabletopLayout.forFacing(Direction.NORTH);
        var action = effect(STACK, .46f, 0, 3, 12, false);
        for (var side : Direction.Plane.HORIZONTAL) {
            for (int pitch : new int[]{-10, 0, 15, 30, 45, 60, 87}) {
                var camera = camera(side, pitch);
                var out = new View();
                out.origin = BundlePose.sample(layout, action, action.progress()).center();
                out.inverse = new Quaternionf(camera).conjugate();
                new PenaltyModel(new PoseStack(), out, 0, 0, camera, true).draw(layout, action);
                assertTrue(out.number.bottom < out.clasp.top - .015);
                if (pitch <= 15) {
                    assertTrue(out.number.depth < -.24);
                    assertTrue(out.clasp.depth < -.30);
                }
            }
        }
    }

    @Test
    public void claspStaysInFrontWhileTheReboundingStackTurnsEdgeOn() {
        var layout = TabletopLayout.forFacing(Direction.NORTH);
        for (float t : new float[]{.18f, .36f, .48f, .75f}) {
            var action = effect(REFLECT, t, 0, 2, 12, true);
            for (var side : Direction.Plane.HORIZONTAL) {
                for (int pitch : new int[]{-10, 0, 15}) {
                    var camera = camera(side, pitch);
                    var out = new View();
                    out.origin = BundlePose.sample(layout, action, t).center();
                    out.inverse = new Quaternionf(camera).conjugate();
                    new PenaltyModel(new PoseStack(), out, 0, 0, camera, true).draw(layout, action);
                    assertTrue(out.clasp.depth < -.31);
                    assertTrue(out.number.bottom < out.clasp.top - .015);
                }
            }
        }
    }

    @Test
    public void raisedPaddleLeavesTheCounterVisibleFromTheDefendersSide() {
        var layout = TabletopLayout.forFacing(Direction.NORTH);
        var action = effect(PRESS, .8f, 0, 2, 12, true);
        var out = new View();
        out.origin = BundlePose.sample(layout, action, .8f).center();
        out.inverse = new Quaternionf();
        var model = new PenaltyModel(new PoseStack(), out, 0, 0, new Quaternionf(), true);
        model.draw(layout, action);
        assertTrue(out.number.bottom < -.23);
        assertTrue(out.number.depth < -.19);
        assertTrue(out.clasp.depth < -.35);
    }

    @Test
    public void changingColorAndCappingOnlyAffectsTheBoundStackOnceTheNewAttackHits() {
        var before = render(STACK, .299f, false, false);
        assertTrue(before.red);
        assertTrue(before.blue); // 从下方撞入的新攻击牌已经公开。
        assertFalse(before.max);
        var impact = render(STACK, .300f, false, false);
        assertFalse(impact.red);
        assertTrue(impact.blue);
        assertTrue(impact.max);
        for (var color : List.of(RED, BLUE, GREEN, YELLOW)) {
            var out = new View();
            var model = new PenaltyModel(new PoseStack(), out, 0, 0, new Quaternionf(), false);
            model.steady(TabletopLayout.forFacing(Direction.EAST), 0, PenaltyStyle.of(10), color, false, .4f, 123);
            assertEquals(102, out.maxAlpha);
            assertTrue(out.seen(color));
            assertFalse(out.max);
        }
    }

    @Test
    public void shadowWidensAndSoftensAsTheSameBundleRisesAboveTheTable() {
        var low = shadow(-.06f);
        var high = shadow(.10f);
        assertTrue(low.vertices > 0);
        assertTrue(high.shadow.width() > low.shadow.width());
        assertTrue(high.maxAlpha > 0 && high.maxAlpha < low.maxAlpha);
    }

    private View shadow(float lift) {
        var layout = TabletopLayout.forFacing(Direction.NORTH);
        var at = BundlePose.steady(layout, 0, lift, 1);
        var out = new View();
        out.origin = at.center();
        out.inverse = new Quaternionf();
        var mesh = new PenaltyMesh(new PoseStack(), out, 0, 0, 1, null);
        var original = mesh.pose().last();
        PenaltyImpact.shadow(mesh, at, PenaltyStyle.of(8), layout.discard().anchor().base().y);
        assertSame(original, mesh.pose().last());
        return out;
    }

    @Test
    public void newStackScattersOrangeEmbersAtEightAndGoldOnlyOnTheCap() {
        for (int amount : new int[]{6, 8, 10, 12}) {
            var layout = TabletopLayout.forFacing(Direction.WEST);
            for (float t : new float[]{.29f, .44f, .82f}) {
                var out = new View();
                var model = new PenaltyModel(new PoseStack(), out, 0, 0, new Quaternionf(), true);
                model.draw(layout, effect(STACK, t, 3, 0, amount, false));
                assertEquals(t == .44f && (amount == 8 || amount == 10), out.orange);
                assertEquals(t == .44f && amount == 12, out.gold);
            }
        }
    }

    @Test
    public void onlyTheShowpieceHasExtraWavesAndEchoesAndSnapHasNoResidualGeometry() {
        for (var motion : List.of(REFLECT, SNAP)) {
            assertTrue(render(motion, .48f, true, true).vertices > render(motion, .48f, false, true).vertices);
            assertEquals(render(motion, .48f, false, false).vertices, render(motion, .48f, true, false).vertices);
        }
        assertEquals(0, render(SNAP, 1, true, true).vertices);
        assertEquals(0, render(LAUNCH, 0, false, true).vertices);
    }

    @Test
    public void maxClaspStaysInsideTheRenderBoundsWhenSeenFromAbove() {
        var layout = TabletopLayout.forFacing(Direction.NORTH);
        // 高俯角下扣面比数字更靠近相机。View 校验每个顶点，覆盖两个越界峰值。
        for (int pitch : new int[]{70, 89}) {
            var model = new PenaltyModel(new PoseStack(), new View(), 0, 0, camera(Direction.NORTH, pitch), true);
            model.draw(layout, effect(PASS, .63f, 0, 1, 12, false));
            model.draw(layout, effect(REFLECT, .27f, 0, 1, 12, true));
        }
    }

    @Test
    public void allPublicMotionsKeepCardsBelowTheCeilingAndLeaveThePoseStackUntouched() {
        var pose = new PoseStack();
        var original = pose.last();
        for (var facing : Direction.Plane.HORIZONTAL) {
            var layout = TabletopLayout.forFacing(facing);
            for (int chair = 0; chair < 8; chair++) {
                var out = new View();
                var model = new PenaltyModel(pose, out, 0, 0, camera(facing, 15), true);
                for (var motion : PenaltyMotion.values()) {
                    int amount = motion == LAUNCH ? 4 : 12;
                    boolean large = motion == PRESS || motion == REFLECT || motion == SNAP;
                    for (int i = 0; i <= 20; i++) {
                        model.draw(layout, effect(motion, i / 20f, chair, chair < 4 ? (chair + 1) % 4 : (chair - 3) % 4, amount, large));
                        assertSame(original, pose.last());
                    }
                }
                assertTrue(out.vertices > 0);
                assertEquals(0, out.vertices % 4);
            }
        }
    }

    private static View render(PenaltyMotion motion, float t, boolean large, boolean decorate) {
        var out = new View();
        var model = new PenaltyModel(new PoseStack(), out, 0, 0, new Quaternionf(), decorate);
        model.draw(TabletopLayout.forFacing(Direction.SOUTH), effect(motion, t, 1, 3,
                motion == LAUNCH ? 4 : 12, large));
        return out;
    }

    private static Quaternionf camera(Direction side, float pitch) {
        return new Quaternionf().rotationYXZ((float) Math.toRadians(-side.toYRot()), (float) Math.toRadians(pitch), 0);
    }

    private static final class Rect {
        float left = 10, right = -10, top = 10, bottom = -10, depth;
        void add(Vector3f p) {
            left = Math.min(left, -p.x);
            right = Math.max(right, -p.x);
            top = Math.min(top, -p.y);
            bottom = Math.max(bottom, -p.y);
            depth = p.z;
        }
        float width() { return right - left; }
        float height() { return bottom - top; }
    }

    /** 检查实际提交给渲染器的每个顶点，并用相机逆旋转还原两块独立文字区域。 */
    private static final class View implements VertexConsumer {
        private static final int NUMBER = PenaltyStyle.of(12).rgb();
        int vertices, maxAlpha;
        boolean red, blue, yellow, green, max, glyph, orange, gold;
        Rect number = new Rect(), clasp = new Rect(), shadow = new Rect();
        Vec3 origin;
        Quaternionf inverse;
        Vector3f current = new Vector3f();

        boolean seen(CardColor color) {
            return switch (color) {
                case RED -> red;
                case YELLOW -> yellow;
                case GREEN -> green;
                case BLUE -> blue;
                default -> false;
            };
        }

        @Override public VertexConsumer vertex(double x, double y, double z) {
            if (!(y > .937 && y < 1.75 && Math.abs(x - .5) < 1.5 && Math.abs(z - .5) < 1.5)) {
                fail("惩罚模型越过桌面边界 " + x + ", " + y + ", " + z);
            }
            if (origin != null) current.set((float) (x - origin.x), (float) (y - origin.y),
                    (float) (z - origin.z)).rotate(inverse);
            vertices++;
            return this;
        }
        @Override public VertexConsumer color(int r, int g, int b, int a) {
            int rgb = (r << 16) | (g << 8) | b;
            if (rgb == PenaltyMesh.INK) shadow.add(current);
            orange |= rgb == 0xFF5124;
            gold |= rgb == 0xFFD43E;
            maxAlpha = Math.max(maxAlpha, a);
            red |= rgb == PenaltyMesh.edge(RED);
            blue |= rgb == PenaltyMesh.edge(BLUE);
            green |= rgb == PenaltyMesh.edge(GREEN);
            yellow |= rgb == PenaltyMesh.edge(YELLOW);
            glyph = rgb == NUMBER || rgb == 0x251E28;
            if (rgb == NUMBER) number.add(current);
            if (rgb == 0x251E28) {
                max = true;
                clasp.add(current);
            }
            return this;
        }
        @Override public VertexConsumer uv(float u, float v) { return this; }
        @Override public VertexConsumer overlayCoords(int u, int v) { return this; }
        @Override public VertexConsumer uv2(int u, int v) {
            if (glyph) assertEquals(0xF000F0, u | (v << 16));
            return this;
        }
        @Override public VertexConsumer normal(float x, float y, float z) {
            if (glyph) assertEquals("数字和 MAX 不随相机变成背光", 1, y, .0001);
            return this;
        }
        @Override public void endVertex() {}
        @Override public void defaultColor(int r, int g, int b, int a) {}
        @Override public void unsetDefaultColor() {}
    }
}
