package dev.gameplat.common.client.colorcards;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.gameplat.common.client.colorcards.ColorCardsUiLayout.ButtonKind;
import dev.gameplat.common.game.colorcards.network.ColorCardsSnapshot;
import dev.gameplat.common.game.colorcards.network.ColorCardsSnapshot.ManageCaps;
import dev.gameplat.common.game.colorcards.network.ColorCardsSnapshot.SeatEntry;
import dev.gameplat.engine.games.colorcards.ColorCardsView.Action;
import dev.gameplat.engine.games.colorcards.ColorCardsView.Decision;
import dev.gameplat.engine.games.colorcards.ColorCardsView.Personal;
import dev.gameplat.engine.games.colorcards.ColorCardsView.Table;
import dev.gameplat.engine.games.colorcards.ColorCardsView.Token;
import dev.gameplat.engine.games.colorcards.card.Card;
import dev.gameplat.engine.games.colorcards.card.CardColor;
import dev.gameplat.engine.games.colorcards.card.StandardDeck;
import dev.gameplat.engine.games.colorcards.rules.TableColors;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.resources.ResourceLocation;
import org.junit.Test;

import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static dev.gameplat.engine.games.colorcards.card.CardColor.*;
import static org.junit.Assert.*;

public class ColorCardsUiLayoutTest {
    private static final ResourceLocation DIM = ResourceLocation.tryParse("minecraft:overworld");
    private static final UUID TABLE_ID = new UUID(40, 1);
    private static final UUID ROUND_ID = new UUID(40, 2);
    private static final UUID PLAYER = new UUID(0, 1);

