package dev.gameplat.common.world.table;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.Test;

import javax.imageio.ImageIO;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashSet;
import java.util.List;

import static dev.gameplat.forge.GamePlat.MOD_ID;
import static org.junit.Assert.*;

public class OrchardTableModelTest {
    private static final String ROOT = "/assets/" + MOD_ID + "/";
    private static final String TABLE = "color_cards_table";

    @Test
    public void squareTopHasCutCornersAndFourSeparateLegs() throws IOException {
        var feet = new HashSet<Integer>();
        var edges = new HashSet<String>();
        double centerHeight = 0;
        for (var element : checkedModel(TABLE).getAsJsonArray("elements")) {
            var part = element.getAsJsonObject();
            var from = part.getAsJsonArray("from");
            var to = part.getAsJsonArray("to");
            double x = from.get(0).getAsDouble(), z = from.get(2).getAsDouble();
            double endX = to.get(0).getAsDouble(), endZ = to.get(2).getAsDouble();
            double bottom = from.get(1).getAsDouble(), top = to.get(1).getAsDouble();
            assertTrue(part.toString(), x >= -14 && z >= -14 && endX <= 30 && endZ <= 30 && bottom >= 0 && top <= 16);
            assertTrue(x < endX && z < endZ && bottom < top);
            // 两轴同时进入最外侧 2 像素带才会填平切角。
            assertFalse(part.toString(), (x < -12 || endX > 28) && (z < -12 || endZ > 28));
            // 角扣可以略高于桌布，牌堆接触的是中央平面。
            if (part.getAsJsonObject("faces").has("up")) {
                if (x <= 8 && endX >= 8 && z <= 8 && endZ >= 8) centerHeight = Math.max(centerHeight, top);
                if (x == -14) edges.add("west");
                if (endX == 30) edges.add("east");
                if (z == -14) edges.add("north");
                if (endZ == 30) edges.add("south");
            }
            if (bottom == 0) {
                assertTrue((endX < 8 || x > 8) && (endZ < 8 || z > 8));
                assertTrue(feet.add((x > 8 ? 1 : 0) + (z > 8 ? 2 : 0)));
            }
        }
        assertEquals(15, centerHeight, 0);
        assertEquals(4, edges.size());
        assertEquals(4, feet.size());
    }

    @Test
    public void fiveTopStripsSampleOneContinuousClothWithoutRepaintingSides() throws IOException {
        int strips = 0;
        for (var element : checkedModel(TABLE).getAsJsonArray("elements")) {
            var part = element.getAsJsonObject();
            var from = part.getAsJsonArray("from");
            var to = part.getAsJsonArray("to");
            if (from.get(1).getAsDouble() != 13 || to.get(1).getAsDouble() != 15) continue;
            var faces = part.getAsJsonObject("faces");
            for (var face : faces.entrySet()) {
                assertEquals(face.getKey().equals("up") ? "#surface" : "#wood",
                        face.getValue().getAsJsonObject().get("texture").getAsString());
            }
            // 128 像素贴图，模型每格 32 像素，桌面左上角为 (-14, -14)。
            var uv = faces.getAsJsonObject("up").getAsJsonArray("uv");
            for (int i = 0; i < 4; i++) {
                var point = i < 2 ? from : to;
                assertEquals((point.get(i % 2 * 2).getAsDouble() + 14) / 4, uv.get(i).getAsDouble(), 0);
            }
            strips++;
        }
        assertEquals(5, strips);
    }

    @Test
    public void chairHasAnOpenBackAndACushionAtTheOldSeatHeight() throws IOException {
        var model = checkedModel("game_chair");
        boolean cushion = false;
        int legs = 0;
        for (var element : model.getAsJsonArray("elements")) {
            var part = element.getAsJsonObject();
            var from = part.getAsJsonArray("from");
            var to = part.getAsJsonArray("to");
            double bottom = from.get(1).getAsDouble(), top = to.get(1).getAsDouble();
            if (bottom == 0) legs++;
            if (top > 10) {
                assertTrue("朝北时椅背在南侧", from.get(2).getAsDouble() >= 13);
                if (bottom < 14 && top > 11) {
                    assertTrue(from.get(0).getAsDouble() >= 13 || to.get(0).getAsDouble() <= 3);
                }
            }
            if (part.getAsJsonObject("faces").getAsJsonObject("up").get("texture").getAsString().equals("#surface")) {
                assertEquals(10, top, 0);
                cushion = true;
            }
        }
        assertTrue(cushion);
        assertEquals(4, legs);
    }

