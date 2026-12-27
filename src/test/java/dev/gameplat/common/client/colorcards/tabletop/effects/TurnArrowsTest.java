package dev.gameplat.common.client.colorcards.tabletop.effects;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.gameplat.common.client.colorcards.tabletop.layout.TabletopLayout;
import dev.gameplat.common.client.colorcards.tabletop.scene.TabletopScene.ReverseEffect;
import net.minecraft.core.Direction;
import org.junit.Test;

import static org.junit.Assert.*;

public class TurnArrowsTest {
    @Test
    public void sweepFollowsNewDirectionAndFinishesAtTheActualChairEvenOnABonusTurn() {
        for (var front : Direction.Plane.HORIZONTAL) {
            var layout = TabletopLayout.forFacing(front);
            var origin = layout.discard().anchor().base();
            for (boolean clockwise : new boolean[]{true, false}) {
                for (boolean bonus : new boolean[]{true, false}) {
                    var effect = new ReverseEffect(clockwise, false, 3, 1, .5f, bonus);
                    var chair = layout.hand(effect.arrivalChair());
                    var side = chair.outward();
                    double angle = Math.atan2(side.getStepZ(), side.getStepX());
                    for (int i = 0; i <= 14; i++) {
                        var last = TurnArrows.breeze(origin, clockwise, angle, 0, i).subtract(origin);
                        for (int step = 1; step <= 40; step++) {
                            var next = TurnArrows.breeze(origin, clockwise, angle, step / 40f, i).subtract(origin);
                            double change = last.x * next.z - last.z * next.x;
                            assertTrue((clockwise ? change : -change) >= -1e-7);
                            last = next;
                        }
                        assertEquals(0, last.add(origin).distanceTo(layout.hand(bonus ? 3 : 1).offset(0, .21, .19)), 1e-5);
                    }
                }
            }
        }
    }

    @Test
    public void goldTrimSurvivesReducedDetailAndTheFlashPeaksAtTheDirectionChange() {
        assertEquals(0, TurnArrows.crossing(.30f), 0);
        assertEquals(1, TurnArrows.crossing(.50f), 0);
        assertEquals(0, TurnArrows.crossing(.70f), 0);
        var layout = TabletopLayout.forFacing(Direction.NORTH);
        var pose = new PoseStack();
        var frame = pose.last();
        for (boolean clockwise : new boolean[]{false, true}) {
            for (int pile : new int[]{1, 160}) {
                for (int step = 0; step <= 40; step++) {
                    var reverse = new ReverseEffect(clockwise, false, 3, 1, step / 40f, clockwise);
                    var basic = new Probe();
                    var full = new Probe();
                    TurnArrows.draw(layout, reverse, pile, false, pose, basic, 0, 0);
                    TurnArrows.draw(layout, reverse, pile, true, pose, full, 0, 0);
                    assertSame(frame, pose.last());
                    if (step == 0 || step == 40) {
                        assertEquals(0, basic.vertices + full.vertices);
                        continue;
                    }
                    assertTrue(basic.gold && basic.green && basic.orange);
                    assertTrue(basic.litFromAbove);
                    assertTrue(full.vertices > basic.vertices);
                    if (step == 20) assertTrue(full.flashes > 0);
                }
            }
        }
    }

    private static final class Probe implements VertexConsumer {
        int vertices;
        int flashes;
        boolean gold, green, orange;
        boolean litFromAbove = true;

        @Override public VertexConsumer vertex(double x, double y, double z) {
            assertTrue(y >= .9375 && y < 1.75);
            assertTrue(Math.abs(x - .5) < 1.5 && Math.abs(z - .5) < 1.5);
            vertices++;
            return this;
        }
        @Override public VertexConsumer color(int r, int g, int b, int a) {
            int rgb = r << 16 | g << 8 | b;
            gold |= rgb == 0xFFBC32;
            green |= rgb == 0x0A824C;
            orange |= rgb == 0xD44113;
            if (rgb == 0xFFFFED) flashes++;
            return this;
        }
        @Override public VertexConsumer normal(float x, float y, float z) {
            litFromAbove &= y > .99;
            return this;
        }
        @Override public VertexConsumer uv(float u, float v) { return this; }
        @Override public VertexConsumer overlayCoords(int u, int v) { return this; }
        @Override public VertexConsumer uv2(int u, int v) { return this; }
        @Override public void endVertex() {}
        @Override public void defaultColor(int r, int g, int b, int a) {}
        @Override public void unsetDefaultColor() {}
    }
}
