package dev.gameplat.common.client.texasholdem;

import dev.gameplat.common.game.texasholdem.network.HoldemAction;
import dev.gameplat.common.game.texasholdem.network.HoldemDrivers;
import dev.gameplat.common.game.texasholdem.network.HoldemMotion;
import dev.gameplat.engine.control.ComputerAppearance;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import org.junit.Test;

import java.util.List;
import java.util.Map;
import java.util.Set;

import static dev.gameplat.common.game.texasholdem.network.HoldemAction.Kind.*;
import static dev.gameplat.common.game.texasholdem.network.HoldemAction.Source.*;
import static org.junit.Assert.*;

public class HoldemFeedTest {
    private static final HoldemAction SHOVE = new HoldemAction(1, 0, 3, ALL_IN, 1400, 1390, PLAYER);
    private static final HoldemAction CALLER = new HoldemAction(2, 0, 1, CALL, 50, 50, PLAYER);

    private static HoldemFrame frame(long elapsed, HoldemAction... actions) {
        var motion = HoldemMotion.still(0).withEvents(4, false, List.of(actions));
        return new HoldemFrame(motion, 0, elapsed, 0, -1, 0);
    }

    @Test
    public void snapshotsRetainRowsAcrossTransitionsButExpireOnlyTheTransientPopup() {
        var entry = new HoldemAction(1, 240, 14, SMALL_BLIND, 10, 10, SYSTEM);
        var second = new HoldemAction(2, 480, 3, BIG_BLIND, 20, 20, SYSTEM);
        var early = frame(239, entry, second);
        assertTrue(HoldemFeed.at(early).rows().isEmpty());
        assertEquals(0, HoldemFeed.debit(early, 14));
        assertEquals(List.of(entry), HoldemFeed.at(frame(240, entry, second)).rows());
        assertEquals(10, HoldemFeed.debit(frame(240, entry, second), 14));
        var both = HoldemFeed.at(frame(680, entry, second));
        assertEquals(second, both.notice(0));
        assertEquals(entry, both.notice(1));
        var later = HoldemFeed.at(frame(0, entry.earlier(4700), second.earlier(4700)));
        assertEquals(2, later.rows().size());
        assertEquals(0, later.opacity(later.notice(0)), 0);
        assertTrue(HoldemFeed.at(frame(0)).rows().isEmpty());
    }

    @Test
    public void opacityAndRiseFollowOnlyServerAge() {
        for (var action : List.of(SHOVE, CALLER)) {
            int life = action == SHOVE ? 3000 : 2500;
            assertEquals(0, HoldemFeed.at(frame(0, action)).opacity(action), 0);
            var half = HoldemFeed.at(frame(100, action));
            assertEquals(.5f, half.opacity(action), .001f);
            assertEquals(.5f, half.rise(action), .001f);
            assertEquals(1, HoldemFeed.at(frame(200, action)).opacity(action), 0);
            assertEquals(1, HoldemFeed.at(frame(life - 300, action)).opacity(action), 0);
            assertEquals(.5f, HoldemFeed.at(frame(life - 150, action)).opacity(action), .001f);
            assertEquals(0, HoldemFeed.at(frame(life, action)).opacity(action), 0);
        }
    }

    @Test
    public void thirdNoticeEvictsShovePermanentlyAndSystemEntriesAreSilent() {
        var fold = new HoldemAction(3, 0, 27, FOLD, 0, 0, MANAGED);
        var flop = new HoldemAction(4, 0, -1, FLOP, 0, 0, SYSTEM);
        var feed = HoldemFeed.at(frame(2550, SHOVE.earlier(200), CALLER.earlier(100), fold, flop));
        assertEquals(4, feed.rows().size());
        assertEquals(fold, feed.notice(0));
        assertEquals(CALLER.seat(), feed.notice(1).seat());
        assertEquals(0, feed.opacity(feed.notice(0)), 0);
        assertTrue(feed.opacity(feed.rows().get(0)) > 0);
        var refund = new HoldemAction(5, 0, 3, REFUND, 800, 0, SYSTEM);
        assertNull(HoldemFeed.at(frame(200, flop, refund)).notice(0));
        assertEquals(0, HoldemFeed.debit(frame(200, refund), 3));
    }

