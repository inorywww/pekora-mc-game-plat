package dev.gameplat.common.client.input;

import dev.gameplat.engine.games.colorcards.rules.ColorCards;
import dev.gameplat.engine.games.doudizhu.Doudizhu;
import dev.gameplat.engine.registry.BuiltInGames;
import org.junit.Test;

import java.util.List;

import static dev.gameplat.common.client.input.TablePresentation.*;
import static org.junit.Assert.*;

public class TablePresentationTest {
    @Test
    public void foregroundOwnerKeepsPriorityDuringOverlayFocusLossAndOtherScreens() {
        for (int mask = 0; mask < 8; mask++) {
            assertEquals(mask != 1, covered((mask & 1) != 0, (mask & 2) != 0, (mask & 4) != 0));
        }
        for (var passive : List.of(COVERED, WORLD, ROOM)) {
            assertFalse(passive.hideHotbar());
            assertFalse(passive.acceptsShortcuts(true, true));
        }
    }

    @Test
    public void samePolicyForWaitingInspectFoldDecisionManagementAndSettlement() {
        for (var game : BuiltInGames.REGISTRY.definitions()) {
            var id = game.id();
            for (var timed : List.of(true, false)) {
                var hud = match(id, false, true, timed);
                assertEquals(Layer.HUD, hud.layer());
                assertTrue(hud.acceptsShortcuts(true, false));
                assertFalse(hud.acceptsShortcuts(false, true));
                assertFalse(hud.hideHotbar());
                var pointer = match(id, true, true, timed);
                assertEquals(Layer.SCREEN, pointer.layer());
                assertFalse(pointer.acceptsShortcuts(true, false));
                assertTrue(pointer.acceptsShortcuts(false, true));
                assertEquals(timed, pointer.hideHotbar());
                var dialog = match(id, true, false, timed);
                assertFalse(dialog.acceptsShortcuts(false, true));
                assertFalse(dialog.acceptsShortcuts(true, false));
                assertEquals(timed, dialog.hideHotbar());
                for (var displayed : List.of(hud, pointer, dialog)) {
                    assertEquals(displayed, choose(true, List.of(WORLD, displayed)));
                    assertEquals(displayed, choose(false, List.of(displayed, WORLD)));
                }
            }
        }
    }

    @Test
    public void crossGameOverlapDoesNotPickAPlayerOrDispatchToTwoTables() {
        var colors = match(ColorCards.GAME.id(), true, true, true);
        var poker = match(Doudizhu.GAME.id(), false, true, false);
        assertEquals(WORLD, choose(true, List.of(colors, poker)));
        assertEquals(WORLD, choose(false, List.of(poker, colors)));
        assertEquals(ROOM, choose(true, List.of(WORLD, WORLD)));
        assertEquals(WORLD, choose(false, List.of(WORLD, WORLD)));
    }
}
