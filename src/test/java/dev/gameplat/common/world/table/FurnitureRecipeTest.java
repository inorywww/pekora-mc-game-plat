package dev.gameplat.common.world.table;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.Test;

import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Set;

import static dev.gameplat.forge.GamePlat.MOD_ID;
import static org.junit.Assert.*;

public class FurnitureRecipeTest {
    @Test
    public void paperUnlocksTheCardTable() throws IOException {
        var key = checkRecipe("color_cards_table", "PPP", "WWW", "S S");
        assertEquals(Set.of("P", "W", "S"), key.keySet());
        assertEquals("minecraft:paper", key.getAsJsonObject("P").get("item").getAsString());
        var predicate = checkUnlock("color_cards_table", "has_paper");
        assertEquals("minecraft:paper", predicate.getAsJsonArray("items").get(0).getAsString());
    }

    @Test
    public void wheatUnlocksTheDoudizhuTable() throws IOException {
        var key = checkRecipe("doudizhu_table", "PHP", "WWW", "S S");
        assertEquals(Set.of("P", "H", "W", "S"), key.keySet());
        assertEquals("minecraft:paper", key.getAsJsonObject("P").get("item").getAsString());
        assertEquals("minecraft:wheat", key.getAsJsonObject("H").get("item").getAsString());
        var predicate = checkUnlock("doudizhu_table", "has_wheat");
        assertEquals("minecraft:wheat", predicate.getAsJsonArray("items").get(0).getAsString());
    }

    @Test
    public void greenCarpetUnlocksTheTexasHoldemTable() throws IOException {
        var key = checkRecipe("texas_holdem_table", "PCP", "WWW", "S S");
        assertEquals(Set.of("P", "C", "W", "S"), key.keySet());
        assertEquals("minecraft:paper", key.getAsJsonObject("P").get("item").getAsString());
        assertEquals("minecraft:green_carpet", key.getAsJsonObject("C").get("item").getAsString());
        var predicate = checkUnlock("texas_holdem_table", "has_green_carpet");
        var items = predicate.getAsJsonArray("items");
        assertEquals(1, items.size());
        assertEquals("minecraft:green_carpet", items.get(0).getAsString());
    }

    @Test
    public void anyWoolCarpetUnlocksTheChair() throws IOException {
        var key = checkRecipe("game_chair", "W ", "WC", "SS");
        assertEquals(Set.of("C", "W", "S"), key.keySet());
        assertEquals("minecraft:wool_carpets", key.getAsJsonObject("C").get("tag").getAsString());
        var predicate = checkUnlock("game_chair", "has_carpet");
        assertEquals("minecraft:wool_carpets", predicate.get("tag").getAsString());
    }

    private static JsonObject checkRecipe(String name, String... rows) throws IOException {
        var recipe = read("recipes/" + name);
        assertEquals("minecraft:crafting_shaped", recipe.get("type").getAsString());
        var pattern = recipe.getAsJsonArray("pattern");
        assertEquals(rows.length, pattern.size());
        for (int i = 0; i < rows.length; i++) {
            assertEquals(rows[i], pattern.get(i).getAsString());
        }
        var output = recipe.getAsJsonObject("result");
        assertEquals(MOD_ID + ":" + name, output.get("item").getAsString());
        assertEquals(1, output.get("count").getAsInt());
        var key = recipe.getAsJsonObject("key");
        assertEquals("minecraft:planks", key.getAsJsonObject("W").get("tag").getAsString());
        assertEquals("minecraft:stick", key.getAsJsonObject("S").get("item").getAsString());
        return key;
    }

    private static JsonObject checkUnlock(String name, String material) throws IOException {
        var advancement = read("advancements/recipes/decorations/" + name);
        var criteria = advancement.getAsJsonObject("criteria");
        var acquired = criteria.getAsJsonObject(material);
        assertEquals("minecraft:inventory_changed", acquired.get("trigger").getAsString());
        var unlocked = criteria.getAsJsonObject("has_the_recipe");
        assertEquals("minecraft:recipe_unlocked", unlocked.get("trigger").getAsString());
        String id = MOD_ID + ":" + name;
        assertEquals(id, unlocked.getAsJsonObject("conditions").get("recipe").getAsString());
        assertEquals(id, advancement.getAsJsonObject("rewards").getAsJsonArray("recipes").get(0).getAsString());
        // 两个条件必须在同一组，否则首次取得材料时还会要求玩家已经学过配方。
        var requirements = advancement.getAsJsonArray("requirements");
        assertEquals(1, requirements.size());
        var group = requirements.get(0).getAsJsonArray();
        assertEquals(2, group.size());
        assertEquals(Set.of(material, "has_the_recipe"), Set.of(group.get(0).getAsString(), group.get(1).getAsString()));
        return acquired.getAsJsonObject("conditions").getAsJsonArray("items").get(0).getAsJsonObject();
    }

    private static JsonObject read(String path) throws IOException {
        try (var stream = FurnitureRecipeTest.class.getResourceAsStream("/data/" + MOD_ID + "/" + path + ".json")) {
            assertNotNull(path, stream);
            return JsonParser.parseReader(new InputStreamReader(stream, StandardCharsets.UTF_8)).getAsJsonObject();
        }
    }
}
