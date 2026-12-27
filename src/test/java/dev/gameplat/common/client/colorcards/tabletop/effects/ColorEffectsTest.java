package dev.gameplat.common.client.colorcards.tabletop.effects;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.gameplat.common.client.colorcards.tabletop.bloom.BloomAssets;
import dev.gameplat.common.client.colorcards.tabletop.bloom.BloomCanvas;
import dev.gameplat.common.client.colorcards.tabletop.layout.TabletopLayout;
import dev.gameplat.common.client.colorcards.tabletop.scene.TabletopScene.ClearRibbon;
import dev.gameplat.engine.games.colorcards.card.CardColor;
import net.minecraft.core.Direction;
import org.junit.Test;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static dev.gameplat.engine.games.colorcards.card.CardColor.*;
import static org.junit.Assert.*;

public class ColorEffectsTest {
    private static final List<CardColor> COLORS = List.of(RED, YELLOW, BLUE, GREEN);

    @Test
    public void steppedRimClosesAboveTheCornerPinsWithoutCrossingTheWoodEdge() {
        assertEquals(ColorBloom.rim(0), ColorBloom.rim(ColorBloom.STEPS));
        for (int i = 0; i < ColorBloom.STEPS; i++) {
            var from = ColorBloom.rim(i);
            var to = ColorBloom.rim(i + 1);
            assertTrue(from.distanceTo(to) > .08 && from.distanceTo(to) <= .125);
            assertTrue(from.x == to.x || from.z == to.z);
            double outer = Math.max(Math.abs(from.x), Math.abs(from.z));
            double inner = Math.min(Math.abs(from.x), Math.abs(from.z));
            assertTrue(outer <= 22 / 16. && (outer <= 20 / 16. || inner <= 18 / 16.));
            assertTrue(from.y > .75 / 16);
        }
    }

    @Test
    public void fourConfirmedColorsEmitDistinctGeometryWithoutLeakingPoseOrLingeringAtTheEnd() {
        assertEquals(ColorMotif.FLAME, ColorMotif.bloom(BloomCanvas.Icon.FIRE));
        assertEquals(ColorMotif.SUN, ColorMotif.bloom(BloomCanvas.Icon.SUN));
        assertEquals(ColorMotif.WHEAT, ColorMotif.fragment(YELLOW));
        assertEquals(ColorMotif.DROP, ColorMotif.bloom(BloomCanvas.Icon.DROP));
        assertEquals(ColorMotif.DROP, ColorMotif.fragment(BLUE));
        assertEquals(ColorMotif.CLOVER, ColorMotif.bloom(BloomCanvas.Icon.FLOWER));
        assertEquals(ColorMotif.LEAF, ColorMotif.fragment(GREEN));
        for (var front : Direction.Plane.HORIZONTAL) {
            var layout = TabletopLayout.forFacing(front);
            var pose = new PoseStack();
            var original = pose.last();
            Set<Set<Integer>> palettes = new HashSet<>();
            for (var color : COLORS) {
                var out = new Geometry();
                var materials = new ColorBloom.Materials(out, BloomAssets.EMPTY, texture -> {
                    throw new AssertionError("Unexpected texture when assets are missing");
                });
                ColorBloom.draw(layout, 1, color, .5f, pose, materials, 0, 0);
                assertSame(original, pose.last());
                assertTrue(out.highest > 1.27);
                assertTrue(out.radius > 1.3);
                assertTrue(out.colors.contains(ColorEffects.clearTintRgb(color) & 0xFFFFFF));
                assertTrue(palettes.add(out.colors));
                int count = out.vertices;
                ColorBloom.draw(layout, 1, color, 0, pose, materials, 0, 0);
                ColorBloom.draw(layout, 1, color, 1, pose, materials, 0, 0);
                assertEquals(count, out.vertices);
            }
        }
    }

    @Test
    public void windTiersGrowByActualNumberAndTheLargestRollStaysBelowTheFlightCeiling() {
        var pose = new PoseStack();
        var original = pose.last();
        var layout = TabletopLayout.forFacing(Direction.SOUTH);
        var to = layout.discard().anchor().offset(0, 0, .14);
        for (int chair = 0; chair < 4; chair++) {
            var from = layout.hand(chair).offset(0, .06, .20);
            for (var color : COLORS) {
                double previous = 0;
                for (int extra : new int[]{0, 1, 3, 5}) {
                    var wind = ColorVortex.of(extra);
                    var out = new Geometry();
                    for (int i = 0; i <= 20; i++) {
                        float t = i / 20f;
                        wind.draw(from, to, new ClearRibbon(chair, color, t, extra), t, pose, out, 0, 0);
                    }
                    assertSame(original, pose.last());
                    if (extra == 0) assertEquals(0, out.vertices);
                    else assertTrue(out.highest > previous + .075);
                    previous = out.highest;
                }
            }
        }
    }

    /** 直接采样双面色带和像素徽记提交的顶点，覆盖旋转、层叠和缩放后的实际包围范围。 */
    private static final class Geometry implements VertexConsumer {
        int vertices;
        double highest;
        double radius;
        final Set<Integer> colors = new HashSet<>();

        @Override public VertexConsumer vertex(double x, double y, double z) {
            assertTrue(y >= .9375 && y < 1.75);
            assertTrue(Math.abs(x - .5) < 1.5 && Math.abs(z - .5) < 1.5);
            highest = Math.max(highest, y);
            radius = Math.max(radius, Math.max(Math.abs(x - .5), Math.abs(z - .5)));
            vertices++;
            return this;
        }
        @Override public VertexConsumer color(int r, int g, int b, int a) {
            colors.add((r << 16) | (g << 8) | b);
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
