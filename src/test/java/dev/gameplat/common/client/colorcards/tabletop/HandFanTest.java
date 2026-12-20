package dev.gameplat.common.client.colorcards.tabletop;

import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexFormat;
import dev.gameplat.common.client.colorcards.CardTextures;
import dev.gameplat.common.game.colorcards.ColorCardsTabletop.Hand;
import net.minecraft.core.Direction;
import org.joml.Vector3f;
import org.junit.Test;

import java.util.Optional;
import java.util.UUID;

import static dev.gameplat.common.client.colorcards.tabletop.TabletopLayout.*;
import static org.junit.Assert.*;

public class HandFanTest {
    @Test
    public void onlyCurrentOperatorHidesTheRowEvenWhenChairAndCountStayTheSame() {
        var owner = new UUID(0, 1);
        var replacement = new UUID(0, 2);
        var spectator = new UUID(0, 3);
        var before = new Hand(10, 3, Optional.of(owner), 13);
        var vacant = new Hand(10, 3, Optional.empty(), 13);
        var after = new Hand(10, 3, Optional.of(replacement), 13);
        assertTrue(HandFan.forViewer(before, new UUID(0, 1)).isEmpty());
        assertEquals(12, HandFan.forViewer(before, replacement).size());
        for (var viewer : new UUID[]{owner, replacement, spectator}) {
            assertEquals(12, HandFan.forViewer(vacant, viewer).size());
        }
        assertEquals(12, HandFan.forViewer(after, owner).size());
        assertEquals(12, HandFan.forViewer(after, spectator).size());
        assertTrue(HandFan.forViewer(after, replacement).isEmpty());
        assertEquals(13, after.count());
    }

    @Test
    public void centeredSpacingCompressesOnlyAfterSevenAndCapsAtTwelve() {
        assertThrows(IllegalArgumentException.class, () -> HandFan.forCount(-1));
        double previous = 0.16;
        for (int count = 0; count <= 122; count++) {
            var fan = HandFan.forCount(count);
            assertEquals(Math.min(count, 12), fan.size());
            for (int i = 0; i < fan.size(); i++) {
                var card = fan.get(i);
                var other = fan.get(fan.size() - 1 - i);
                assertEquals(-other.right(), card.right(), 1e-6);
                assertEquals(-other.roll(), card.roll(), 1e-6);
                if (i == 0) continue;
                double step = card.right() - fan.get(i - 1).right();
                assertTrue(step > 0 && step < CARD_WIDTH);
                if (count <= 7) assertEquals(0.16, step, 1e-6);
                if (count > 7 && count <= 12) assertTrue(step < previous);
            }
            if (count >= 2) previous = fan.get(1).right() - fan.get(0).right();
            if (count > 12) assertSame(HandFan.forCount(12), fan);
        }
    }

    @Test
    public void transformedCornersStayInSeparateSeatStripsForEveryFacingAndSeatSubset() {
        for (var front : Direction.Plane.HORIZONTAL) {
            var layout = forFacing(front);
            for (int mask = 0; mask < 16; mask++) {
                if (Integer.bitCount(mask) < 2) continue;
                for (int chair = 0; chair < 4; chair++) {
                    if ((mask & (1 << chair)) == 0) continue;
                    for (int count = 1; count <= 13; count++) {
                        verifyStrip(layout.hand(chair), count);
                    }
                }
            }
        }
    }

    private void verifyStrip(Anchor anchor, int count) {
        var side = anchor.outward();
        var outward = new Vector3f(side.getStepX(), 0, side.getStepZ());
        var right = new Vector3f(outward.z, 0, -outward.x);
        double previousMax = Double.NEGATIVE_INFINITY;
        for (var placement : HandFan.forCount(count)) {
            var pose = new PoseStack();
            placement.apply(pose, anchor);
            var matrix = pose.last().pose();
            var normal = matrix.transformDirection(new Vector3f(0, 0, 1));
            assertTrue(normal.dot(outward) > 0.98 && normal.y > 0);
            double floor = Double.POSITIVE_INFINITY;
            double max = Double.NEGATIVE_INFINITY;
            for (int i = 0; i < 8; i++) {
                var point = matrix.transformPosition(new Vector3f(
                        (float) CARD_WIDTH * ((i & 1) - 0.5f),
                        (float) CARD_HEIGHT * ((i >> 1 & 1) - 0.5f),
                        PileProfile.of(1).height() * (i >> 2)));
                floor = Math.min(floor, point.y);
                assertTrue(point.y < 1.5);
                assertTrue(point.dot(normal) > previousMax + 0.001);
                max = Math.max(max, point.dot(normal));
                point.sub(0.5f, 0, 0.5f);
                // 与模型测试覆盖的预留区一致，径向下限 0.8125 大于横向上限 0.75。
                assertTrue(Math.abs(point.dot(right)) <= 0.75);
                assertTrue(Math.abs(point.dot(outward) - 15.0 / 16) <= 0.125);
            }
            assertEquals(anchor.base().y, floor, 1e-6);
            previousMax = max;
        }
    }

    @Test
    public void bothSidesUseBackAndWindOutward() {
        for (boolean custom : new boolean[]{false, true}) {
            var builder = new BufferBuilder(2048);
            builder.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.NEW_ENTITY);
            var texture = CardTextures.backLocation();
            ThinCardModel.drawHandBack(new PoseStack(), image -> {
                if (!image.getNamespace().equals("minecraft")) assertEquals(texture, image);
                return builder;
            }, 0, 0, custom ? Optional.of(texture) : Optional.empty());
            var mesh = builder.end();
            try {
                var bytes = mesh.vertexBuffer();
                int stride = DefaultVertexFormat.NEW_ENTITY.getVertexSize();
                double front = 0, back = 0;
                for (int i = 0; i < mesh.drawState().vertexCount(); i += 4) {
                    int offset = i * stride;
                    var a = vertex(bytes, offset);
                    var b = vertex(bytes, offset + stride);
                    var c = vertex(bytes, offset + 2 * stride);
                    float z = b.sub(a).cross(c.sub(a)).z;
                    if (z > 0) front += z;
                    if (z < 0) back -= z;
                }
                assertEquals(CARD_WIDTH * CARD_HEIGHT, front, 1e-6);
                assertEquals(front, back, 1e-6);
                assertEquals((custom ? 6 : 14) * 4, mesh.drawState().vertexCount());
            } finally {
                mesh.release();
            }
        }
    }

    private static Vector3f vertex(java.nio.ByteBuffer bytes, int offset) {
        return new Vector3f(bytes.getFloat(offset), bytes.getFloat(offset + 4), bytes.getFloat(offset + 8));
    }
}
