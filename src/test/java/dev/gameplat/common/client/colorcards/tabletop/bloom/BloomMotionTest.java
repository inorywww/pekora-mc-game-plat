package dev.gameplat.common.client.colorcards.tabletop.bloom;

import dev.gameplat.engine.games.colorcards.card.CardColor;
import net.minecraft.world.phys.Vec3;
import org.junit.Test;

import java.util.ArrayList;
import java.util.List;

import static dev.gameplat.engine.games.colorcards.card.CardColor.*;
import static org.junit.Assert.*;

/** 直接采样未着色的轨迹，避免只验证贴图和调色板。 */
public class BloomMotionTest {
    @Test
    public void leavesUnfurlFromStationaryNodesOnlyAfterTheStemArrives() {
        Vec3 root = null;
        double length = 0;
        for (int ms = 100; ms <= 310; ms++) {
            var leaves = sample(GREEN, ms / 800f).leaves;
            if (leaves.isEmpty()) continue;
            var first = leaves.get(0);
            if (root == null) root = first.root;
            assertTrue(root.distanceTo(first.root) < .0001);
            assertTrue(first.size >= length && first.size - length < .008);
            length = first.size;
        }
        assertEquals(.142, length, .001);
        assertEquals(0, sample(GREEN, .4f).icons.size());
        assertEquals(4, sample(GREEN, .8f).icons.size());
    }

    @Test
    public void fallingDropBreaksIntoACrownAndTwoSuccessiveRipples() {
        assertTrue(sample(BLUE, .14f).icons.get(0).y > sample(BLUE, .33f).icons.get(0).y);
        assertEquals(0, sample(BLUE, .39f).rings);
        var impact = sample(BLUE, .50f);
        assertTrue(impact.faces > 0 && impact.icons.size() > 10);
        assertEquals(2, impact.rings);
        assertEquals(4, sample(BLUE, .68f).rings);
        assertEquals(0, sample(BLUE, .93f).faces);
    }

    @Test
    public void sunCrossesTheTableInRowsAndEmbersBounceOnce() {
        var early = sample(YELLOW, .28f);
        var late = sample(YELLOW, .69f);
        assertTrue(early.wheat.size() > 0 && early.wheat.size() < late.wheat.size());
        assertTrue(early.wheat.stream().allMatch(p -> p.x < 0));
        assertTrue(late.wheat.stream().anyMatch(p -> p.x > 0));
        assertTrue(sample(RED, .14f).icons.isEmpty());
        assertTrue(sample(RED, .41f).icons.get(0).y > sample(RED, .22f).icons.get(0).y);
        double low = sample(RED, .765f).sparks.get(0).y;
        assertTrue(sample(RED, .55f).sparks.get(0).y > low);
        assertTrue(sample(RED, .86f).sparks.get(0).y > low);
        assertTrue(sample(RED, .97f).sparks.isEmpty());
    }

    private static Motion sample(CardColor color, float t) {
        var motion = new Motion();
        motion.paint(color, t, .11);
        return motion;
    }

    private record Leaf(Vec3 root, double size) {}

    private static final class Motion implements BloomCanvas {
        final List<Leaf> leaves = new ArrayList<>();
        final List<Vec3> icons = new ArrayList<>(), wheat = new ArrayList<>(), sparks = new ArrayList<>();
        int faces, rings;

        @Override public void glow(Vec3 at, double radius, int argb) {}
        @Override public void ring(Vec3 at, double radius, double width, int argb) { rings++; }
        @Override public void spark(Vec3 at, double size, int argb) { sparks.add(at); }
        @Override public void leaf(Vec3 at, double angle, double size, int argb) {
            var root = at.subtract(BloomCanvas.polar(size, 0, angle));
            if (root.horizontalDistance() > .2) leaves.add(new Leaf(root, size));
        }
        @Override public void face(Vec3 a, Vec3 b, Vec3 c, Vec3 d, int start, int end) { faces++; }
        @Override public void icon(Icon icon, Vec3 at, double angle, double tilt, double size, float phase) {
            if (size > 0) icons.add(at);
        }
        @Override public void wheat(Vec3 root, double angle, double bend, double height) { wheat.add(root); }
    }
}
