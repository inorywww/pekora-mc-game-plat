package dev.gameplat.common.client.texasholdem;

import dev.gameplat.engine.games.texasholdem.HoldemView;
import dev.gameplat.engine.games.texasholdem.HoldemView.Seat;
import dev.gameplat.engine.games.texasholdem.betting.BetDecision;
import dev.gameplat.engine.games.texasholdem.betting.BetOptions;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import org.junit.Test;

import java.util.List;
import java.util.Map;
import java.util.Optional;

import static dev.gameplat.engine.games.texasholdem.betting.BetDecision.Action.*;
import static org.junit.Assert.*;

public class HoldemHelpTest {
    private static HoldemView view(Seat... seats) {
        return new HoldemView(1, 8, 1, 2, 3, 200, List.of(seats), List.of(), List.of(),
                Map.of(), Optional.empty(), Optional.empty());
    }

    private static void message(Component value, String key, Object... args) {
        var content = (TranslatableContents) value.getContents();
        assertEquals("gui.pekora_game_plat.texas_holdem.help." + key, content.getKey());
        assertArrayEquals(args, content.getArgs());
    }

    private static BetDecision decision(int paid, int balance, int target, boolean raise) {
        return new BetDecision(123, 2, new BetOptions(paid, balance, target, 40, 150, raise));
    }

    @Test
    public void delayedHoverRestartsOnLeaveButtonChangeOrLostFocus() {
        var help = new HoldemHelp();
        assertFalse(help.ready(CALL, 0));
        assertFalse(help.ready(CALL, 599));
        assertTrue(help.ready(CALL, 600));
        assertFalse(help.ready(FOLD, 650));
        assertTrue(help.ready(FOLD, 1250));
        assertFalse(help.ready(null, 1260));
        assertFalse(help.ready(FOLD, 1850));
        assertFalse(help.ready(BetOptions.Kind.ALL_IN, 2500));
        assertTrue(help.ready(BetOptions.Kind.ALL_IN, 3100));
        help.clear();
        assertFalse(help.ready(BetOptions.Kind.ALL_IN, 3800));
    }

    @Test
    public void tightEditorShowsOnlyOneLineAndRestoresTheCurrentPreview() {
        var layout = HoldemLayout.screen(445, 254, 0, true);
        var help = new HoldemHelp();
        var a = new BetOptions(0, 990, 30, 30, 90, true);
        var preview = Optional.of(a.previewRaiseTo(60));
        var idle = help.amountText(layout, false, a, preview, null, 0);
        assertNull(idle.above());
        assertEquals(HoldemHud.text("payment", 60, 60, 930), idle.line());
        long now = 0;
        for (var choice : a.shortcuts()) {
            assertEquals(idle, help.amountText(layout, false, a, preview, choice, now));
            assertEquals(idle, help.amountText(layout, false, a, preview, choice, now + 599));
            var shown = help.amountText(layout, false, a, preview, choice, now + 600);
            assertEquals(HoldemHelp.shortcut(choice, a), shown.line());
            assertNull(shown.above());
            now += 700;
        }
        var changed = Optional.of(a.previewRaiseTo(90));
        var restored = help.amountText(layout, false, a, changed, null, now);
        assertEquals(HoldemHud.text("payment", 90, 90, 900), restored.line());
        assertNull(restored.above());
        var invalid = help.amountText(layout, false, a, Optional.empty(), null, now + 1);
        assertEquals(HoldemHud.text("range", 60, 990), invalid.line());
        assertEquals(HoldemStyle.ERROR, invalid.color());
    }

    @Test
    public void spaciousEditorSeparatesTheHintFromThePayment() {
        var layout = HoldemLayout.screen(640, 360, 0, true);
        var help = new HoldemHelp();
        var a = decision(10, 990, 60, true).amounts();
        var preview = Optional.of(a.previewRaiseTo(100));
        var half = a.shortcuts().get(1);
        var idle = help.amountText(layout, false, a, preview, half, 0);
        var shown = help.amountText(layout, false, a, preview, half, 600);
        assertNull(idle.above());
        assertEquals(idle.line(), shown.line());
        message(shown.above(), "half", 200, 100, 160);
        assertEquals(idle, help.amountText(layout, false, a, preview, null, 650));
    }

    @Test
    public void actualLegalOptionsDecideThePromptAndShortRaiseUsesTheGap() {
        var v = view(new Seat(1, 0, 0, 85, 85, false));
        message(HoldemHelp.prompt(v, decision(60, 940, 85, false)), "locked", 25);
        message(HoldemHelp.prompt(v, decision(60, 940, 85, true)), "gap", 60, 85, 25);
        message(HoldemHelp.prompt(v, decision(10, 990, 85, false)), "call_only", 75);
        message(HoldemHelp.prompt(v, decision(10, 35, 60, false)), "short", 50, 35);
        message(HoldemHelp.prompt(v, decision(10, 50, 60, false)), "exact", 50);
        message(HoldemHelp.prompt(v, decision(20, 980, 20, true)), "covered", 20);
        message(HoldemHelp.prompt(v, decision(0, 980, 0, true)), "check");
    }

    @Test
    public void shortcutsCountTheCallFirstAndFoldIncludesEarlierStreets() {
        var d = decision(10, 990, 60, true);
        var a = d.amounts();
        message(HoldemHelp.prompt(view(), d), "gap", 10, 60, 50);
        message(HoldemHelp.action(FOLD, a, 110), "fold", 110);
        message(HoldemHelp.action(CALL, a, 10), "call", 50, 60, 940);
        message(HoldemHelp.shortcut(a.shortcuts().get(0), a), "minimum", 100, 90);
        message(HoldemHelp.shortcut(a.shortcuts().get(1), a), "half", 200, 100, 160);
        message(HoldemHelp.shortcut(a.shortcuts().get(2), a), "pot", 200, 260);
        message(HoldemHelp.shortcut(a.shortcuts().get(3), a), "all", 990, 1000);
    }

    @Test
    public void allInScopeUsesHandTotalsAndChecksForExistingShorterStacks() {
        var self = new Seat(2, 1, 35, 110, 10, false);
        var high = new Seat(1, 0, 840, 160, 60, false);
        var low = new Seat(3, 2, 0, 80, 0, false);
        message(HoldemHelp.pool(view(self, high), 2), "main", 145);
        message(HoldemHelp.pool(view(self, high, low), 2), "side", 145);
        message(HoldemHelp.pool(view(self, high), 1), "matched");
    }

    @Test
    public void confirmationBetweenTimerAndOriginalClickAcrossScales() {
        for (int w : List.of(320, 427, 480, 640, 960)) {
            for (int h = 240; h <= 540; h++) {
                for (int hud : List.of(0, 25, 54, 100)) {
                    var layout = HoldemLayout.screen(w, h, hud, true);
                    int y = HoldemHelp.confirmY(layout);
                    int body = HoldemHelp.confirmBody(layout);
                    assertTrue(body >= 50);
                    assertTrue(y + 20 < layout.actionY());
                    assertTrue(y - body >= layout.boardBottom() + HoldemLayout.CAPTION_HEIGHT);
                }
            }
        }
    }
}