    @Test
    public void diagonalChairUsesTheSameMaterialsAndDoesNotExtendIntoAdjacentBlocks() throws IOException {
        var straight = checkedModel("game_chair");
        var diagonal = json("models/block/game_chair_diagonal");
        assertEquals(straight.get("textures"), diagonal.get("textures"));
        var original = straight.getAsJsonArray("elements");
        var rotated = diagonal.getAsJsonArray("elements");
        assertEquals(original.size(), rotated.size());
        for (int i = 0; i < original.size(); i++) {
            var before = original.get(i).getAsJsonObject();
            var after = rotated.get(i).getAsJsonObject();
            assertEquals(before.get("faces"), after.get("faces"));
            var rotation = after.getAsJsonObject("rotation");
            assertEquals("y", rotation.get("axis").getAsString());
            assertEquals(-45, rotation.get("angle").getAsInt());
            assertEquals(JsonParser.parseString("[8,8,8]"), rotation.get("origin"));
            for (String end : List.of("from", "to")) {
                var source = before.getAsJsonArray(end);
                var point = after.getAsJsonArray(end);
                assertEquals(source.get(1), point.get(1));
                for (int axis : new int[]{0, 2}) {
                    double distance = point.get(axis).getAsDouble() - 8;
                    assertEquals(0.8 * (source.get(axis).getAsDouble() - 8), distance, 0.0001);
                    assertTrue(Math.abs(distance) * Math.sqrt(2) <= 8);
                }
            }
        }
    }

    @Test
    public void itemKeepsTableDisplayTransforms() throws IOException {
        var display = json("models/block/" + TABLE).getAsJsonObject("display");
        assertEquals(JsonParser.parseString("""
                {
                  "gui": {"rotation":[30,225,0],"translation":[0,-2,0],"scale":[0.25,0.25,0.25]},
                  "ground": {"rotation":[0,0,0],"translation":[0,2,0],"scale":[0.15,0.15,0.15]},
                  "fixed": {"rotation":[0,0,0],"translation":[0,0,0],"scale":[0.3,0.3,0.3]},
                  "thirdperson_righthand": {"rotation":[75,45,0],"translation":[0,2.5,0],"scale":[0.16,0.16,0.16]},
                  "firstperson_righthand": {"rotation":[0,45,0],"translation":[0,0,0],"scale":[0.16,0.16,0.16]},
                  "firstperson_lefthand": {"rotation":[0,225,0],"translation":[0,0,0],"scale":[0.16,0.16,0.16]}
                }
                """), display);
    }

    static JsonObject checkedModel(String name) throws IOException {
        String id = MOD_ID + ":block/" + name;
        assertEquals(id, json("models/item/" + name).get("parent").getAsString());
        var variants = json("blockstates/" + name).getAsJsonObject("variants");
        int rotation = 0;
        for (String side : List.of("north", "east", "south", "west")) {
            String facing = "facing=" + side;
            if (name.equals("game_chair")) {
                var diagonal = variants.getAsJsonObject(facing + ",diagonal=true");
                assertEquals(id + "_diagonal", diagonal.get("model").getAsString());
                assertEquals(rotation, diagonal.has("y") ? diagonal.get("y").getAsInt() : 0);
                facing += ",diagonal=false";
            }
            var variant = variants.getAsJsonObject(facing);
            assertEquals(id, variant.get("model").getAsString());
            assertEquals(rotation, variant.has("y") ? variant.get("y").getAsInt() : 0);
            rotation += 90;
        }
        var model = json("models/block/" + name);
        var textures = model.getAsJsonObject("textures");
        var used = new HashSet<String>();
        for (var element : model.getAsJsonArray("elements")) {
            for (var entry : element.getAsJsonObject().getAsJsonObject("faces").entrySet()) {
                var face = entry.getValue().getAsJsonObject();
                used.add(texture(textures, face.get("texture").getAsString()));
                var uv = face.getAsJsonArray("uv");
                assertEquals(4, uv.size());
                for (var v : uv) assertTrue(face.toString(), v.getAsDouble() >= 0 && v.getAsDouble() <= 16);
                assertNotEquals(uv.get(0), uv.get(2));
                assertNotEquals(uv.get(1), uv.get(3));
            }
        }
        String wood = texture(textures, "#wood"), surface = texture(textures, "#surface");
        assertEquals(MOD_ID + ":block/orchard_birch", wood);
        assertEquals(MOD_ID + ":block/" + (TABLE.equals(name) ? "color_cards_tablecloth" : "game_chair_cushion"), surface);
        assertTrue(used.containsAll(List.of(wood, surface)));
        // 破坏粒子应取木纹，即使资源包只改了桌布或坐垫。
        assertEquals(wood, texture(textures, "#particle"));
        for (String ref : used) {
            assertTrue(ref, ref.startsWith(MOD_ID + ":block/"));
            String path = ROOT + "textures/" + ref.substring(MOD_ID.length() + 1) + ".png";
            try (var stream = OrchardTableModelTest.class.getResourceAsStream(path)) {
                assertNotNull(path, stream);
                var image = ImageIO.read(stream);
                assertNotNull(path, image);
                int size = TABLE.equals(name) && ref.equals(surface) ? 128 : 32;
                assertEquals(path, size, image.getWidth());
                assertEquals(path, size, image.getHeight());
            }
        }
        return model;
    }

    private static String texture(JsonObject textures, String ref) {
        var seen = new HashSet<String>();
        while (ref.startsWith("#")) {
            assertTrue(ref, seen.add(ref) && textures.has(ref.substring(1)));
            ref = textures.get(ref.substring(1)).getAsString();
        }
        return ref;
    }

    private static JsonObject json(String name) throws IOException {
        try (var stream = OrchardTableModelTest.class.getResourceAsStream(ROOT + name + ".json")) {
            assertNotNull(name, stream);
            return JsonParser.parseReader(new InputStreamReader(stream, StandardCharsets.UTF_8)).getAsJsonObject();
        }
    }
}
