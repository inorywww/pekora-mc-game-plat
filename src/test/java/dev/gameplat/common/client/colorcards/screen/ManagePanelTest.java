package dev.gameplat.common.client.colorcards.screen;

import dev.gameplat.common.client.colorcards.DecisionSamples;
import dev.gameplat.common.game.colorcards.network.request.ColorCardsManageRequest;
import dev.gameplat.common.game.colorcards.view.ColorCardsSnapshot;
import dev.gameplat.common.game.colorcards.view.ColorCardsSnapshot.ManageCaps;
import dev.gameplat.engine.games.colorcards.view.Settlement;
import org.junit.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.Assert.*;

public class ManagePanelTest {
    private final List<ColorCardsManageRequest> sent = new ArrayList<>();
    private final ManagePanel panel = new ManagePanel(sent::add);
    private final ColorCardsSnapshot view = managed(new ManageCaps(false, true, true, 1));

    private static ColorCardsSnapshot managed(ManageCaps caps) {
        var v = DecisionSamples.penalty(2, "red/reverse/1");
        return new ColorCardsSnapshot(v.dimension(), v.center(), v.tableId(), v.roundId(), v.seats(),
                v.table(), v.personal(), v.settlement(), 0, v.announcedPlayer(), caps);
    }

    @Test
    public void pressingGearRowsOrConfirmationOnlyIdentifiesTheTarget() {
        var gear = panel.target(view, 320, 240, 300, 16);
        assertEquals(ManagePanel.Action.OPEN, gear.action());
        assertFalse(panel.open());
        panel.click(view, 320, 240, 300, 16);
        panel.reveal(ColorCardsUiLayout.manageButtons(320, view), 1);
        var yieldSeat = panel.target(view, 320, 240, 250, 36);
        var clear = panel.target(view, 320, 240, 250, 58);
        assertNotEquals(gear, panel.target(view, 320, 240, 300, 16));
        assertNotEquals(yieldSeat, clear);
        assertFalse(panel.confirming());
        panel.click(view, 320, 240, 250, 36);
        var confirm = ColorCardsUiLayout.confirmBox(320, 240).confirmButton();
        var first = panel.target(view, 320, 240, confirm.x(), confirm.y());
        assertEquals(ManagePanel.Action.CONFIRM, first.action());
        assertEquals(yieldSeat.row(), first.row());
        panel.cancel();
        panel.click(view, 320, 240, 250, 58);
        assertNotEquals(first, panel.target(view, 320, 240, confirm.x(), confirm.y()));
        assertTrue(sent.isEmpty());
    }

    @Test
    public void onlyClearingOrYieldingUsesDestructiveColors() {
        var choices = ColorCardsUiLayout.manageButtons(427, view);
        assertEquals(2, choices.size());
        assertTrue(ManagePanel.danger(choices.get(0)));
        assertTrue(ManagePanel.danger(choices.get(1)));
        assertFalse(ManagePanel.danger(ColorCardsUiLayout.confirmBox(427, 240).cancelButton()));
    }

    @Test
    public void gearRequiresManagementBeyondResumeAndFitsSmallScreen() {
        assertTrue(ColorCardsUiLayout.gear(320, managed(ManageCaps.NONE)).isEmpty());
        assertTrue(ColorCardsUiLayout.gear(320, managed(new ManageCaps(true, false, false, 3))).isEmpty());
        for (int width : new int[]{320, 427, 854}) {
            var gear = ColorCardsUiLayout.gear(width, view).orElseThrow();
            assertTrue(gear.contains(width - 12, 10));
            var rows = ColorCardsUiLayout.manageButtons(width, view);
            assertEquals(2, rows.size());
            int bottom = gear.y() + gear.size();
            for (var row : rows) {
                assertTrue(row.x() > width / 2 && row.x() + row.width() <= width);
                assertTrue(row.y() > bottom);
                bottom = row.y() + row.height();
            }
            assertTrue(bottom < 240);
        }
    }

    @Test
    public void cancelStepsBackOneLayerAndOutsideClickNeverFallsThrough() {
        openFirst(view);
        panel.cancel();
        assertFalse(panel.confirming());
        assertTrue(panel.open());
        panel.cancel();
        assertFalse(panel.open());
        panel.click(view, 320, 240, 300, 16);
        assertTrue(panel.click(view, 320, 240, 80, 150));
        assertFalse(panel.open());
        assertTrue(sent.isEmpty());
    }

    @Test
    public void interruptionDiscardsBothLayersWithoutSubmitting() {
        openFirst(view);
        panel.close();
        assertFalse(panel.confirming());
        assertFalse(panel.open());
        assertTrue(sent.isEmpty());
    }

    private void openFirst(ColorCardsSnapshot snapshot) {
        assertTrue(panel.click(snapshot, 320, 240, 300, 16));
        panel.reveal(ColorCardsUiLayout.manageButtons(320, snapshot), 1);
        assertTrue(panel.click(snapshot, 320, 240, 250, 36));
        assertTrue(panel.confirming());
    }

