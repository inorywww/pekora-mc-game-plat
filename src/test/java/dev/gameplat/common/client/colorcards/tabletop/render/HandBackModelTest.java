package dev.gameplat.common.client.colorcards.tabletop.render;

import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexFormat;
import dev.gameplat.common.client.colorcards.card.CardTextures;
import dev.gameplat.common.client.colorcards.tabletop.layout.HandFan;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import org.joml.Vector3f;
import org.junit.Test;

import java.util.ArrayList;
import java.util.Optional;

import static dev.gameplat.common.client.colorcards.tabletop.layout.TabletopLayout.*;
import static org.junit.Assert.*;

public class HandBackModelTest {
    @Test
    public void hiddenAndBackWindOutwardEvenWithoutTextures() {
        for (boolean custom : new boolean[]{false, true}) {
            var builder = new BufferBuilder(2048);
            builder.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.NEW_ENTITY);
            ThinCardModel.drawHidden(new PoseStack(), image -> builder, 0, 0,
                    custom ? Optional.of(CardTextures.hiddenLocation()) : Optional.empty(),
                    custom ? Optional.of(CardTextures.backLocation()) : Optional.empty(), false);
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

    @Test
    public void everySeatShowsWatermarkToHolderAndGinghamToCenter() {
        for (var front : Direction.Plane.HORIZONTAL) {
            for (int chair = 0; chair < 4; chair++) {
                var anchor = forFacing(front).hand(chair);
                var outward = new Vector3f(anchor.outward().getStepX(), 0, anchor.outward().getStepZ());
                var pose = new PoseStack();
                HandFan.forCount(7).get(0).apply(pose, anchor);
                var builder = new BufferBuilder(2048);
                builder.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.NEW_ENTITY);
                var textures = new ArrayList<ResourceLocation>();
                ThinCardModel.drawHidden(pose, image -> {
                    if (!image.getNamespace().equals("minecraft")) textures.add(image);
                    return builder;
                }, 0, 0, Optional.of(CardTextures.hiddenLocation()), Optional.of(CardTextures.backLocation()), false);
                var mesh = builder.end();
                try {
                    assertEquals(2, textures.size());
                    var bytes = mesh.vertexBuffer();
                    int stride = DefaultVertexFormat.NEW_ENTITY.getVertexSize();
                    for (int i = 0; i < 2; i++) {
                        int offset = (16 + i * 4) * stride;
                        var a = vertex(bytes, offset);
                        var normal = vertex(bytes, offset + stride).sub(a)
                                .cross(vertex(bytes, offset + 2 * stride).sub(a)).normalize();
                        float side = normal.dot(outward);
                        assertTrue(Math.abs(side) > .99f);
                        assertEquals(side > 0 ? CardTextures.hiddenLocation() : CardTextures.backLocation(), textures.get(i));
                    }
                } finally {
                    mesh.release();
                }
            }
        }
    }

    @Test
    public void missingWatermarkIsCreamBothStandingAndInFlight() {
        for (boolean flying : new boolean[]{false, true}) {
            var builder = new BufferBuilder(2048);
            builder.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.NEW_ENTITY);
            ThinCardModel.drawHidden(new PoseStack(), image -> builder, 0, 0, Optional.empty(),
                    Optional.of(CardTextures.backLocation()), flying);
            var mesh = builder.end();
            try {
                // 四组侧壁后，两面按负 Z、正 Z 输出。缺失面的最后一块是奶油白填充。
                int index = flying ? 32 : 36;
                int offset = index * DefaultVertexFormat.NEW_ENTITY.getVertexSize() + 12;
                var bytes = mesh.vertexBuffer();
                assertEquals(255, bytes.get(offset) & 255);
                assertEquals(244, bytes.get(offset + 1) & 255);
                assertEquals(222, bytes.get(offset + 2) & 255);
            } finally {
                mesh.release();
            }
        }
    }

    private static Vector3f vertex(java.nio.ByteBuffer bytes, int offset) {
        return new Vector3f(bytes.getFloat(offset), bytes.getFloat(offset + 4), bytes.getFloat(offset + 8));
    }
}
