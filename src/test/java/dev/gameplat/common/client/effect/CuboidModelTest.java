package dev.gameplat.common.client.effect;

import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexFormat;
import org.joml.Vector3f;
import org.joml.Vector3i;
import org.junit.Test;

import java.io.StringReader;
import java.nio.ByteBuffer;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;

import static org.junit.Assert.*;

public class CuboidModelTest {
    private static final String BOX = """
            {"from":[-0.5,0,-0.5],"to":[0.5,1,0.5],"color":"C86432"}
            """;
    private static final int STRIDE = DefaultVertexFormat.NEW_ENTITY.getVertexSize();

    private static CuboidModel model(String boxes) {
        return CuboidModel.read(new StringReader("{\"cuboids\":[" + boxes + "]}"));
    }

    @Test
    public void acceptsBoundaryCoordinatesButCapsTheNumberOfBakedBoxes() {
        assertNotNull(model(String.join(",", Collections.nCopies(128, BOX))));
        assertThrows(IllegalArgumentException.class, () -> model(""));
        assertThrows(IllegalArgumentException.class, () -> model(String.join(",", Collections.nCopies(129, BOX))));
    }

    @Test
    public void rejectsWrongContainerTypesAndImplicitGsonConversions() {
        for (String json : List.of("null", "[]", "{}", "{\"cuboids\":{}}", "{\"cuboids\":[false]}")) {
            assertThrows(json, IllegalArgumentException.class, () -> CuboidModel.read(new StringReader(json)));
        }
        for (String value : List.of("\"1\"", "[1]", "true", "null")) {
            assertThrows(value, IllegalArgumentException.class, () -> model(BOX.replace(",1,", "," + value + ",")));
        }
        for (String value : List.of("123456", "[\"C86432\"]", "false", "null")) {
            assertThrows(value, IllegalArgumentException.class, () -> model(BOX.replace("\"C86432\"", value)));
        }
    }

    @Test
    public void invalidSecondBoxRejectsTheWholeModel() {
        for (String bad : List.of(
                BOX.replace("[-0.5,0,-0.5]", "[-0.5,0]"),
                BOX.replace("[-0.5,0,-0.5]", "[-0.51,0,0]"),
                BOX.replace("[-0.5,0,-0.5]", "[0,-0.01,0]"),
                BOX.replace("[0.5,1,0.5]", "[0.5,1.01,0.5]"),
                BOX.replace("[0.5,1,0.5]", "[0.5,1,0.51]"),
                BOX.replace("[0.5,1,0.5]", "[0.5,1e400,0.5]"),
                BOX.replace("[0.5,1,0.5]", "[0.5,0,0.5]"),
                BOX.replace("[-0.5,0,-0.5]", "[0.3,0,0]").replace("[0.5,1,0.5]", "[0.2,1,0.5]"),
                BOX.replace("C86432", "#C86432"),
                BOX.replace("C86432", "ZZ0000"))) {
            assertThrows(bad, IllegalArgumentException.class, () -> model(BOX + "," + bad));
        }
    }

    @Test
    public void sixOutwardFacingQuadsKeepTheRootAndFaceShadingAfterTranslation() {
        var model = model(BOX);
        var pose = new PoseStack();
        pose.translate(1, 2, 3);
        var out = new BufferBuilder(1024);
        out.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.NEW_ENTITY);
        model.draw(pose.last(), out, 0, 117);
        var mesh = out.end();
        try {
            assertEquals(24, mesh.drawState().vertexCount());
            var bytes = mesh.vertexBuffer();
            var normals = new HashSet<Vector3i>();
            var shades = new HashSet<Integer>();
            for (int i = 0; i < 24; i += 4) {
                var a = point(bytes, i);
                var normal = point(bytes, i + 1).sub(a).cross(point(bytes, i + 3).sub(a));
                assertEquals(1, normal.length(), 0);
                // 所有顶点相对方块中心都在法向外侧，剔除背面时不会留下缺口。
                for (int j = i; j < i + 4; j++) {
                    assertEquals(.5f, point(bytes, j).sub(1, 2.5f, 3).dot(normal), 0);
                    assertEquals(117, bytes.get(j * STRIDE + 15) & 255);
                }
                normals.add(new Vector3i(Math.round(normal.x), Math.round(normal.y), Math.round(normal.z)));
                int red = bytes.get(i * STRIDE + 12) & 255;
                if (normal.y == 1) assertEquals(200, red);
                else assertTrue(red > 0 && red < 200);
                shades.add(red);
            }
            assertEquals(6, normals.size());
            assertTrue(shades.size() >= 3);
        } finally {
            mesh.release();
        }
    }

    private static Vector3f point(ByteBuffer bytes, int index) {
        int start = index * STRIDE;
        return new Vector3f(bytes.getFloat(start), bytes.getFloat(start + 4), bytes.getFloat(start + 8));
    }

    @Test
    public void transparentInstancesAreSkippedAndExcessOpacityClamps() {
        var out = new BufferBuilder(1024);
        var pose = new PoseStack().last();
        var model = model(BOX);
        out.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.NEW_ENTITY);
        model.draw(pose, out, 0, -1);
        model.draw(pose, out, 0, 0);
        model.draw(pose, out, 0, 256);
        var mesh = out.end();
        try {
            assertEquals(24, mesh.drawState().vertexCount());
            assertEquals(255, mesh.vertexBuffer().get(15) & 255);
        } finally {
            mesh.release();
        }
    }
}
