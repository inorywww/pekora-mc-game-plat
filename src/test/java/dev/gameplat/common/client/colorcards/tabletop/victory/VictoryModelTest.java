package dev.gameplat.common.client.colorcards.tabletop.victory;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.gameplat.common.client.colorcards.tabletop.layout.PileProfile;
import dev.gameplat.common.client.colorcards.tabletop.layout.TabletopLayout;
import net.minecraft.core.Direction;
import org.junit.Test;

import static dev.gameplat.common.client.colorcards.tabletop.animation.VictoryTiming.LAND;
import static org.junit.Assert.*;

public class VictoryModelTest {
    private static final TabletopLayout TABLE = TabletopLayout.forFacing(Direction.NORTH);

    @Test
    public void fourColorsLeaveTheActualTopAndRiseIntoFoldedStrips() {
        for (int size : new int[]{1, 124}) {
            var top = draw(TABLE, 0, size, 0, false, false);
            assertEquals(15, top.strips);
            assertEquals(TABLE.discard().anchor().base().y + PileProfile.of(size).height() + .013, top.bottom, .0001);
            var flight = draw(TABLE, 0, size, .17f, true, false);
            assertEquals(15, flight.strips);
            assertTrue(flight.high > top.high + .26);
        }
    }

    @Test
    public void crownSettlesInFrontOfThePhysicalChairAndBouncesOnce() {
        assertTrue(PaperCrown.height(.4) > PaperCrown.height(.49));
        assertEquals(.254, PaperCrown.height(LAND), 1e-6);
        assertTrue(PaperCrown.height(LAND + .08) > .31);
        assertEquals(.254, PaperCrown.height(.73), 1e-6);
        for (var front : Direction.Plane.HORIZONTAL) {
            var layout = TabletopLayout.forFacing(front);
            for (int chair = 0; chair < 4; chair++) {
                // 烟花淡出后只剩皇冠。四周都有冠尖，即使实椅上没有角色也能确认赢家。
                var crown = draw(layout, chair, 2, .97f, false, false);
                var expected = layout.hand(chair).offset(0, .28, .254);
                assertEquals(15, crown.strips);
                assertEquals(expected.x, (crown.left + crown.right) / 2, .0001);
                assertEquals(expected.z, (crown.front + crown.back) / 2, .0001);
                assertEquals(expected.y, crown.bottom, .0001);
                assertEquals(.304, crown.high - crown.bottom, .0001);
                assertTrue(crown.right - crown.left > .56 && crown.back - crown.front > .56);
            }
        }
    }

    @Test
    public void fireworksStartTogetherAndOnlyTheWinnerLightsTheirTableEdge() {
        var fireworks = new Probe();
        var mesh = new PaperMesh(new PoseStack().last(), fireworks, 0);
        PaperFireworks.draw(mesh, TABLE.hand(0), LAND - .001, true);
        assertEquals(0, fireworks.count);
        PaperFireworks.draw(mesh, TABLE.hand(0), LAND + .10, false);
        assertEquals(15, fireworks.strips);
        var ordinary = draw(TABLE, 0, 8, .66f, false, false);
        var full = draw(TABLE, 0, 8, .66f, true, false);
        var own = draw(TABLE, 0, 8, .66f, true, true);
        assertTrue(full.count > ordinary.count);
        assertTrue(full.front > -.8);
        assertEquals(.5 - .9375 - .43, own.front, .0001);
        assertTrue(own.count > full.count);
    }

    @Test
    public void allFramesFitAndTheLastFrameLeavesNoVertices() {
        for (int chair = 0; chair < 4; chair++) {
            for (int size : new int[]{1, 124}) {
                for (int i = 0; i < 100; i++) {
                    var frame = draw(TABLE, chair, size, i / 100f, true, true);
                    assertTrue(frame.count > 0);
                    assertEquals(0, frame.count % 4);
                }
            }
        }
        assertEquals(0, draw(TABLE, 1, 124, 1, true, true).count);
        assertEquals(0, draw(TABLE, -1, 4, .5f, true, true).count);
    }

    private static Probe draw(TabletopLayout layout, int chair, int size, float t, boolean decorate, boolean own) {
        var probe = new Probe();
        VictoryModel.draw(layout, chair, size, t, decorate, own, new PoseStack().last(), probe, 0);
        return probe;
    }

    private static final class Probe implements VertexConsumer {
        int count, strips;
        double bottom = 2, high, left = 2, right = -1, front = 2, back = -1;

        @Override public VertexConsumer vertex(double x, double y, double z) {
            if (!(x >= -1 && x <= 2 && z >= -1 && z <= 2 && y >= .939 && y <= 1.75)) {
                fail("胜利演出越界 " + x + ", " + y + ", " + z);
            }
            left = Math.min(left, x);
            right = Math.max(right, x);
            front = Math.min(front, z);
            back = Math.max(back, z);
            bottom = Math.min(bottom, y);
            high = Math.max(high, y);
            count++;
            return this;
        }

        @Override public VertexConsumer color(int r, int g, int b, int a) {
            for (int i = 0; i < 4; i++) {
                if ((r << 16 | g << 8 | b) == PaperMesh.color(i)) strips |= 1 << i;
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
