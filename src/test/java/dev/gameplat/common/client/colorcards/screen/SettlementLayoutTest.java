package dev.gameplat.common.client.colorcards.screen;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.Test;

import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.List;

import static org.junit.Assert.*;

public class SettlementLayoutTest {
    @Test
    public void resultRowsAndCloseTargetStayOnScreenAcrossScales() {
        for (int scale = 1; scale <= 4; scale++) {
            for (int seats = 2; seats <= 4; seats++) {
                int w = 854 / scale, h = 552 / scale;
                var box = ColorCardsUiLayout.settlementBox(w, h, seats);
                assertTrue(box.left() > 0 && box.right() < w);
                assertTrue(box.top() > 0 && box.bottom() < h);
                assertEquals((h - box.height()) / 2, box.top());
                assertTrue(box.rowTop(seats - 1) + box.rowHeight() < box.closeButton().y());
                assertTrue(box.portraitSize() + 4 <= box.rowHeight());
                assertTrue(box.portraitX() + box.portraitSize() < box.nameX());
                int cursor = DecisionPointer.safeY(w, h, seats, false);
                assertTrue(cursor >= 0 && cursor < box.top());
            }
        }
    }

    @Test
    public void everyResultStaysInOneVerticalListFromSmallWindowsToWidescreen() {
        for (int width : new int[]{320, 427, 460, 525, 854, 1920}) {
            for (int seats = 2; seats <= 8; seats++) {
                for (int height : new int[]{240, 260, 347, 720}) {
                    var box = ColorCardsUiLayout.settlementBox(width, height, seats);
                    assertEquals(seats, box.rows());
                    assertEquals(264, box.width());
                    assertTrue(box.top() > 0 && box.bottom() < height);
                    for (int i = 0; i < seats; i++) {
                        assertEquals(box.rowTop(0) + i * box.rowHeight(), box.rowTop(i));
                        assertTrue(box.rowTop(i) + box.rowHeight() < box.closeButton().y());
                    }
                }
            }
        }
    }

    @Test
    public void reserveBothLocalizedColumnsBeforeClippingLongNames() throws Exception {
        for (String language : List.of("zh_cn", "en_us")) {
            String file = "/assets/pekora_game_plat/lang/" + language + ".json";
            try (var in = new InputStreamReader(getClass().getResourceAsStream(file), StandardCharsets.UTF_8)) {
                var labels = JsonParser.parseReader(in).getAsJsonObject();
                for (int width : List.of(213, 320, 427, 854)) {
                    var box = ColorCardsUiLayout.settlementBox(width, 240, 4);
                    assertTrue(estimate(labels, "settlement_title") < box.width() - 12);
                    assertTrue(estimate(labels, "close_settlement") < box.closeButton().width() - 8);
                    int count = estimate(labels, "remaining_cards");
                    for (var key : List.of("outcome_win", "outcome_loss", "outcome_draw")) {
                        int outcome = estimate(labels, key);
                        int names = box.nameWidth(count, outcome);
                        assertTrue(names >= 24);
                        assertTrue(box.nameX() + names < box.outcomeRight(count) - outcome);
                        assertTrue(box.outcomeRight(count) < box.remainingRight() - count);
                    }
                }
            }
        }
    }

    // 单测不加载游戏字体。按中文和拉丁字符估算，实机绘制使用 Font.width。
    private static int estimate(JsonObject labels, String key) {
        var text = labels.get("gui.pekora_game_plat.color_cards." + key).getAsString().replace("%1$s", "120");
        return text.codePoints().map(c -> c < 128 ? 6 : 10).sum();
    }
}
