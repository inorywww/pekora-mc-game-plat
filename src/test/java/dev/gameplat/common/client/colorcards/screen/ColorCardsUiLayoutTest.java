package dev.gameplat.common.client.colorcards.screen;

import dev.gameplat.common.client.ClientColorCards;
import dev.gameplat.common.game.colorcards.network.update.ColorCardsUpdate.Panel;
import dev.gameplat.common.client.colorcards.hand.HandSelection;
import dev.gameplat.common.client.colorcards.screen.ColorCardsUiLayout.Button;
import dev.gameplat.common.client.colorcards.screen.ColorCardsUiLayout.ButtonKind;
import dev.gameplat.common.game.colorcards.view.ColorCardsSnapshot;
import dev.gameplat.common.game.colorcards.view.ColorCardsSnapshot.ManageCaps;
import dev.gameplat.common.game.colorcards.view.ColorCardsSnapshot.SeatEntry;
import dev.gameplat.engine.games.colorcards.PublicTimer;
import dev.gameplat.engine.games.colorcards.card.Card;
import dev.gameplat.engine.games.colorcards.card.CardColor;
import dev.gameplat.engine.games.colorcards.card.StandardDeck;
import dev.gameplat.engine.games.colorcards.rules.TableColors;
import dev.gameplat.engine.games.colorcards.view.ColorCardsView.Action;
import dev.gameplat.engine.games.colorcards.view.ColorCardsView.Decision;
import dev.gameplat.engine.games.colorcards.view.ColorCardsView.Personal;
import dev.gameplat.engine.games.colorcards.view.ColorCardsView.Table;
import dev.gameplat.engine.games.colorcards.view.ColorCardsView.Token;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import org.junit.Test;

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
        assertEquals(List.of(ButtonKind.DRAW, ButtonKind.CONFIRM_PLAY), before.stream().map(b -> b.kind()).toList());
        assertTrue(before.get(0).enabled());
        assertFalse(before.get(1).enabled());
        assertNonOverlapping(before);
        for (int width : List.of(240, 320, 427, 854)) {
            var row = ColorCardsUiLayout.actionButtons(width, 170, normal, selection.evaluate(normal));
            assertTrue(row.get(0).x() + row.get(0).width() <= width / 2 - 24);
            assertTrue(row.get(1).x() >= width / 2 + 24);
            assertTrue(row.get(0).x() >= 0 && row.get(1).x() + row.get(1).width() <= width);
        }

        assertTrue(selection.toggle(normal, card("red/5/1")));
        var after = ColorCardsUiLayout.actionButtons(480, 200, normal, selection.evaluate(normal));
        assertEquals(List.of(ButtonKind.CLEAR_SELECTION, ButtonKind.CONFIRM_PLAY),
                after.stream().map(b -> b.kind()).toList());
        assertTrue(after.get(0).enabled());
        assertTrue(after.get(1).enabled());
        assertEquals(before.get(0).x(), after.get(0).x());
        assertEquals(before.get(1).x(), after.get(1).x());
        assertEquals(ButtonKind.CONFIRM_PLAY,
                ColorCardsUiLayout.hitButton(after, after.get(1).x() + 5, after.get(1).y() + 5).orElseThrow().kind());
        assertNonOverlapping(after);

        // 1b. 牌堆耗尽（无 DRAW 动作）：仍显示摸牌按钮但禁用，选牌后允许重选。
        var noDrawSelection = new HandSelection();
        var noDraw = snapshot(Set.of(Action.PLAY), List.of(card("red/5/1")), true, List.of(), hand);
        var noDrawBtns = ColorCardsUiLayout.actionButtons(480, 200, noDraw, noDrawSelection.evaluate(noDraw));
        assertFalse(noDrawBtns.get(0).enabled());
        assertEquals(List.of(ButtonKind.DRAW, ButtonKind.CONFIRM_PLAY), noDrawBtns.stream().map(b -> b.kind()).toList());
        assertTrue(noDrawSelection.toggle(noDraw, card("red/5/1")));
        var noDrawSelected = ColorCardsUiLayout.actionButtons(480, 200, noDraw, noDrawSelection.evaluate(noDraw));
        assertEquals(List.of(ButtonKind.CLEAR_SELECTION, ButtonKind.CONFIRM_PLAY),
                noDrawSelected.stream().map(b -> b.kind()).toList());
        assertNonOverlapping(noDrawSelected);

        // 2. 选色由圆盘独占，原色也允许选择。
        var chooseColor = snapshot(Set.of(Action.CHOOSE_COLOR), List.of(), false,
                List.of(RED, YELLOW, BLUE, GREEN), hand);
        var colorBtns = ColorCardsUiLayout.actionButtons(480, 200, chooseColor, selection.evaluate(chooseColor));
        assertTrue(colorBtns.isEmpty());
        assertTrue(ColorWheel.decision(normal).isEmpty());
        var d = ColorWheel.decision(chooseColor).orElseThrow();
        var w = new dev.gameplat.common.client.colorcards.hand.HandArea.Wheel(100, 80, 36);
        assertEquals(RED, ColorWheel.choice(w, d, 83, 63).orElseThrow());
        assertTrue(ColorWheel.choice(w, d, 100, 80).isEmpty());
        var restricted = new Decision(d.token(), d.actions(), List.of(), false, List.of(BLUE));
        assertTrue(ColorWheel.choice(w, restricted, 83, 63).isEmpty());
        assertEquals(BLUE, ColorWheel.choice(w, restricted, 83, 97).orElseThrow());

        // 3. 无护盾时仅本人得到一个可直接点击的接受按钮。
        var undefendedBolt = snapshot(Set.of(Action.ACCEPT_LIGHTNING), List.of(), false, List.of(), hand);
        var boltBtns = ColorCardsUiLayout.actionButtons(480, 200, undefendedBolt, selection.evaluate(undefendedBolt));
        assertEquals(List.of(ButtonKind.ACCEPT_LIGHTNING), boltBtns.stream().map(Button::kind).toList());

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
        var pausedTable = new Table(card("red/3/1"), new TableColors(RED, RED), 90, 0, true, 0, 0, false, 20_000L, true,
                new PublicTimer(1, 30_000L));
        var unauthorized = new ColorCardsSnapshot(DIM, BlockPos.ZERO, TABLE_ID, ROUND_ID,
                List.of(new SeatEntry(0, PLAYER, "Alice", hand.size())),
                Optional.of(pausedTable), Optional.of(new Personal(0, hand, Optional.empty())),
                Optional.empty(), 0L, Optional.empty());
        assertTrue(ColorCardsUiLayout.pausedActionButton(480, 200, unauthorized).isEmpty());
        var pausedParticipant = new ColorCardsSnapshot(DIM, BlockPos.ZERO, TABLE_ID, ROUND_ID,
                unauthorized.seats(), unauthorized.table(), unauthorized.personal(),
                Optional.empty(), 0L, Optional.empty(), new ManageCaps(true, true, true, List.of(), 8));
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
                new ManageCaps(false, true, true, List.of(1), 7));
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
    public void brokenCombinationExplainsOnlyOnPlayHover() {
        var cards = List.of(card("red/5/1"), card("red/6/1"), card("red/7/1"));
        var v = snapshot(Set.of(Action.PLAY), cards, true, List.of(), cards);
        var sel = new HandSelection();
        assertTrue(ScreenStyle.decisionHint(sel.evaluate(v), true).isEmpty());
        sel.toggle(v, cards.get(0));
        sel.toggle(v, cards.get(1));
        assertTrue(ScreenStyle.decisionHint(sel.evaluate(v), false).isEmpty());
        assertTrue(ScreenStyle.decisionHint(sel.evaluate(v), true).isPresent());
        sel.toggle(v, cards.get(2));
        assertTrue(ScreenStyle.decisionHint(sel.evaluate(v), true).isEmpty());
        sel.toggle(v, cards.get(1));
        assertTrue(ScreenStyle.decisionHint(sel.evaluate(v), true).isPresent());
    }

    @Test
    public void autoDrawAndNormalActionsLockTheirWholeRowsAfterSubmission() {
        var cards = List.of(card("red/4/1"), card("red/5/1"), card("red/6/1"));
        var sel = new HandSelection();
        var auto = snapshot(Set.of(Action.DRAW), List.of(), true, List.of(), cards);
        var automatic = ColorCardsUiLayout.actionButtons(320, 170, auto, sel.evaluate(auto));
        assertEquals(List.of(ButtonKind.DRAW), automatic.stream().map(Button::kind).toList());
        assertTrue(automatic.get(0).enabled());
        try {
            ClientColorCards.replace(Optional.of(auto), Panel.OPEN, 0);
            assertTrue(ClientColorCards.beginSubmission(TABLE_ID, new Token(ROUND_ID, 1, 0)));
            assertFalse(ClientColorCards.beginSubmission(TABLE_ID, new Token(ROUND_ID, 1, 0)));
            assertFalse(ColorCardsUiLayout.actionButtons(320, 170, auto, sel.evaluate(auto)).get(0).enabled());
        } finally {
            ClientColorCards.disconnect();
        }
        var v = snapshot(Set.of(Action.PLAY, Action.DRAW), cards, true, List.of(), cards);
        sel.toggle(v, cards.get(0));
        sel.toggle(v, cards.get(1));
        var partial = ColorCardsUiLayout.actionButtons(320, 170, v, sel.evaluate(v));
        assertTrue(partial.get(0).enabled());
        assertFalse(partial.get(1).enabled());
        sel.toggle(v, cards.get(2));
        sel.toggle(v, cards.get(1));
        assertFalse(ColorCardsUiLayout.actionButtons(320, 170, v, sel.evaluate(v)).get(1).enabled());
        sel.toggle(v, cards.get(2));
        try {
            ClientColorCards.replace(Optional.of(v), Panel.OPEN, 0);
            assertTrue(ClientColorCards.beginSubmission(TABLE_ID, new Token(ROUND_ID, 1, 0)));
            var locked = ColorCardsUiLayout.actionButtons(320, 170, v, sel.evaluate(v));
            assertEquals(2, locked.size());
            assertTrue(locked.stream().noneMatch(ColorCardsUiLayout.Button::enabled));
            assertEquals(List.of(cards.get(0)), sel.evaluate(v).selected());
        } finally {
            ClientColorCards.disconnect();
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
        var table = new Table(card("red/3/1"), new TableColors(RED, RED), 90, 0, true, 0, 0, false, 30_000L, false,
                new PublicTimer(1, 30_000L));
        return new ColorCardsSnapshot(DIM, BlockPos.ZERO, TABLE_ID, ROUND_ID,
                List.of(new SeatEntry(0, PLAYER, "Alice", hand.size())),
                Optional.of(table), Optional.of(new Personal(0, hand, Optional.of(decision))),
                Optional.empty(), 0L, Optional.empty());
    }
}
