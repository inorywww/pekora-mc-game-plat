package dev.gameplat.common.client.colorcards.tabletop.effects;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.gameplat.common.client.colorcards.tabletop.layout.TabletopLayout;
import dev.gameplat.engine.games.colorcards.card.CardColor;
import net.minecraft.core.Direction;
import org.junit.Test;

import java.util.List;

import static dev.gameplat.engine.games.colorcards.card.CardColor.*;
import static org.junit.Assert.*;

public class ColorBloomTest {
    private static final List<CardColor> COLORS = List.of(RED, YELLOW, BLUE, GREEN);

    @Test
    public void confirmedColorSpreadsFromTheCardToAllFourSidesWithoutLingering() {
        assertEquals(0, sample(NONE, .5f).vertices);
        for (var color : COLORS) {
            assertEquals(0, sample(color, 0).vertices);
            var start = sample(color, .10f);
            assertTrue(start.vertices > 0 && start.edge < .75);
            var peak = sample(color, .50f);
            assertEquals(15, peak.sides);
            assertEquals(15, peak.corners);
            assertEquals(15, peak.motifs);
            assertTrue(sample(color, .93f).opacity < peak.opacity / 3);
            assertEquals(0, sample(color, 1).vertices);
        }
    }

    @Test
    public void samplingDoesNotDependOnTheFrameRateOrOnPreviousColors() {
        for (var color : COLORS) {
            long skipped = sample(color, .65f).shape;
            for (int step = 1; step < 40; step++) {
                var view = sample(color, step / 40f);
                assertTrue(view.vertices < 9_000);
                if (step == 26) assertEquals(skipped, view.shape);
            }
        }
    }

    private static Probe sample(CardColor color, float t) {
        var layout = TabletopLayout.forFacing(Direction.NORTH);
        var pose = new PoseStack();
        var frame = pose.last();
        var view = new Probe(switch (color) {
            case RED -> 0xFF7631;     // 火舌
            case YELLOW -> 0xFFDB48;  // 麦穗
            case BLUE -> 0x52D9FF;    // 飞溅水滴
            case GREEN -> 0x8EE54C;   // 四叶草
            case NONE -> 0;
        });
        ColorBloom.draw(layout, color, t, pose, view, 0, 0);
        assertSame(frame, pose.last());
        return view;
    }

    private static final class Probe implements VertexConsumer {
        final int motif;
        int vertices, opacity, sides, corners, motifs, quadrant;
        double edge;
        long shape;

        Probe(int motif) {
            this.motif = motif;
        }

        @Override public VertexConsumer vertex(double x, double y, double z) {
            double dx = x - .5, dz = z - .5;
            edge = Math.max(edge, Math.max(Math.abs(dx), Math.abs(dz)));
            assertTrue(y >= .9375 && y < 1.75 && edge < 1.5);
            quadrant = 1 << ((dx < 0 ? 1 : 0) + (dz < 0 ? 2 : 0));
            if (y > 1.27 && Math.min(Math.abs(dx), Math.abs(dz)) > .3) corners |= quadrant;
            if (Math.abs(dx) > 1.30) sides |= dx < 0 ? 1 : 2;
            if (Math.abs(dz) > 1.30) sides |= dz < 0 ? 4 : 8;
            shape = 31 * shape + Double.hashCode(x) + 3L * Double.hashCode(y) + 7L * Double.hashCode(z);
            vertices++;
            return this;
        }

        @Override public VertexConsumer color(int r, int g, int b, int a) {
            if ((r << 16 | g << 8 | b) == motif && a > 128) motifs |= quadrant;
            opacity = Math.max(opacity, a);
            return this;
        }

        @Override public VertexConsumer uv(float u, float v) { return this; }
        @Override public VertexConsumer overlayCoords(int u, int v) { return this; }
        @Override public VertexConsumer uv2(int u, int v) {
            assertEquals(240, u);
            assertEquals(240, v);
            return this;
        }
        @Override public VertexConsumer normal(float x, float y, float z) {
            assertEquals(1, y, .001);
            return this;
        }
        @Override public void endVertex() {}
        @Override public void defaultColor(int r, int g, int b, int a) {}
        @Override public void unsetDefaultColor() {}
    }
}
