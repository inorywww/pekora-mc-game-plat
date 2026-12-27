package dev.gameplat.common.client.colorcards.screen;

import dev.gameplat.common.client.colorcards.hand.DefensePreview;
import dev.gameplat.common.client.colorcards.hand.HandSelection;
import dev.gameplat.common.client.colorcards.input.CardPressGuard;
import dev.gameplat.common.client.colorcards.ring.TurnProgress;
import dev.gameplat.common.client.ui.UiIcon;
import dev.gameplat.common.game.colorcards.view.ColorCardsSnapshot;
import dev.gameplat.engine.games.colorcards.view.ColorCardsView.Action;
import org.junit.Test;

import java.util.List;

import static dev.gameplat.common.client.colorcards.DecisionSamples.*;
import static dev.gameplat.common.client.colorcards.hand.DefensePreview.Effect.*;
import static dev.gameplat.common.client.colorcards.screen.ColorCardsUiLayout.ButtonKind.*;
import static dev.gameplat.common.client.colorcards.input.CardInputMode.POINTER;
import static org.junit.Assert.*;

public class ResponseButtonsTest {
    private final HandSelection selection = new HandSelection();

    private List<ColorCardsUiLayout.Button> buttons(ColorCardsSnapshot v) {
        return ColorCardsUiLayout.actionButtons(320, 170, v, selection.evaluate(v));
    }

    @Test
    public void automaticResponsesOfferASingleCenteredButtonWithoutTimerText() {
        for (var action : List.of(Action.CONFIRM_SKIP, Action.PASS_EMPTY, Action.DRAW, Action.PASS_BONUS,
                Action.ACCEPT_PENALTY, Action.ACCEPT_LIGHTNING)) {
            var view = view(action, 8, 5, true, 1, List.of(card("blue/1/1")), List.of());
            var row = buttons(view);
            assertEquals(1, row.size());
            var button = row.get(0);
            assertTrue(button.enabled());
            assertEquals(action.name(), button.kind().name());
            assertEquals(160, button.x() + button.width() / 2);
            assertEquals(button, ColorCardsUiLayout.hitButton(row, 160, button.y() + 10).orElseThrow());
            assertTrue(ColorCardsUiLayout.hitButton(row, button.x() - 1, button.y()).isEmpty());
            assertTrue(ColorCardsUiLayout.hitButton(row, button.x() + button.width(), button.y()).isEmpty());
            assertFalse(selection.toggle(view, card("blue/1/1")));
            var label = ScreenStyle.buttonLabel(button, view);
            assertEquals("gui.pekora_game_plat.color_cards.btn_" + action.name().toLowerCase(java.util.Locale.ROOT),
                    ((net.minecraft.network.chat.contents.TranslatableContents) label.getContents()).getKey());
            assertTrue(label.getSiblings().isEmpty());
        }
    }

    @Test
    public void responseIconsAndAcceptAmountsFollowOnlyTheCurrentPenalty() {
        assertNull(DecisionOverlay.counterIcon(SELECT));
        assertEquals(UiIcon.REVERSE, DecisionOverlay.counterIcon(REFLECT));
        assertEquals(UiIcon.SKIP, DecisionOverlay.counterIcon(TRANSFER));
        assertEquals(UiIcon.STACK, DecisionOverlay.counterIcon(STACK));
        assertEquals(UiIcon.SHIELD, DecisionOverlay.counterIcon(CANCEL));
        var shield = List.of(card("none/shield/1"));
        var soda = view(Action.ACCEPT_LIGHTNING, 8, 5, true, 2, shield, shield);
        var ordinary = penalty(8, "none/shield/1");
        assertTrue(ScreenStyle.buttonLabel(buttons(soda).get(0), soda).getString().endsWith(" +5"));
        assertTrue(ScreenStyle.buttonLabel(buttons(ordinary).get(0), ordinary).getString().endsWith(" +8"));
    }

    @Test
    public void validResponsesSwitchLeftActionAndRightMeaning() {
        var v = penalty(4, "red/reverse/1", "red/skip/1", "blue/draw_two/1", "none/wild_draw_four/1",
                "none/shield/1", "blue/skip/1", "green/reverse/1");
        var before = buttons(v);
        assertEquals(ACCEPT_PENALTY, before.get(0).kind());
        assertEquals(CONFIRM_PLAY, before.get(1).kind());
        assertTrue(before.get(0).enabled());
        assertFalse(before.get(1).enabled());
        var expected = List.of(REFLECT, TRANSFER, STACK, STACK, CANCEL);
        var hand = v.personal().orElseThrow().hand();
        for (int i = 0; i < expected.size(); i++) {
            assertTrue(selection.toggle(v, hand.get(i)));
            var row = buttons(v);
            assertEquals(CLEAR_SELECTION, row.get(0).kind());
            assertEquals(before.get(0).x(), row.get(0).x());
            assertTrue(row.get(1).enabled());
            assertEquals(1, selection.selectedIds().size());
            assertEquals(expected.get(i), DefensePreview.from(v, selection.evaluate(v)).orElseThrow().effect());
        }
        assertFalse(selection.toggle(v, hand.get(5)));
        assertFalse(selection.toggle(v, hand.get(6)));
        selection.clear();
        assertEquals(before, buttons(v));
    }

