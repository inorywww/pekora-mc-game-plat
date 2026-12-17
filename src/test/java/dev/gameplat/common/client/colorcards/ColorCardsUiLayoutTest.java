package dev.gameplat.common.client.colorcards;

import com.google.gson.JsonParser;
import dev.gameplat.common.client.colorcards.ColorCardsUiLayout.ButtonKind;
import dev.gameplat.common.game.colorcards.network.ColorCardsSnapshot;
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
    }

    @Test
    public void zhCnAndEnUsLanguageFilesHaveIdenticalKeys() throws Exception {
        Set<String> zhKeys = readKeys("/assets/pekora_game_plat/lang/zh_cn.json");
        Set<String> enKeys = readKeys("/assets/pekora_game_plat/lang/en_us.json");
        assertEquals("Language key sets must match exactly", zhKeys, enKeys);
        assertTrue(zhKeys.contains("gui.pekora_game_plat.color_cards.btn_play"));
        assertTrue(zhKeys.contains("gui.pekora_game_plat.color_cards.close_settlement"));
        assertTrue(zhKeys.contains("gui.pekora_game_plat.color_cards.btn_exit_spectating"));
    }

    private static Set<String> readKeys(String resource) throws Exception {
        try (var stream = ColorCardsUiLayoutTest.class.getResourceAsStream(resource)) {
            assertNotNull("Missing language resource: " + resource, stream);
            var obj = JsonParser.parseReader(new InputStreamReader(stream, StandardCharsets.UTF_8)).getAsJsonObject();
            return obj.keySet();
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