    private static TranslatableContents contents(Component component) {
        return (TranslatableContents) component.getContents();
    }

    @Test
    public void namesAndAmountsDistinguishActualPaymentFromTargetAndAutomaticFromManual() {
        var raise = new HoldemAction(1, 0, 7, RAISE, 160, 150, PLAYER);
        var call = new HoldemAction(2, 0, 8, ALL_IN_CALL, 580, 580, PLAYER);
        assertEquals(150, HoldemFeed.debit(frame(20, raise), 7));
        assertEquals(0, HoldemFeed.debit(frame(1540, raise), 7));
        assertEquals(160, contents(HoldemFeed.action(raise)).getArgs()[0]);
        assertEquals(580, contents(HoldemFeed.action(call)).getArgs()[0]);
        assertEquals(1400, contents(HoldemFeed.action(SHOVE)).getArgs()[0]);
        assertEquals(50, contents(HoldemFeed.action(CALLER)).getArgs()[0]);
        for (var source : List.of(PLAYER, TIMEOUT, MANAGED)) {
            String prefix = source == PLAYER ? "." : source == TIMEOUT ? ".feed.timeout_" : ".feed.managed_";
            for (var kind : List.of(FOLD, CHECK)) {
                var action = new HoldemAction(1, 0, 0, kind, 0, 0, source);
                assertTrue(contents(HoldemFeed.action(action)).getKey().endsWith(prefix + (kind == FOLD ? "fold" : "check")));
            }
        }
    }

    @Test
    public void stageExplainsChecksBeforeTheNextCardAndReplacesItAfterTheFlip() {
        var motion = HoldemMotion.still(3);
        var start = new HoldemFrame(motion, 4, 0, 0, -1, 0);
        var reveal = new HoldemFrame(motion, 4, motion.flipStart(3), 0, -1, 0);
        var seen = new HoldemFrame(motion, 4, motion.flipStart(3) + motion.flipDuration() / 2, 0, -1, 0);
        assertTrue(contents(HoldemFeed.stage(start)).getKey().endsWith(".feed.checks"));
        assertTrue(contents(HoldemFeed.stage(reveal)).getKey().endsWith(".feed.next_turn"));
        assertTrue(contents(HoldemFeed.stage(seen)).getKey().endsWith(".feed.turn"));
    }

    @Test
    public void automaticSeatsShareThreeSecondsAndPlayersKeepFortyFive() {
        var d = new HoldemDrivers(Map.of(3, ComputerAppearance.ZOMBIE), Set.of(7), Map.of(), Set.of(9), Set.of(), Set.of());
        for (int seat : List.of(3, 7, 9)) {
            assertEquals(1, HoldemRing.fraction(d, seat, 3000), 0);
            assertEquals(.5f, HoldemRing.fraction(d, seat, 1500), 0);
        }
        assertEquals(.5f, HoldemRing.fraction(d, 4, 22500), 0);
    }

    @Test
    public void noticesAvoidControlsAndSmallestEditorStillLeavesRoomBesidePrivateCards() {
        for (int w : List.of(320, 427, 480, 640, 960)) {
            for (int h : List.of(240, 270, 360, 540)) {
                var layout = HoldemLayout.screen(w, h, 24, true);
                int above = HoldemLayout.BOARD_TEXT_HEIGHT + layout.boardCard(layout.boardWidth(120)) * 3 / 2;
                for (int below : List.of(layout.editorTop(), layout.actionY() - 62, layout.actionY() - 24)) {
                    var p = HoldemFeedback.place(layout, above, below);
                    assertTrue(p.scale() > .5);
                    if (p.center() == w / 2) {
                        assertTrue(p.bottom() + 6 < below);
                        assertTrue(p.bottom() - 52 * p.scale() >= above);
                    } else {
                        assertTrue(p.center() + 83 * p.scale() < w / 2 - layout.cardWidth(true) - 2);
                        assertTrue(p.bottom() - 52 * p.scale() > layout.actionY() + 20);
                    }
                }
            }
        }
        var layout = new HoldemLayout(640, 360);
        var regular = HoldemFeedback.place(layout, 52, layout.actionY() - 37);
        var editor = HoldemFeedback.place(layout, 52, layout.editorTop());
        assertEquals(320, editor.center());
        assertTrue(editor.bottom() < regular.bottom());
    }
}
