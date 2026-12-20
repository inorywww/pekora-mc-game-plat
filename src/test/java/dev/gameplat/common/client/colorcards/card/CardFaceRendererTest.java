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
        assertTrue(zhKeys.contains("gui.pekora_game_plat.color_cards.btn_exit_spectating"));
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
        assertCardLabel(zh, CardFaceRenderer.cornerLabel(card("none/lightning/1")), "雷");
        assertCardLabel(zh, CardFaceRenderer.centerLabel(card("none/lightning/1")), "闪电");
        assertEquals("5", CardFaceRenderer.cornerLabel(card("red/5/1")).getString());
        assertEquals("+2", CardFaceRenderer.centerLabel(card("red/draw_two/1")).getString());
        assertEquals("+4", CardFaceRenderer.centerLabel(card("none/wild_draw_four/1")).getString());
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
        return StandardDeck.cards().stream().filter(c -> c.id().equals(id)).findFirst().orElseThrow();
    }
}
