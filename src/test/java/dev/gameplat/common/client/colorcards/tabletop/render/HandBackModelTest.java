package dev.gameplat.common.client.colorcards.tabletop.render;

import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexFormat;
import dev.gameplat.common.client.colorcards.card.CardTextures;
import org.joml.Vector3f;
import org.junit.Test;

import java.util.Optional;

import static dev.gameplat.common.client.colorcards.tabletop.layout.TabletopLayout.*;
import static org.junit.Assert.*;

public class HandBackModelTest {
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
