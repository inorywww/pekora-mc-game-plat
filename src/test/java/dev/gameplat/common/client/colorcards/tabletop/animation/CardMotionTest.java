package dev.gameplat.common.client.colorcards.tabletop.animation;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.gameplat.common.client.colorcards.tabletop.layout.HandFan;
import dev.gameplat.common.client.colorcards.tabletop.layout.PileProfile;
import dev.gameplat.common.client.colorcards.tabletop.layout.TabletopLayout;
import dev.gameplat.common.game.colorcards.view.ColorCardsTabletop.Hand;
import dev.gameplat.common.world.table.TableBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.junit.Test;

import java.util.List;
import java.util.Optional;

import static org.junit.Assert.*;

public class CardMotionTest {
    private static final float DEPTH = PileProfile.of(1).height();
    private static final float EPS = 0.00001f;

    @Test
    public void endpointsMatchStaticFanAndActualPileSurfacesForEveryFacing() {
        for (var front : Direction.Plane.HORIZONTAL) {
            var layout = TabletopLayout.forFacing(front);
            for (int chair = 0; chair < 4; chair++) {
                for (int count : List.of(1, 4, 7, 13, 100)) {
                    var hand = new Hand(20, chair, Optional.empty(), 14);
                    int slot = chair * 3;
                    var fan = new PoseStack();
                    HandFan.forCount(hand.count()).get(slot).apply(fan, layout.hand(chair));
                    var draw = CardMotion.draw(layout, count, hand, slot);
                    var play = CardMotion.play(layout, hand, slot, count);
                    assertTop(layout.stock(), count, sample(draw, -1));
                    assertTrue(fan.last().pose().equals(sample(play, 0), EPS));
                    // 摸到与同色清空收走的未知牌，格纹指向桌心，水印在持牌者一侧。
                    var arrive = sample(draw, 1);
                    assertTrue(arrive.equals(sample(CardMotion.clearBack(layout, hand, slot, count), 0), EPS));
                    for (float x : List.of(-0.14f, 0.14f)) {
                        for (float y : List.of(-0.2f, 0.2f)) {
                            var expected = fan.last().pose().transformPosition(new Vector3f(x, y, DEPTH));
                            assertTrue(expected.equals(arrive.transformPosition(new Vector3f(-x, y, 0)), EPS));
                        }
                    }
                    assertTop(layout.discard(), count, sample(play, 2));
                }
            }
        }
    }

