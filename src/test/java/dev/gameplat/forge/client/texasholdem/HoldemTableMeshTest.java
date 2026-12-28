package dev.gameplat.forge.client.texasholdem;

import com.google.gson.JsonParser;
import dev.gameplat.forge.GamePlat;
import dev.gameplat.forge.client.texasholdem.HoldemTableMesh.Part;
import dev.gameplat.forge.client.texasholdem.HoldemTableMesh.Point;
import org.joml.Vector3d;
import org.junit.Test;

import javax.imageio.ImageIO;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.Assert.*;

public class HoldemTableMeshTest {
    private static final String ASSETS = "/assets/" + GamePlat.MOD_ID + "/";

    @Test
    public void allPartsUseAnUntintedWhiteCanvas() throws IOException {
        for (var entry : Map.of("block/texas_holdem_table", "center", "block/texas_holdem_table_end", "end",
                "item/texas_holdem_table", "item").entrySet()) {
            String path = ASSETS + "models/" + entry.getKey() + ".json";
            try (var reader = new InputStreamReader(getClass().getResourceAsStream(path), StandardCharsets.UTF_8)) {
                var json = JsonParser.parseReader(reader).getAsJsonObject();
                assertEquals(GamePlat.MOD_ID + ":holdem_table", json.get("loader").getAsString());
                assertEquals(entry.getValue(), json.get("part").getAsString());
                assertEquals(GamePlat.MOD_ID + ":block/holdem_canvas",
                        json.getAsJsonObject("textures").get("canvas").getAsString());
            }
        }
        try (var input = getClass().getResourceAsStream(ASSETS + "textures/block/holdem_canvas.png")) {
            var image = ImageIO.read(input);
            assertEquals(16, image.getWidth());
            assertEquals(16, image.getHeight());
            for (int i = 0; i < 16; i++) for (int j = 0; j < 16; j++) assertEquals(-1, image.getRGB(i, j));
        }
    }

    @Test
    public void railsMeetBothEndsAndAllFeltFacesPointUp() {
        for (var part : Part.values()) {
            var counts = new HashMap<Integer, Integer>();
            var rail = new java.util.HashSet<Point>();
            new HoldemTableMesh(part, (rgb, a, b, c, d) -> {
                var normal = delta(c, a).cross(delta(d, b));
                assertTrue(normal.lengthSquared() > 0);
                for (Point v : List.of(a, b, c, d)) {
                    assertTrue(v.y() >= 0 && v.y() <= 1.058 && Math.abs(v.z()) <= 1.5);
                    assertTrue(Math.abs(v.x()) <= (part == Part.CENTER ? 1 : 2.5));
                    if (part == Part.END) assertTrue(v.x() >= .74);
                    if (v.y() == 1.026) rail.add(v);
                    if (rgb == 0x15584e || rgb == 0x1c6a58 || rgb == 0xe6b765) {
                        assertEquals(1, v.y(), 0);
                        assertTrue(normal.y > 0);
                    }
                }
                counts.merge(rgb, 1, Integer::sum);
            }).build();
            int sections = switch (part) { case CENTER -> 2; case END -> 16; case ITEM -> 34; };
            for (int color : List.of(0x15584e, 0x1c6a58, 0xe6b765)) {
                assertEquals(sections, counts.getOrDefault(color, 0).intValue());
            }
            for (double z : List.of(-1.5, 1.5)) assertTrue(rail.contains(new Point(1, 1.026, z)));
            if (part != Part.CENTER) assertTrue(rail.contains(new Point(2.5, 1.026, 0)));
            if (part == Part.ITEM) assertTrue(rail.stream().anyMatch(v -> v.x() == -2.5 && v.z() == 0));
        }
    }

    private static Vector3d delta(Point a, Point b) {
        return new Vector3d(a.x() - b.x(), a.y() - b.y(), a.z() - b.z());
    }
}
