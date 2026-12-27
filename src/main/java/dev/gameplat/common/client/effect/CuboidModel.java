package dev.gameplat.common.client.effect;

import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.LightTexture;

import java.io.Reader;
import java.util.ArrayList;
import java.util.List;

/** 预烘焙单色方块网格。模型以底部中心为原点、高度归一化，变换和播放节奏由使用者提供。 */
public final class CuboidModel {
    // 顶点编号的低三位分别表示 x、y、z 取上界。各面从外看按逆时针排列。
    private static final int[][] FACES = {
            {4, 5, 7, 6}, {1, 0, 2, 3}, {0, 4, 6, 2}, {5, 1, 3, 7}, {6, 7, 3, 2}, {0, 1, 5, 4}
    };
    private static final int[] SHADE = {96, 96, 79, 79, 100, 64};
    private record Point(float x, float y, float z, int rgb) {}

    private final List<Point> points;

    private CuboidModel(List<Point> points) {
        this.points = List.copyOf(points);
    }

    public static CuboidModel read(Reader reader) {
        var root = JsonParser.parseReader(reader);
        var entries = root.isJsonObject() ? root.getAsJsonObject().get("cuboids") : null;
        if (entries == null || !entries.isJsonArray()) throw new IllegalArgumentException("Expected cuboids array");
        var boxes = entries.getAsJsonArray();
        if (boxes.size() < 1 || boxes.size() > 128) {
            throw new IllegalArgumentException("Expected 1-128 cuboids");
        }
        var points = new ArrayList<Point>(boxes.size() * 24);
        for (var element : boxes) {
            if (!element.isJsonObject()) throw new IllegalArgumentException("Expected cuboid object");
            var box = element.getAsJsonObject();
            float[] lo = corner(box.get("from")), hi = corner(box.get("to"));
            for (int i = 0; i < 3; i++) {
                if (lo[i] >= hi[i]) throw new IllegalArgumentException("Invalid cuboid extents");
            }
            var color = box.get("color");
            if (color == null || !color.isJsonPrimitive() || !color.getAsJsonPrimitive().isString()
                    || !color.getAsString().matches("[0-9a-fA-F]{6}")) {
                throw new IllegalArgumentException("Expected RRGGBB");
            }
            int rgb = Integer.parseInt(color.getAsString(), 16);
            for (int face = 0; face < FACES.length; face++) {
                int shade = shade(rgb, SHADE[face]);
                for (int i : FACES[face]) {
                    points.add(new Point((i & 1) == 0 ? lo[0] : hi[0], (i & 2) == 0 ? lo[1] : hi[1],
                            (i & 4) == 0 ? lo[2] : hi[2], shade));
                }
            }
        }
        return new CuboidModel(points);
    }

    private static float[] corner(JsonElement point) {
        if (point == null || !point.isJsonArray() || point.getAsJsonArray().size() != 3) {
            throw new IllegalArgumentException("Expected a corner with three coordinates");
        }
        var result = new float[3];
        for (int i = 0; i < 3; i++) {
            // Gson 会隐式转换字符串和单元素数组。先校验类型，避免误读资源包数据。
            var coordinate = point.getAsJsonArray().get(i);
            if (!coordinate.isJsonPrimitive() || !coordinate.getAsJsonPrimitive().isNumber()) {
                throw new IllegalArgumentException("Expected numeric coordinate");
            }
            float n = coordinate.getAsFloat();
            if (!Float.isFinite(n) || n < (i == 1 ? 0 : -.5f) || n > (i == 1 ? 1 : .5f)) {
                throw new IllegalArgumentException("Corner outside unit volume");
            }
            result[i] = n;
        }
        return result;
    }

    private static int shade(int rgb, int percent) {
        int red = (rgb >> 16) * percent / 100;
        int green = (rgb >> 8 & 255) * percent / 100;
        return red << 16 | green << 8 | (rgb & 255) * percent / 100;
    }

    /** 使用带背面剔除的白底材质，避免相邻方块反面透出。 */
    public void draw(PoseStack.Pose pose, VertexConsumer out, int overlay, int alpha) {
        if (alpha <= 0) return;
        int mask = Math.min(255, alpha) << 24;
        for (var point : points) {
            out.vertex(pose.pose(), point.x, point.y, point.z).color(mask | point.rgb)
                    .uv(.5f, .5f).overlayCoords(overlay).uv2(LightTexture.FULL_BRIGHT).normal(0, 1, 0).endVertex();
        }
    }
}
