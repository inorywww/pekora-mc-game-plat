package dev.gameplat.common.client.doudizhu;

import dev.gameplat.common.game.doudizhu.network.DoudizhuUpdate;
import dev.gameplat.common.game.doudizhu.network.Management;
import org.junit.After;
import org.junit.Test;

import java.util.List;
import java.util.Map;
import java.util.Optional;

import static dev.gameplat.common.client.doudizhu.DoudizhuClientTest.follow;
import static dev.gameplat.common.client.doudizhu.DoudizhuClientTest.view;
import static dev.gameplat.engine.games.doudizhu.round.Action.*;
import static org.junit.Assert.*;

public class DoudizhuFoldTest {
    @After
    public void reset() {
        DoudizhuClient.disconnect();
    }

    @Test
    public void passOnlyTurnTakesOverFromInspectionAndPreservesTheLocalPreselection() {
        var input = new MatchInput();
        var waiting = view("FOLLOW", 0, 11, 1);
        var auto = follow(40, 12, "SEATED", PASS);
        input.sync(null, waiting, false);
        input.inspect(true);
        input.startDrag(waiting, 0);
        var selected = input.selected();
        assertFalse(selected.isEmpty());
        input.sync(waiting, auto, false);
        assertTrue(input.pointer(auto));
        assertTrue(auto.automaticPass());
        assertEquals(List.of(PASS), MatchInput.choices(auto));
        assertFalse(input.dragging(0));
        assertFalse(input.inspecting());
        assertFalse(input.canInspect(auto));
        assertFalse(input.canPreselect(auto));
        assertFalse(input.selectable(auto));
        assertFalse(input.canPlay(auto));
        input.toggle(auto, auto.hand().get(1));
        input.inspect(false);
        assertTrue(input.pointer(auto));
        assertFalse(input.folded());
        assertEquals(selected, input.selected());
        input.sync(auto, waiting, false);
        assertFalse(input.pointer(waiting));
        assertEquals(selected, input.selected());
        input.inspect(true);
        assertTrue(input.canPreselect(waiting));
        assertTrue(input.selectable(waiting));
    }

    @Test
    public void directPassOpensWithoutInspectionAndFoldsLikeOtherDecisions() {
        var input = new MatchInput();
        var waiting = view("FOLLOW", 0, 11, 1);
        var auto = follow(40, 12, "SEATED", PASS);
        input.sync(null, waiting, false);
        input.sync(waiting, auto, false);
        assertTrue(input.pointer(auto));
        assertFalse(input.inspecting());
        assertEquals(MatchInput.Back.HANDLED, input.back(auto));
        assertTrue(input.folded());
        var refreshed = follow(39, 13, "SEATED", PASS);
        input.sync(auto, refreshed, false);
        assertFalse(input.pointer(refreshed));
        assertFalse(input.canInspect(refreshed));
        assertEquals(2, MatchHud.remainingSeconds(refreshed));
        input.sync(refreshed, refreshed, true);
        assertTrue(input.pointer(refreshed));
        input.back(refreshed);
        var choice = view("FOLLOW", 0, 13, 2, PLAY, PASS);
        input.sync(refreshed, choice, false);
        assertTrue(input.pointer(choice));
        input.back(choice);
        assertTrue(input.folded());
        input.sync(choice, auto, false);
        assertFalse(input.folded());
        assertTrue(input.pointer(auto));
        var paused = view("PAUSED", 0, 14, 3);
        input.sync(auto, paused, false);
        assertFalse(paused.automaticPass());
        assertTrue(input.pointer(paused));
        assertTrue(MatchInput.choices(paused).isEmpty());
    }

    @Test
    public void escapeUnwindsConfirmationMenuDragAndSelectionBeforeFolding() {
        var input = new MatchInput();
        var active = view("LEAD", 2, 1, 1, PLAY);
        input.sync(null, active, false);
        input.toggle(active, active.hand().get(0));
        input.openMenu();
        input.confirm(Management.YIELD, -1);
        input.back(active);
        assertNull(input.confirmation());
        assertTrue(input.menu());
        input.back(active);
        assertFalse(input.menu());
        input.startDrag(active, 0);
        assertTrue(input.selected().isEmpty());
        input.back(active);
        assertEquals(List.of(active.hand().get(0)), input.selected());
        input.back(active);
        assertTrue(input.selected().isEmpty());
        assertTrue(input.pointer(active));
        assertEquals(MatchInput.Back.HANDLED, input.back(active));
        assertFalse(input.pointer(active));
        assertEquals(MatchInput.Back.VANILLA, input.back(active));
        assertFalse(input.selectable(active));
    }

    @Test
    public void foldedDecisionSurvivesPresenceRefreshUntilRightClickOrNewDecision() {
        var input = new MatchInput();
        for (var pair : Map.of("CALL", CALL, "ROB", ROB, "DOUBLE", DOUBLE, "LEAD", PLAY, "FOLLOW", PLAY).entrySet()) {
            var active = view(pair.getKey(), 0, 1, 1, pair.getValue());
            input.sync(null, active, false);
            input.back(active);
            var refreshed = view(pair.getKey(), 0, 5, 3, pair.getValue());
            input.sync(active, refreshed, false);
            assertFalse(input.pointer(refreshed));
            assertFalse(input.canInspect(refreshed));
            input.sync(refreshed, refreshed, true);
            assertTrue(input.pointer(refreshed));
            assertFalse(input.menu());
            input.back(refreshed);
            var waiting = view("PLAY_PAUSE", 0, 6, 3);
            input.sync(refreshed, waiting, false);
            assertFalse(input.folded());
            assertFalse(input.pointer(waiting));
            input.sync(waiting, active, false);
            assertTrue(input.pointer(active));
        }
    }

    @Test
    public void newActionEndsInspectionAndReturningAfterDismountDoesNotReuseFold() {
        var input = DoudizhuClient.INPUT;
        var waiting = view("DOUBLE", 0, 1, 1);
        var active = view("LEAD", 0, 2, 1, PLAY);
        DoudizhuClient.accept(new DoudizhuUpdate(Optional.of(waiting), false));
        input.inspect(true);
        DoudizhuClient.accept(new DoudizhuUpdate(Optional.of(active), false));
        assertFalse(input.inspecting());
        input.back(active);
        assertTrue(input.folded());
        DoudizhuClient.accept(new DoudizhuUpdate(Optional.empty(), false));
        DoudizhuClient.accept(new DoudizhuUpdate(Optional.of(active), false));
        assertTrue(input.pointer(active));
        assertFalse(input.menu());
        var pause = view("PAUSED", 0, 3, 3);
        input.sync(active, pause, false);
        input.back(pause);
        assertFalse(input.pointer(pause));
        input.sync(pause, active, false);
        assertTrue(input.pointer(active));
        var result = view("SETTLED", 0, 4, 5);
        input.back(active);
        input.sync(active, result, false);
        assertTrue(input.pointer(result));
        assertEquals(MatchInput.Back.DISMISS, input.back(result));
    }

    @Test
    public void focusGuardRequiresEscapeReleaseAndIgnoresTheActivationClick() {
        var focus = new PokerFocus();
        focus.escapeHeld(true);
        assertFalse(focus.pressEscape());
        focus.escapeHeld(false);
        assertTrue(focus.pressEscape());
        assertFalse(focus.pressEscape());
        focus.interrupt();
        assertFalse(focus.acceptClick(1000));
        assertFalse(focus.pressEscape());
        focus.resume(1000);
        assertFalse(focus.acceptClick(1149));
        focus.resume(1130);
        assertTrue(focus.acceptClick(1150));
    }
}