    @Test
    public void arcsClearTableAndFitRenderBoundsIncludingTiltedCorners() {
        var bounds = TableBlockEntity.tabletopBounds(BlockPos.ZERO);
        for (var front : Direction.Plane.HORIZONTAL) {
            var layout = TabletopLayout.forFacing(front);
            for (int chair = 0; chair < 4; chair++) {
                var hand = new Hand(8, chair, Optional.empty(), 7);
                for (int slot : List.of(0, 3, 6)) {
                    for (int count : List.of(1, 110)) {
                        for (var motion : List.of(CardMotion.draw(layout, count, hand, slot),
                                CardMotion.play(layout, hand, slot, count))) {
                            var start = center(sample(motion, 0));
                            var end = center(sample(motion, 1));
                            var middle = center(sample(motion, 0.5f));
                            assertTrue(middle.y > Math.max(start.y, end.y));
                            assertEquals((start.x + end.x) / 2, middle.x, EPS);
                            assertEquals((start.z + end.z) / 2, middle.z, EPS);
                            for (int i = 0; i <= 40; i++) {
                                var matrix = sample(motion, i / 40f);
                                for (int corner = 0; corner < 8; corner++) {
                                    var point = matrix.transformPosition(new Vector3f(
                                            (corner & 1) == 0 ? -0.14f : 0.14f,
                                            (corner & 2) == 0 ? -0.2f : 0.2f,
                                            (corner & 4) == 0 ? 0 : DEPTH));
                                    assertTrue(point.y >= layout.discard().anchor().base().y - EPS);
                                    assertTrue(point.toString(), bounds.contains(point.x, point.y, point.z));
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    @Test
    public void publicFaceStartsTowardHolderAndLandsFaceUp() {
        for (var front : Direction.Plane.HORIZONTAL) {
            var hand = new Hand(8, 0, Optional.empty(), 1);
            var play = CardMotion.play(TabletopLayout.forFacing(front), hand, 0, 8);
            var outward = new Vector3f(front.getStepX(), 0, front.getStepZ());
            var start = sample(play, 0).transformDirection(new Vector3f(0, 0, 1));
            assertTrue(start.dot(outward) > 0.99f);
            var middle = sample(play, 0.5f).transformDirection(new Vector3f(0, 0, 1));
            assertEquals(1, middle.length(), EPS);
            assertTrue(middle.distance(start) > .1f && middle.y < .99f);
            var end = sample(play, 1).transformDirection(new Vector3f(0, 0, 1));
            assertEquals(1, end.y, EPS);
        }
    }

    @Test
    public void planeScalesWithoutChangingDepthAndRepeatedSamplingIsStable() {
        var layout = TabletopLayout.forFacing(Direction.NORTH);
        var hand = new Hand(8, 2, Optional.empty(), 1);
        var play = CardMotion.play(layout, hand, 0, 1);
        var draw = CardMotion.draw(layout, 1, hand, 0);
        for (var motion : List.of(draw, play)) {
            var middle = sample(motion, 0.5f);
            float scale = motion == draw ? 0.9375f : 1.125f;
            assertEquals(scale, middle.transformDirection(new Vector3f(1, 0, 0)).length(), EPS);
            assertEquals(scale, middle.transformDirection(new Vector3f(0, 1, 0)).length(), EPS);
            assertEquals(1, middle.transformDirection(new Vector3f(0, 0, 1)).length(), EPS);
            sample(motion, 1);
            assertTrue(middle.equals(sample(motion, 0.5f), EPS));
        }
        assertThrows(IllegalArgumentException.class, () -> CardMotion.draw(layout, 0, hand, 0));
        assertThrows(IllegalArgumentException.class, () -> sample(play, Float.NaN));
    }

    @Test
    public void landingBouncesOnlyAfterTouchingTheDiscardWithinTheSameWindow() {
        var layout = TabletopLayout.forFacing(Direction.WEST);
        var hand = new Hand(6, 2, Optional.empty(), 1);
        for (var motion : List.of(CardMotion.opening(layout, 90), CardMotion.play(layout, hand, 0, 72))) {
            var landed = sample(motion, 1);
            assertTrue(landed.equals(sample(motion, .8f), EPS));
            assertEquals(.028f, center(sample(motion, .9f)).y - center(landed).y, EPS);
        }
        var draw = CardMotion.draw(layout, 90, hand, 0);
        assertFalse(sample(draw, 1).equals(sample(draw, .8f), EPS));
    }

    @Test
    public void wheelDrawsCurveToTheStockSideWithoutMovingEitherEndpoint() {
        for (var facing : Direction.Plane.HORIZONTAL) {
            var layout = TabletopLayout.forFacing(facing);
            var stock = layout.stock().anchor().base().subtract(layout.discard().anchor().base());
            for (int chair = 0; chair < 4; chair++) {
                var hand = new Hand(13, chair, Optional.empty(), 13);
                for (float t : List.of(0f, .5f, 1f)) {
                    var draw = CardFlight.draw(hand, 6, 40, t);
                    var normal = sample(draw.motion(layout), t);
                    var original = new PoseStack();
                    draw.apply(layout, original, false);
                    assertTrue(normal.equals(original.last().pose(), EPS));
                    var curved = new PoseStack();
                    draw.apply(layout, curved, true);
                    var matrix = curved.last().pose();
                    if (t != .5f) {
                        assertTrue(normal.equals(matrix, EPS));
                    } else {
                        var offset = center(matrix).sub(center(normal));
                        assertEquals(0, offset.y, EPS);
                        assertTrue(offset.x * stock.x + offset.z * stock.z > 0);
                        var axis = layout.hand(chair).outward();
                        assertEquals(0, offset.x * axis.getStepX() + offset.z * axis.getStepZ(), EPS);
                    }
                }
            }
        }
    }

    private static Matrix4f sample(CardMotion motion, float progress) {
        var pose = new PoseStack();
        motion.apply(pose, progress);
        return pose.last().pose();
    }

    private static Vector3f center(Matrix4f matrix) {
        return matrix.transformPosition(new Vector3f(0, 0, DEPTH / 2));
    }

    private static void assertTop(TabletopLayout.Pile pile, int count, Matrix4f actual) {
        var pose = new PoseStack();
        pile.apply(pose);
        pose.translate(0, 0, PileProfile.of(count).height());
        assertTrue(pose.last().pose().equals(actual.translate(0, 0, DEPTH), EPS));
    }
}
