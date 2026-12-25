package dev.gameplat.common.client.doudizhu.animation;

import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.math.Axis;
import dev.gameplat.common.client.doudizhu.PokerMotion;
import dev.gameplat.common.game.doudizhu.network.DoudizhuBoard;
import dev.gameplat.engine.games.doudizhu.round.Settlement.Spring;
import dev.gameplat.engine.games.doudizhu.rules.PlayKind;
import dev.gameplat.engine.games.doudizhu.rules.PlayPattern;
import net.minecraft.client.ParticleStatus;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import org.junit.Test;

import java.util.List;
import java.util.UUID;

import static dev.gameplat.engine.games.doudizhu.cards.Rank.*;
import static dev.gameplat.engine.games.doudizhu.rules.PlayKind.*;
import static net.minecraft.client.ParticleStatus.*;
import static org.junit.Assert.*;

public class HarvestEffectsTest {
    private static DoudizhuBoard.Seat seat(int id, int chair) {
        return new DoudizhuBoard.Seat(id, chair, "Seat", 3, false, false, 1, "", List.of(), false, "SEATED");
    }

    private static final DoudizhuBoard BOARD = new DoudizhuBoard(ResourceLocation.tryParse("minecraft:overworld"),
            BlockPos.ZERO, new UUID(0, 1), new UUID(0, 2), "FINISH", false, 0, 0, 0, 1, 0,
            List.of(), List.of(), List.of(seat(0, 3), seat(1, 0), seat(2, 1)));

    private record Mesh(int count, float left, float right, float peak, float near, float far) {}

    private static Mesh draw(PlayKind kind, Spring spring, float t, ParticleStatus amount) {
        float[] points = vertices(kind, spring, t, amount, 0);
        float left = 2, right = -2, peak = 0, near = 2, far = -2;
        for (int i = 0; i < points.length; i += 3) {
            left = Math.min(left, points[i]);
            right = Math.max(right, points[i]);
            near = Math.min(near, points[i + 1]);
            far = Math.max(far, points[i + 1]);
            peak = Math.max(peak, points[i + 2]);
        }
        return new Mesh(points.length / 3, left, right, peak, near, far);
    }