    @Test
    public void limitDisablesStacksAndLeavesOnlyAcceptWhenNoCounterIsLegal() {
        var v = penalty(12, "red/reverse/1", "red/skip/1", "blue/draw_two/1", "none/wild_draw_four/1", "none/shield/1");
        var p = selection.evaluate(v);
        assertTrue(DefensePreview.from(v, p).orElseThrow().before().capped());
        assertEquals(3, p.interactiveIds().size());
        assertFalse(selection.toggle(v, card("blue/draw_two/1")));
        assertFalse(selection.toggle(v, card("none/wild_draw_four/1")));
        var blocked = penalty(12, "blue/draw_two/1");
        var preview = DefensePreview.from(blocked, selection.evaluate(blocked)).orElseThrow();
        assertEquals(12, preview.before().amount());
        assertEquals(preview.before(), preview.after());
        assertFalse(preview.hasTarget());
        var automatic = buttons(blocked);
        assertEquals(1, automatic.size());
        assertEquals(ACCEPT_PENALTY, automatic.get(0).kind());
    }

    @Test
    public void lightningSelectsOnlyShieldAndStartsFreshOrdinaryWindow() {
        var shield = card("none/shield/1");
        var skip = card("red/skip/1");
        var strike = view(Action.ACCEPT_LIGHTNING, 8, 5, true, 2, List.of(shield, skip), List.of(shield));
        assertEquals(ACCEPT_LIGHTNING, buttons(strike).get(0).kind());
        assertFalse(buttons(strike).get(1).enabled());
        assertFalse(selection.toggle(strike, skip));
        assertTrue(selection.toggle(strike, shield));
        assertEquals(CLEAR_SELECTION, buttons(strike).get(0).kind());
        assertTrue(buttons(strike).get(1).enabled());
        assertTrue(DefensePreview.from(strike, selection.evaluate(strike)).isEmpty());

        var next = view(Action.ACCEPT_PENALTY, 8, 0, true, 3, List.of(skip), List.of(skip));
        assertEquals(1, TurnProgress.sample(strike.table().orElseThrow(), 0, 9999).orElseThrow().remainingMillis());
        assertEquals(15000, TurnProgress.sample(next.table().orElseThrow(), 9999, 9999).orElseThrow().remainingMillis());
        assertEquals(ACCEPT_PENALTY, buttons(next).get(0).kind());
        assertFalse(buttons(next).get(1).enabled());
        assertTrue(selection.selectedIds().isEmpty());
        assertTrue(selection.toggle(next, skip));
        assertTrue(selection.evaluate(next).outcome().winning());
    }

    @Test
    public void doubleClickCannotAcceptBothPenaltiesAndNewDrawIsPlayable() {
        var shield = card("none/shield/1");
        var draw = card("blue/draw_two/1");
        var strike = view(Action.ACCEPT_LIGHTNING, 4, 3, true, 2, List.of(shield), List.of(shield));
        var next = view(Action.ACCEPT_PENALTY, 4, 0, true, 3, List.of(shield, draw), List.of(shield, draw));
        var left = buttons(strike).get(0);
        var guard = new CardPressGuard();
        guard.presented(strike, POINTER, false);
        assertTrue(guard.allowClick(strike, POINTER, false, left.x(), left.y(), 0));
        assertFalse(guard.allowClick(next, POINTER, false, left.x(), left.y(), 10));
        guard.presented(next, POINTER, false);
        assertFalse(guard.allowClick(next, POINTER, false, left.x(), left.y(), 80));
        assertTrue(guard.allowClick(next, POINTER, false, left.x(), left.y(), 500));
        assertTrue(selection.toggle(next, draw));
        assertEquals(6, DefensePreview.from(next, selection.evaluate(next)).orElseThrow().after().amount());
    }

    @Test
    public void bonusClearProtectsAutomaticCardsButAllowsOtherReplacements() {
        var clear = card("red/clear_color/1");
        var number = card("red/1/1");
        var skip = card("red/skip/1");
        var hand = List.of(clear, number, skip);
        var bonus = view(Action.PASS_BONUS, 0, 0, false, 1, hand, hand);

        assertTrue(selection.toggle(bonus, clear));
        assertEquals(2, selection.evaluate(bonus).outcome().clearCount());
        assertFalse(selection.toggle(bonus, number));
        assertEquals(List.of(clear.id()), selection.selectedIds());
        assertTrue(selection.toggle(bonus, skip));
        assertTrue(selection.evaluate(bonus).outcome().automatic().isEmpty());
        assertTrue(selection.toggle(bonus, number));
        assertEquals(List.of(number.id()), selection.selectedIds());
    }

    @Test
    public void bonusAllowsPassOrOneReplaceableCardAndNoDraw() {
        var first = card("red/1/1");
        var second = card("red/1/2");
        var hand = List.of(first, second, card("red/draw_two/1"));
        var bonus = view(Action.PASS_BONUS, 0, 0, false, 1, hand, hand);
        var row = buttons(bonus);
        assertEquals(PASS_BONUS, row.get(0).kind());
        assertEquals(CONFIRM_PLAY, row.get(1).kind());
        assertFalse(row.get(1).enabled());
        for (var card : hand) {
            assertTrue(selection.toggle(bonus, card));
            assertEquals(List.of(card), selection.evaluate(bonus).selected());
            assertEquals(CLEAR_SELECTION, buttons(bonus).get(0).kind());
            assertTrue(buttons(bonus).get(1).enabled());
        }
        selection.clear();
        assertEquals(row, buttons(bonus));
        var automatic = buttons(view(Action.PASS_BONUS, 0, 0, false, 2,
                List.of(card("blue/1/1")), List.of()));
        assertEquals(1, automatic.size());
        assertEquals(PASS_BONUS, automatic.get(0).kind());
    }
}
