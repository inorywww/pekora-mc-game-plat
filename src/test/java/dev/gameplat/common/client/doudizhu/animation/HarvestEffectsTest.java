package dev.gameplat.common.client.doudizhu.animation;

import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexFormat;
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

    private record Mesh(int count, float left, float right, float peak, float front) {}

    private static Mesh draw(PlayKind kind, Spring spring, float t, ParticleStatus amount) {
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
        new HarvestEffects(pose, builder, 0, 0, amount).draw(frame, BOARD, 0);
        assertTrue(pose.clear());
        var mesh = builder.end();
        try {
            int vertices = mesh.drawState().vertexCount();
            assertTrue(vertices > 0 && vertices % 4 == 0);
            var bytes = mesh.vertexBuffer();
            float left = 2, right = -2, peak = 0, front = -2;
            for (int i = 0; i < vertices; i++) {
                int offset = i * DefaultVertexFormat.NEW_ENTITY.getVertexSize();
                float x = bytes.getFloat(offset), y = bytes.getFloat(offset + 4), z = bytes.getFloat(offset + 8);
                assertTrue(Math.abs(x) < 1.5 && Math.abs(y) < 1.5);
                assertTrue(z > 0 && z < .5);
                left = Math.min(left, x);
                right = Math.max(right, x);
                peak = Math.max(peak, z);
                front = Math.max(front, y);
            }
            return new Mesh(vertices, left, right, peak, front);
        } finally {
            mesh.release();
        }
    }

    @Test
    public void wheatAndPairsSweepAcrossTheRowEvenAtMinimumParticles() {
        for (var kind : List.of(STRAIGHT, PAIR_STRAIGHT)) {
            var start = draw(kind, Spring.NONE, .28f, MINIMAL);
            var end = draw(kind, Spring.NONE, .89f, MINIMAL);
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
            assertTrue(plane.peak > .30f);
            assertTrue(plane.count >= 4 * 4 && plane.count < draw(kind, Spring.NONE, .6f, ALL).count);
            assertTrue(draw(kind, Spring.NONE, .86f, MINIMAL).left > 0);
        }
    }

    @Test
    public void fuseExplodesLocallyAndBothBombsCanShareTheSpringWindow() {
        var fuse = draw(BOMB, Spring.NONE, .25f, ALL);
        assertTrue(fuse.peak < .1);
        for (var kind : List.of(BOMB, ROCKET)) {
            var low = draw(kind, Spring.NONE, .72f, MINIMAL);
            var medium = draw(kind, Spring.NONE, .72f, DECREASED);
            var full = draw(kind, Spring.NONE, .72f, ALL);
            assertTrue(low.peak > .25 && low.front < 0);
            assertTrue(low.count < medium.count && medium.count < full.count);
            for (var spring : List.of(Spring.SPRING, Spring.COUNTER_SPRING)) {
                var combined = draw(kind, spring, .72f, MINIMAL);
                assertTrue(combined.count > low.count && combined.front > 1);
                assertEquals(low.peak, combined.peak, 1e-6);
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
