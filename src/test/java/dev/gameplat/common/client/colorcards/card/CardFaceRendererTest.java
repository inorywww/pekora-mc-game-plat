package dev.gameplat.common.client.colorcards.card;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.gameplat.engine.games.colorcards.card.Card;
import dev.gameplat.engine.games.colorcards.card.StandardDeck;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import org.junit.Test;

import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Set;

import static org.junit.Assert.*;

public class CardFaceRendererTest {
    @Test
    public void zhCnAndEnUsLanguageFilesHaveIdenticalKeys() throws Exception {
        JsonObject zh = readJson("/assets/pekora_game_plat/lang/zh_cn.json");
        JsonObject en = readJson("/assets/pekora_game_plat/lang/en_us.json");
        Set<String> zhKeys = zh.keySet();
        Set<String> enKeys = en.keySet();
        assertEquals("Language key sets must match exactly", zhKeys, enKeys);
        assertFalse(zhKeys.contains("gui.pekora_game_plat.color_cards.btn_keep"));
        assertFalse(zhKeys.contains("gui.pekora_game_plat.color_cards.hint_keep"));
        assertTrue(zhKeys.contains("gui.pekora_game_plat.color_cards.hint_first_mismatch"));
        assertFalse(zhKeys.contains("gui.pekora_game_plat.color_cards.hint_ready_play"));
        assertTrue(zhKeys.contains("gui.pekora_game_plat.color_cards.btn_play"));
        assertTrue(zhKeys.contains("gui.pekora_game_plat.color_cards.close_settlement"));
        assertFalse(zhKeys.contains("gui.pekora_game_plat.color_cards.btn_exit_spectating"));
        assertFalse(zhKeys.contains("gui.pekora_game_plat.color_cards.watch_win"));
        assertTrue(zhKeys.contains("gui.pekora_game_plat.color_cards.manage_table"));
        assertTrue(zhKeys.contains("gui.pekora_game_plat.room.viewing"));
        assertTrue(zhKeys.contains("gui.pekora_game_plat.color_cards.btn_resume"));
        assertTrue(zhKeys.contains("gui.pekora_game_plat.color_cards.btn_yield"));
        assertTrue(zhKeys.contains("gui.pekora_game_plat.color_cards.btn_clear_match"));
        assertTrue(zhKeys.contains("gui.pekora_game_plat.color_cards.confirm_clear"));
        assertTrue(zhKeys.contains("message.pekora_game_plat.table.missing_chair"));

        // 核对程序卡面全部特殊牌与牌背均绑定语言键，且简体中文映射为中文标识。
        assertCardLabel(zh, CardFaceRenderer.backMark(), "牌");
        assertCardLabel(zh, CardFaceRenderer.cornerLabel(card("red/reverse/1")), "反");
        assertCardLabel(zh, CardFaceRenderer.centerLabel(card("red/reverse/1")), "反转");
        assertCardLabel(zh, CardFaceRenderer.cornerLabel(card("red/skip/1")), "跳");
        assertCardLabel(zh, CardFaceRenderer.centerLabel(card("red/skip/1")), "跳过");
        assertCardLabel(zh, CardFaceRenderer.cornerLabel(card("red/clear_color/1")), "清");
        assertCardLabel(zh, CardFaceRenderer.centerLabel(card("red/clear_color/1")), "清空");
        assertCardLabel(zh, CardFaceRenderer.cornerLabel(card("none/wild/1")), "变");
        assertCardLabel(zh, CardFaceRenderer.centerLabel(card("none/wild/1")), "变色");
        assertCardLabel(zh, CardFaceRenderer.cornerLabel(card("none/shield/1")), "盾");
        assertCardLabel(zh, CardFaceRenderer.centerLabel(card("none/shield/1")), "护盾");
        var wheel = card("none/wheel/1");
        assertCardLabel(zh, CardFaceRenderer.cornerLabel(wheel), "转");
        assertCardLabel(zh, CardFaceRenderer.centerLabel(wheel), "转盘");
        assertCardLabel(en, CardFaceRenderer.cornerLabel(wheel), "+?");
        assertCardLabel(en, CardFaceRenderer.centerLabel(wheel), "Wheel");
        for (var lang : Set.of(zh, en)) {
            var prefix = "gui.pekora_game_plat.color_cards.";
            assertFalse(lang.get(prefix + "title_wheel").getAsString().isBlank());
            var explanation = lang.get(prefix + "inspect_wheel").getAsString();
            for (String value : Set.of("0", "2", "4", "8")) assertTrue(explanation.contains(value));
            String shield = lang.get(prefix + "title_shield").getAsString();
            assertFalse(lang.get(prefix + "inspect_lightning").getAsString().contains(shield));
        }
        assertCardLabel(zh, CardFaceRenderer.cornerLabel(card("none/lightning/1")), "闪");
        assertCardLabel(zh, CardFaceRenderer.centerLabel(card("none/lightning/1")), "闪电");
        assertEquals("5", CardFaceRenderer.cornerLabel(card("red/5/1")).getString());
        assertEquals("+2", CardFaceRenderer.centerLabel(card("red/draw_two/1")).getString());
        assertEquals("+4", CardFaceRenderer.centerLabel(card("none/wild_draw_four/1")).getString());
    }

    @Test
    public void lightningShowsOnlyPowerWithLegacyKeys() throws Exception {
        var zh = readJson("/assets/pekora_game_plat/lang/zh_cn.json");
        var en = readJson("/assets/pekora_game_plat/lang/en_us.json");
        var bolt = card("none/lightning/1");
        assertCardLabel(en, CardFaceRenderer.cornerLabel(bolt), "L");
        assertCardLabel(en, CardFaceRenderer.centerLabel(bolt), "Lightning");
        String prefix = "gui.pekora_game_plat.color_cards.";
        for (String key : Set.of("inspect_lightning", "lightning_hit", "lightning_active", "lightning_none",
                "shield_only", "bolt_active", "lightning_power", "lightning_capped")) {
            String cn = zh.get(prefix + key).getAsString();
            String us = en.get(prefix + key).getAsString();
            assertTrue(key, cn.contains("闪电") && us.contains("Lightning"));
            for (String text : Set.of(cn, us)) {
                String formatted = text.formatted(7, "blue");
                assertFalse(key, formatted.contains("blue") || formatted.contains("判定色"));
                assertEquals(key, Set.of("lightning_hit", "lightning_active", "lightning_power", "lightning_capped")
                        .contains(key), formatted.contains("+7"));
            }
        }
    }

    private static void assertCardLabel(JsonObject zh, Component component, String expectedZh) {
        assertTrue("Expected translatable card label: " + component,
                component.getContents() instanceof TranslatableContents);
        String key = ((TranslatableContents) component.getContents()).getKey();
        assertTrue("Missing zh_cn key: " + key, zh.has(key));
        assertEquals(expectedZh, zh.get(key).getAsString());
    }

    private static JsonObject readJson(String resource) throws Exception {
        try (var stream = CardFaceRendererTest.class.getResourceAsStream(resource)) {
            assertNotNull("Missing language resource: " + resource, stream);
            return JsonParser.parseReader(new InputStreamReader(stream, StandardCharsets.UTF_8)).getAsJsonObject();
        }
    }

    private static Card card(String id) {
        var deck = id.startsWith("none/shield/") ? StandardDeck.CURRENT : StandardDeck.WHEEL;
        return deck.contents().stream().filter(c -> c.id().equals(id)).findFirst().orElseThrow();
    }
}
