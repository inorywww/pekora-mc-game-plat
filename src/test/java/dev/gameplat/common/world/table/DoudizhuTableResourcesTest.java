package dev.gameplat.common.world.table;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.gameplat.engine.games.doudizhu.Doudizhu;
import org.junit.Test;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.List;

import static dev.gameplat.forge.GamePlat.MOD_ID;
import static org.junit.Assert.*;

public class DoudizhuTableResourcesTest {
    private static final String ASSETS = "/assets/" + MOD_ID + "/";
    private static final String TABLE = Doudizhu.GAME.id().value() + "_table";

    @Test
    public void fourFacingsItemAndDropUseTheDedicatedTable() throws IOException {
        String model = MOD_ID + ":block/" + TABLE;
        var variants = json(ASSETS + "blockstates/" + TABLE).getAsJsonObject("variants");
        int rotation = 0;
        for (var side : List.of("north", "east", "south", "west")) {
            var facing = variants.getAsJsonObject("facing=" + side);
            assertEquals(model, facing.get("model").getAsString());
            assertEquals(rotation, facing.has("y") ? facing.get("y").getAsInt() : 0);
            rotation += 90;
        }
        var icon = json(ASSETS + "models/item/" + TABLE);
        assertEquals(model, icon.get("parent").getAsString());
        assertTrue(icon.getAsJsonObject("display").has("gui"));
        assertEquals(MOD_ID + ":item/" + TABLE, icon.getAsJsonObject("textures").get("surface").getAsString());
        var block = json(ASSETS + "models/block/" + TABLE);
        assertEquals(MOD_ID + ":block/color_cards_table", block.get("parent").getAsString());
        var textures = block.getAsJsonObject("textures");
        assertEquals(MOD_ID + ":block/harvest_oak", textures.get("wood").getAsString());
        assertEquals(MOD_ID + ":block/doudizhu_tablecloth", textures.get("surface").getAsString());
        assertEquals("#wood", textures.get("particle").getAsString());
        var loot = json("/data/" + MOD_ID + "/loot_tables/blocks/" + TABLE);
        var pool = loot.getAsJsonArray("pools").get(0).getAsJsonObject();
        assertEquals(1, pool.get("rolls").getAsInt());
        var item = pool.getAsJsonArray("entries").get(0).getAsJsonObject();
        assertEquals(MOD_ID + ":" + TABLE, item.get("name").getAsString());
    }

    @Test
    public void woodAndSeparateItemAndBlockClothsMatchInheritedUvs() throws IOException {
        png("block/harvest_oak", 32);
        var cloth = png("block/doudizhu_tablecloth", 128);
        var item = png("item/" + TABLE, 128);
        // 父模型只采样 88×88。四个角有金线，世界桌心保持留白，物品上改用放大的交叉麦穗。
        for (int x : List.of(12, 60)) {
            for (int y : List.of(12, 60)) assertTrue(gold(cloth, x, y, 16) > 0);
        }
        assertEquals(0, gold(cloth, 28, 28, 32));
        assertTrue(gold(item, 28, 28, 32) > 0);
    }

    private static BufferedImage png(String name, int size) throws IOException {
        try (var stream = DoudizhuTableResourcesTest.class.getResourceAsStream(ASSETS + "textures/" + name + ".png")) {
            assertNotNull(name, stream);
            var image = ImageIO.read(stream);
            assertEquals(size, image.getWidth());
            assertEquals(size, image.getHeight());
            return image;
        }
    }

    private static int gold(BufferedImage image, int x, int y, int size) {
        int count = 0;
        for (int color : image.getRGB(x, y, size, size, null, 0, size)) {
            if (color == 0xFFFFCB40) count++;
        }
        return count;
    }

    @Test
    public void bothLanguagesNameTheGameTableJokersAndRoomStates() throws IOException {
        for (String lang : List.of("zh_cn", "en_us")) {
            var labels = json(ASSETS + "lang/" + lang);
            assertEquals(lang.equals("zh_cn") ? "牌桌" : "Card Table",
                    labels.get("block." + MOD_ID + ".table_space").getAsString());
            for (String key : List.of("game.%s.doudizhu", "block.%s.doudizhu_table",
                    "gui.%s.doudizhu.small_joker", "gui.%s.doudizhu.big_joker",
                    "gui.%s.room.unavailable")) {
                assertFalse(key, labels.get(key.formatted(MOD_ID)).getAsString().isBlank());
            }
        }
    }

    @Test
    public void rocketStillHasASettlementLabelWithoutTheOldPatternHints() throws IOException {
        for (String lang : List.of("zh_cn", "en_us")) {
            var labels = json(ASSETS + "lang/" + lang);
            String key = "gui." + MOD_ID + ".doudizhu.kind.rocket";
            assertTrue(lang + " missing " + key, labels.has(key));
            assertEquals(lang.equals("zh_cn") ? "王炸" : "Rocket", labels.get(key).getAsString());
        }
    }

    private static JsonObject json(String path) throws IOException {
        try (var stream = DoudizhuTableResourcesTest.class.getResourceAsStream(path + ".json")) {
            assertNotNull(path, stream);
            return JsonParser.parseReader(new InputStreamReader(stream, StandardCharsets.UTF_8)).getAsJsonObject();
        }
    }
}