    @Test
    public void actionButtonsMatchDecisionModeAndHitBoxesNeverOverlap() {
        var hand = List.of(card("red/5/1"), card("none/shield/1"));
        var selection = new HandSelection();

        // 1. 正常出牌：未选牌时出牌禁用、摸牌启用；选牌后出牌启用并出现清空按钮。
        var normal = snapshot(Set.of(Action.PLAY, Action.DRAW), List.of(card("red/5/1")), true, List.of(), hand);
        var before = ColorCardsUiLayout.actionButtons(480, 200, normal, selection.evaluate(normal));
        assertEquals(List.of(ButtonKind.CONFIRM_PLAY, ButtonKind.DRAW), before.stream().map(b -> b.kind()).toList());
        assertFalse(before.get(0).enabled());
        assertTrue(before.get(1).enabled());
        assertNonOverlapping(before);

        assertTrue(selection.toggle(normal, card("red/5/1")));
        var after = ColorCardsUiLayout.actionButtons(480, 200, normal, selection.evaluate(normal));
        assertEquals(List.of(ButtonKind.CONFIRM_PLAY, ButtonKind.DRAW, ButtonKind.CLEAR_SELECTION),
                after.stream().map(b -> b.kind()).toList());
        assertTrue(after.get(0).enabled());
        assertEquals(ButtonKind.CONFIRM_PLAY,
                ColorCardsUiLayout.hitButton(after, after.get(0).x() + 5, after.get(0).y() + 5).orElseThrow().kind());
        assertNonOverlapping(after);

        // 1b. 牌堆耗尽（无 DRAW 动作）：仅显示确认出牌与清空按钮，不提供摸牌或保留按钮。
        var noDrawSelection = new HandSelection();
        var noDraw = snapshot(Set.of(Action.PLAY), List.of(card("red/5/1")), true, List.of(), hand);
        var noDrawBtns = ColorCardsUiLayout.actionButtons(480, 200, noDraw, noDrawSelection.evaluate(noDraw));
        assertEquals(List.of(ButtonKind.CONFIRM_PLAY), noDrawBtns.stream().map(b -> b.kind()).toList());
        assertTrue(noDrawSelection.toggle(noDraw, card("red/5/1")));
        var noDrawSelected = ColorCardsUiLayout.actionButtons(480, 200, noDraw, noDrawSelection.evaluate(noDraw));
        assertEquals(List.of(ButtonKind.CONFIRM_PLAY, ButtonKind.CLEAR_SELECTION),
                noDrawSelected.stream().map(b -> b.kind()).toList());
        assertNonOverlapping(noDrawSelected);

        // 2. 万能选色：展示红黄蓝绿四个启用按钮。
        var chooseColor = snapshot(Set.of(Action.CHOOSE_COLOR), List.of(), false,
                List.of(RED, YELLOW, BLUE, GREEN), hand);
        var colorBtns = ColorCardsUiLayout.actionButtons(480, 200, chooseColor, selection.evaluate(chooseColor));
        assertEquals(4, colorBtns.size());
        assertEquals(List.of(RED, YELLOW, BLUE, GREEN),
                colorBtns.stream().map(b -> b.color().orElseThrow()).toList());
        assertNonOverlapping(colorBtns);

        // 3. 闪电无护盾：仅显示接受闪电按钮；有护盾则额外显示反制按钮。
        var undefendedBolt = snapshot(Set.of(Action.ACCEPT_LIGHTNING), List.of(), false, List.of(), hand);
        var boltBtns = ColorCardsUiLayout.actionButtons(480, 200, undefendedBolt, selection.evaluate(undefendedBolt));
        assertEquals(List.of(ButtonKind.ACCEPT_LIGHTNING), boltBtns.stream().map(b -> b.kind()).toList());

        // 4. 结算关闭按钮与旁观退出按钮命中区域有效。
        var box = ColorCardsUiLayout.settlementBox(480, 270, 4);
        var close = box.closeButton();
        assertTrue(close.contains(close.x() + 1, close.y() + 1));
        assertFalse(close.contains(close.x() - 1, close.y() + 1));
        assertTrue(close.x() >= box.left() && close.x() + close.width() <= box.right());
        assertTrue(close.y() + close.height() <= box.bottom());

        var exitSpec = ColorCardsUiLayout.exitSpectatingButton(480, 270);
        assertEquals(ButtonKind.EXIT_SPECTATING, exitSpec.kind());
        assertTrue(exitSpec.enabled());
        assertTrue(exitSpec.contains(exitSpec.x() + 1, exitSpec.y() + 1));
        assertFalse(exitSpec.contains(exitSpec.x() - 1, exitSpec.y() + 1));
        assertTrue(exitSpec.y() + exitSpec.height() <= 270);

        // 5. 暂停手动恢复按钮仅在“在座且暂停”时出现，非暂停或旁观均不显示。
        assertTrue(ColorCardsUiLayout.pausedActionButton(480, 200, normal).isEmpty());
        var pausedTable = new Table(card("red/3/1"), new TableColors(RED, RED), 90, 0, true, 0, 0, false, 20_000L, true);
        var pausedParticipant = new ColorCardsSnapshot(DIM, BlockPos.ZERO, TABLE_ID, ROUND_ID,
                List.of(new SeatEntry(0, PLAYER, "Alice", hand.size())),
                Optional.of(pausedTable), Optional.of(new Personal(0, hand, Optional.empty())),
                Optional.empty(), 0L, Optional.empty());
        var resumeBtn = ColorCardsUiLayout.pausedActionButton(480, 200, pausedParticipant).orElseThrow();
        assertEquals(ButtonKind.RESUME_MATCH, resumeBtn.kind());
        assertTrue(resumeBtn.contains(resumeBtn.x() + 1, resumeBtn.y() + 1));
        var pausedSpectator = new ColorCardsSnapshot(DIM, BlockPos.ZERO, TABLE_ID, ROUND_ID,
                List.of(new SeatEntry(0, PLAYER, "Alice", hand.size())),
                Optional.of(pausedTable), Optional.empty(), Optional.empty(), 0L, Optional.empty());
        assertTrue(ColorCardsUiLayout.pausedActionButton(480, 200, pausedSpectator).isEmpty());

        // 6. 管理按钮列（让座、接替、清空）与二次确认弹窗布局互不重叠且命中有效。
        var managed = new ColorCardsSnapshot(DIM, BlockPos.ZERO, TABLE_ID, ROUND_ID,
                List.of(new SeatEntry(0, PLAYER, "Alice", hand.size())),
                Optional.of(pausedTable), Optional.empty(), Optional.empty(), 0L, Optional.empty(),
                new ManageCaps(false, true, true, List.of(1)));
        var manageBtns = ColorCardsUiLayout.manageButtons(480, managed);
        assertEquals(List.of(ButtonKind.YIELD_SEAT, ButtonKind.TAKE_OVER_SEAT, ButtonKind.CLEAR_MATCH),
                manageBtns.stream().map(b -> b.kind()).toList());
        assertEquals(1, manageBtns.get(1).targetSeat());
        for (int i = 1; i < manageBtns.size(); i++) {
            assertTrue("Manage buttons must stack vertically without overlap",
                    manageBtns.get(i - 1).y() + manageBtns.get(i - 1).height() <= manageBtns.get(i).y());
        }
        var confirmBox = ColorCardsUiLayout.confirmBox(480, 270);
        assertTrue(confirmBox.confirmButton().x() + confirmBox.confirmButton().width()
                <= confirmBox.cancelButton().x());
        assertTrue(confirmBox.confirmButton().contains(
                confirmBox.confirmButton().x() + 2, confirmBox.confirmButton().y() + 2));
    }