    private static float[] vertices(PlayKind kind, Spring spring, float t, ParticleStatus amount, int viewerChair) {
        var pattern = switch (kind) {
            case STRAIGHT -> new PlayPattern(kind, ACE, 12);
            case PAIR_STRAIGHT -> new PlayPattern(kind, ACE, 10);
            case AIRPLANE, AIRPLANE_PAIRS, AIRPLANE_SINGLES -> new PlayPattern(kind, ACE, 2);
            case ROCKET -> new PlayPattern(kind, BIG_JOKER, 1);
            default -> new PlayPattern(kind, ACE, 1);
        };
        var frame = new TableAnimation(PokerMotion.Kind.PLAY, 1, t, 1, pattern, List.of(), spring);
        var builder = new BufferBuilder(4096);
        builder.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.NEW_ENTITY);
        var pose = new PoseStack();
        pose.mulPose(Axis.ZP.rotationDegrees(-90 * viewerChair));
        new HarvestEffects(pose, builder, 0, 0, amount).draw(frame, BOARD, viewerChair);
        assertTrue(pose.clear());
        var mesh = builder.end();
        try {
            int vertices = mesh.drawState().vertexCount();
            assertTrue(vertices > 0 && vertices % 4 == 0);
            var bytes = mesh.vertexBuffer();
            float[] points = new float[vertices * 3];
            for (int i = 0; i < vertices; i++) {
                int offset = i * DefaultVertexFormat.NEW_ENTITY.getVertexSize();
                float x = bytes.getFloat(offset), y = bytes.getFloat(offset + 4), z = bytes.getFloat(offset + 8);
                assertTrue(Math.abs(x) < 1.5 && Math.abs(y) < 1.5);
                assertTrue(z > 0 && z < .5);
                points[3 * i] = x;
                points[3 * i + 1] = y;
                points[3 * i + 2] = z;
            }
            return points;
        } finally {
            mesh.release();
        }
    }

    @Test
    public void wheatAndPairsSweepAcrossTheRowEvenAtMinimumParticles() {
        for (var kind : List.of(STRAIGHT, PAIR_STRAIGHT)) {
            var start = draw(kind, Spring.NONE, .28f, MINIMAL);
            var end = draw(kind, Spring.NONE, .89f, MINIMAL);
            int count = kind == STRAIGHT ? 12 : 20;
            float outer = (count - 1) * TableAnimation.spacing(count) * .5f;
            assertEquals(-outer, start.left, .05f);
            assertEquals(outer, end.right, .05f);
            assertTrue(start.near > .18f && end.near > .18f);
            assertTrue(start.right < 0);
            assertTrue(end.left > 0);
            assertEquals(draw(kind, Spring.NONE, .28f, ALL), start);
        }
    }

    @Test
    public void allAirplanesKeepTheirFoldedWingsButShedTrailAtLowerParticleCounts() {
        for (var kind : List.of(AIRPLANE, AIRPLANE_SINGLES, AIRPLANE_PAIRS)) {
            assertTrue(draw(kind, Spring.NONE, .32f, MINIMAL).right < 0);
            var plane = draw(kind, Spring.NONE, .6f, MINIMAL);
            assertTrue(plane.peak > .30f && plane.near < .18f && plane.far > .18f);
            assertTrue(plane.count >= 4 * 4 && plane.count < draw(kind, Spring.NONE, .6f, ALL).count);
            assertTrue(draw(kind, Spring.NONE, .86f, MINIMAL).left > 0);
        }
    }

    @Test
    public void fuseExplodesLocallyAndBothBombsCanShareTheSpringWindow() {
        var fuse = draw(BOMB, Spring.NONE, .25f, ALL);
        assertTrue(fuse.peak < .1 && fuse.near > .18f);
        for (var kind : List.of(BOMB, ROCKET)) {
            var low = draw(kind, Spring.NONE, .72f, MINIMAL);
            var medium = draw(kind, Spring.NONE, .72f, DECREASED);
            var full = draw(kind, Spring.NONE, .72f, ALL);
            assertTrue(low.peak > .25 && low.near < 0 && low.far > 0);
            assertTrue(low.count < medium.count && medium.count < full.count);
            for (var spring : List.of(Spring.SPRING, Spring.COUNTER_SPRING)) {
                var combined = draw(kind, spring, .72f, MINIMAL);
                assertTrue(combined.count > low.count && combined.far > 1);
                assertEquals(low.peak, combined.peak, 1e-6);
            }
        }
    }

    @Test
    public void bothSpringsStayOnTheSamePhysicalEdgesForAllViewingDirections() {
        // 单张没有额外牌型动效，能单独比较桌缘花麦的世界坐标。
        for (var spring : List.of(Spring.SPRING, Spring.COUNTER_SPRING)) {
            float[] expected = vertices(SINGLE, spring, .47f, ALL, 0);
            for (int chair = 1; chair < 4; chair++) {
                assertArrayEquals(expected, vertices(SINGLE, spring, .47f, ALL, chair), 1e-5f);
            }
        }
    }

    @Test
    public void counterSpringBeginsAtBothFarmerChairsAndWrapsAcrossZero() {
        assertEquals(0, HarvestEffects.counterDelay(BOARD, 0), 1e-6);
        assertEquals(0, HarvestEffects.counterDelay(BOARD, 1), 1e-6);
        assertTrue(HarvestEffects.counterDelay(BOARD, 3) > .15);
        assertEquals(HarvestEffects.counterDelay(BOARD, -.4f), HarvestEffects.counterDelay(BOARD, 3.6f), 1e-6);
    }
}