    private void confirm(ColorCardsSnapshot snapshot) {
        var button = ColorCardsUiLayout.confirmBox(320, 240).confirmButton();
        panel.click(snapshot, 320, 240, button.x() + 4, button.y() + 4);
    }

    @Test
    public void resumeOnlyPromptsForMaidReplacementAndNeverSendsOnCancelOrStaleState() {
        var replace = managed(new ManageCaps(true, false, false, 17, true));
        var resume = new ColorCardsUiLayout.Button(ColorCardsUiLayout.ButtonKind.RESUME_MATCH, 0, 0, 88, 20, true);
        panel.resume(replace, resume);
        assertTrue(panel.open());
        assertTrue(panel.confirming());
        assertTrue(sent.isEmpty());
        panel.cancel();
        assertFalse(panel.open());
        assertFalse(panel.confirming());
        panel.resume(replace, resume);
        var plain = managed(new ManageCaps(true, false, false, 17));
        confirm(plain);
        assertFalse(panel.confirming());
        assertFalse(panel.open());
        assertTrue(sent.isEmpty());
        panel.resume(replace, resume);
        confirm(replace);
        assertFalse(panel.open());
        assertEquals(ColorCardsManageRequest.Kind.RESUME_WITH_REPLACEMENT, sent.get(0).kind());
        assertEquals(17, sent.get(0).revision());
        panel.resume(plain, resume);
        assertFalse(panel.confirming());
        assertEquals(ColorCardsManageRequest.Kind.RESUME, sent.get(1).kind());
        assertEquals(2, sent.size());
    }

    @Test
    public void eachActionRequiresConfirmationAndDoubleClickSendsOnlyOnce() {
        var cases = List.of(view, managed(new ManageCaps(false, false, true, 2)));
        var kinds = List.of(ColorCardsManageRequest.Kind.YIELD, ColorCardsManageRequest.Kind.CLEAR);
        for (int i = 0; i < cases.size(); i++) {
            var current = cases.get(i);
            openFirst(current);
            assertEquals(i, sent.size());
            assertFalse(panel.sync(current));
            confirm(current);
            confirm(current);
            assertEquals(i + 1, sent.size());
            assertEquals(kinds.get(i), sent.get(i).kind());
            assertEquals(current.manage().revision(), sent.get(i).revision());
            assertFalse(panel.open());
        }
    }

    @Test
    public void settlementClosesMenuInsteadOfLeavingAConfirmableAction() {
        openFirst(view);
        var settled = new ColorCardsSnapshot(view.dimension(), view.center(), view.tableId(), view.roundId(),
                view.seats(), Optional.empty(), Optional.empty(),
                Optional.of(new Settlement(view.roundId(), List.of())),
                0, view.announcedPlayer(), view.manage());
        assertTrue(panel.sync(settled));
        assertFalse(panel.open());
        assertFalse(panel.confirming());
        confirm(settled);
        assertTrue(sent.isEmpty());
    }

    @Test
    public void cannotRetargetConfirmationAfterSeatChangeOrRevocation() {
        var target = managed(new ManageCaps(false, false, true, 5));
        var changedTable = new ColorCardsSnapshot(view.dimension(), view.center(), UUID.randomUUID(),
                target.roundId(), view.seats(), view.table(), view.personal(), view.settlement(), 0,
                view.announcedPlayer(), target.manage());
        var changedRound = new ColorCardsSnapshot(view.dimension(), view.center(), target.tableId(),
                UUID.randomUUID(), view.seats(), view.table(), view.personal(), view.settlement(), 0,
                view.announcedPlayer(), target.manage());
        for (var changed : List.of(changedTable, changedRound, managed(ManageCaps.NONE),
                managed(new ManageCaps(false, false, true, 6)),
                managed(new ManageCaps(false, true, false, 5)))) {
            openFirst(target);
            confirm(changed);
            assertFalse(panel.confirming());
            assertFalse(panel.open());
            assertTrue(sent.isEmpty());
        }
    }

    @Test
    public void onlyVisibleMenuRowsCanOpenConfirmation() {
        assertFalse(panel.click(view, 320, 240, 250, 36));
        assertTrue(panel.click(view, 320, 240, 300, 16));
        assertTrue(panel.open());
        assertNull(panel.target(view, 320, 240, 250, 36));
        var rows = ColorCardsUiLayout.manageButtons(320, view);
        panel.reveal(rows, .4f);
        assertNotNull(panel.target(view, 320, 240, 250, 36));
        assertNull(panel.target(view, 320, 240, 250, 58));
        panel.reveal(rows, 1);
        assertNotNull(panel.target(view, 320, 240, 250, 58));
        assertTrue(panel.click(view, 320, 240, 250, 36));
        assertTrue(panel.confirming());
        assertTrue(sent.isEmpty());
    }
}