    @Test
    public void zhCnAndEnUsLanguageFilesHaveIdenticalKeys() throws Exception {
        JsonObject zh = readJson("/assets/pekora_game_plat/lang/zh_cn.json");
        JsonObject en = readJson("/assets/pekora_game_plat/lang/en_us.json");
        Set<String> zhKeys = zh.keySet();
        Set<String> enKeys = en.keySet();
        assertEquals("Language key sets must match exactly", zhKeys, enKeys);
        assertFalse(zhKeys.contains("gui.pekora_game_plat.color_cards.btn_keep"));
        assertFalse(zhKeys.contains("gui.pekora_game_plat.color_cards.hint_keep"));
        assertTrue(zhKeys.contains("gui.pekora_game_plat.color_cards.hint_select"));
        assertTrue(zhKeys.contains("gui.pekora_game_plat.color_cards.hint_select_no_draw"));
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
        try (var stream = ColorCardsUiLayoutTest.class.getResourceAsStream(resource)) {
            assertNotNull("Missing language resource: " + resource, stream);
            return JsonParser.parseReader(new InputStreamReader(stream, StandardCharsets.UTF_8)).getAsJsonObject();
        }
    }

    private static void assertNonOverlapping(List<ColorCardsUiLayout.Button> buttons) {
        for (int i = 1; i < buttons.size(); i++) {
            var prev = buttons.get(i - 1);
            var cur = buttons.get(i);
            assertTrue("Buttons must not overlap horizontally", prev.x() + prev.width() <= cur.x());
        }
    }

    private static Card card(String id) {
        return StandardDeck.cards().stream().filter(c -> c.id().equals(id)).findFirst().orElseThrow();
    }

    private static ColorCardsSnapshot snapshot(Set<Action> actions, List<Card> playable,
                                               boolean combinationsAllowed, List<CardColor> colorChoices,
                                               List<Card> hand) {
        var token = new Token(ROUND_ID, 1L, 0);
        var decision = new Decision(token, actions, playable, combinationsAllowed, colorChoices);
        var table = new Table(card("red/3/1"), new TableColors(RED, RED), 90, 0, true, 0, 0, false, 20_000L, false);
        return new ColorCardsSnapshot(DIM, BlockPos.ZERO, TABLE_ID, ROUND_ID,
                List.of(new SeatEntry(0, PLAYER, "Alice", hand.size())),
                Optional.of(table), Optional.of(new Personal(0, hand, Optional.of(decision))),
                Optional.empty(), 0L, Optional.empty());
    }
}
