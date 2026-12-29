package dev.gameplat.common.client.texasholdem;

import dev.gameplat.common.game.texasholdem.network.HoldemDrivers;
import dev.gameplat.common.game.texasholdem.network.HoldemMotion;
import dev.gameplat.common.game.texasholdem.network.HoldemState;
import dev.gameplat.common.game.texasholdem.network.HoldemTableUpdate;
import dev.gameplat.common.game.texasholdem.network.HoldemTime;
import dev.gameplat.common.game.texasholdem.network.HoldemUpdate;
import dev.gameplat.engine.control.ComputerAppearance;
import dev.gameplat.engine.games.texasholdem.HoldemCard;
import dev.gameplat.engine.games.texasholdem.HoldemView;
import dev.gameplat.engine.games.texasholdem.betting.BetDecision;
import dev.gameplat.engine.games.texasholdem.betting.BetOptions;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.resources.ResourceLocation;
import org.junit.After;
import org.junit.Test;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static dev.gameplat.engine.games.texasholdem.betting.BetDecision.Action.*;
import static dev.gameplat.common.client.texasholdem.HoldemSubmission.Phase.*;
import static org.junit.Assert.*;

public class HoldemInputTest {
    private static final ResourceLocation WORLD = ResourceLocation.tryParse("minecraft:overworld");
    private static final UUID TABLE = new UUID(11, 12);
    private static final UUID ROUND = new UUID(13, 14);
    private static final Map<Integer, String> NAMES = Map.of(12, "甲", 23, "乙");
    private static final BetDecision DECISION = new BetDecision(784, 12, new BetOptions(10, 990, 60, 40, 150, true));

    private HoldemState state(int self, int seconds, long token) {
        return state(self, seconds, token, DECISION);
    }

    private HoldemState state(int self, int seconds, long token, BetDecision decision) {
        var view = new HoldemView(1, 4, 12, 12, 23, 150, List.of(
                new HoldemView.Seat(12, 0, 990, 10, 10, false),
                new HoldemView.Seat(23, 7, 940, 60, 60, false)),
                List.of(), self == -1 ? List.of() : HoldemCard.deck().subList(0, 2), Map.of(),
                Optional.empty(), Optional.empty());
        return new HoldemState(WORLD, BlockPos.ZERO, TABLE, ROUND, view, NAMES, self, 12, seconds, false,
                false, self >= 0, self >= 0 ? 34 : 0, token, self == 12 ? Optional.of(decision) : Optional.empty(), false,
                HoldemMotion.still(view.board().size()));
    }

    @After
    public void reset() { HoldemClient.clear(); }

    @Test
    public void hudHandoffDoesNotExposeDecisionsOrUnseatedViews() {
        for (boolean open : List.of(false, true)) {
            assertTrue(HoldemClient.drawAsHud(state(23, 20, 0), open));
            assertFalse(HoldemClient.drawAsHud(state(12, 20, 1), open));
            assertFalse(HoldemClient.drawAsHud(state(-1, 20, 0), open));
        }
    }

    private HoldemState paused(boolean replacing, boolean clearing) {
        var drivers = new HoldemDrivers(Map.of(), Set.of(23), Map.of(23, new UUID(7, 1)), Set.of(),
                Set.of(23), Set.of());
        return new HoldemState(WORLD, BlockPos.ZERO, TABLE, ROUND, state(12, 20, 53).view(), NAMES,
                12, 12, 20, true, true, true, 112, 0, Optional.empty(), clearing,
                HoldemMotion.still(0), drivers, true, replacing);
    }

    @Test
    public void turnBannerAndScoreOmitComputerPrefixButSeatTooltipKeepsIt() {
        var drivers = new HoldemDrivers(Map.of(23, ComputerAppearance.CAT), Set.of(), Map.of(), Set.of(),
                Set.of(), Set.of());
        var table = new HoldemState(WORLD, BlockPos.ZERO, TABLE, ROUND, state(12, 20, 53).view(), NAMES,
                12, -1, 0, false, false, false, 0, 0, Optional.empty(), false,
                HoldemMotion.still(0), drivers, false, false);
        assertEquals("CPU " + HoldemRing.scoreName(table, 23), HoldemRing.name(table, 23));
        assertEquals(HoldemRing.scoreName(table, 23), HoldemRing.turnName(table, 23));
        assertFalse(HoldemRing.turnName(table, 23).startsWith("CPU "));
        assertEquals("8 " + HoldemRing.scoreName(table, 23), HoldemAwards.seatLabel(table, table.view().seats().get(1)));
        assertEquals("1 甲", HoldemAwards.seatLabel(table, table.view().seats().get(0)));
        assertEquals("甲", HoldemRing.turnName(table, 12));
        var maid = paused(false, false);
        assertEquals(HoldemRing.name(maid, 23), HoldemRing.turnName(maid, 23));
        assertEquals("甲", HoldemRing.scoreName(table, 12));
        assertEquals("乙", HoldemRing.scoreName(paused(false, false), 23));
    }

    @Test
    public void replacementDialogHasItsOwnClickTargetAndBlocksRapidResumeClicks() {
        var input = new HoldemInput();
        var paused = paused(false, false);
        var confirm = paused(true, false);
        input.sync(paused);
        input.guardClick(100);
        assertFalse(input.matches(confirm));
        input.sync(confirm);
        assertFalse(input.matches(paused(false, true)));
        assertFalse(input.acceptsClick(200));
        assertTrue(input.acceptsClick(500));
        HoldemClient.receive(new HoldemUpdate(Optional.of(confirm), false));
        assertTrue(HoldemClient.pointer(confirm));
        assertTrue(input.submit(confirm, CALL, 0, 501).isEmpty());
    }

    @Test
    public void gearBlocksBettingAndEscOnlyClosesTheMenuBeforeTheEditor() {
        var input = new HoldemInput();
        var live = state(12, 20, 53);
        input.sync(live);
        input.edit(RAISE);
        input.amount().slide(60.0 / 900);
        assertTrue(input.amount().dragging());
        input.openMenu();
        input.sync(state(12, 19, 53));
        assertTrue(input.menu());
        assertFalse(input.amount().dragging());
        assertTrue(input.submit(live, RAISE, 160, 400).isEmpty());
        assertTrue(input.back());
        assertFalse(input.menu());
        assertEquals(160, input.target());
        input.openMenu();
        input.sync(state(12, 20, 54));
        assertFalse(input.menu());
        assertNull(input.amount());
        input.sync(state(-1, 20, 54));
        input.openMenu();
        assertFalse(input.menu());
        input.sync(paused(false, true));
        input.openMenu();
        assertFalse(input.menu());
    }

    @Test
    public void amountIsRoundTargetAndConfirmationsCannotMoveToANewWindow() {
        var input = new HoldemInput();
        input.sync(state(12, 20, 53));
        input.edit(BetDecision.Action.RAISE);
        assertEquals(100, input.target());
        input.select(160);
        input.select(99);
        input.select(1_000);
        assertEquals(160, input.target());
        assertEquals(new BetOptions.Payment(160, 150, 840), DECISION.amounts().previewRaiseTo(input.target()));
        input.confirmAllIn();
        input.sync(state(12, 19, 53));
        assertTrue(input.allIn());
        assertTrue(input.back());
        assertFalse(input.allIn());
        assertEquals(160, input.target());
        assertTrue(input.back());
        assertNull(input.raise());
        assertFalse(input.back());
        input.confirmAllIn();
        assertFalse(input.matches(state(12, 19, 54)));
        input.sync(state(12, 19, 54));
        assertFalse(input.allIn());
    }

    @Test
    public void legalActionsStayInTheirOwnSlotsEvenWithNoRaiseRightOrOnlyShortAllIn() {
        assertEquals(new HoldemInput.Slots(FOLD, CALL, RAISE), HoldemInput.slots(DECISION));
        assertEquals(new HoldemInput.Slots(null, CHECK, RAISE), slots(20, 980, 20, true));
        assertEquals(new HoldemInput.Slots(null, CHECK, BET), slots(0, 970, 0, true));
        assertEquals(new HoldemInput.Slots(null, CHECK, null), slots(20, 980, 20, false));
        assertEquals(new HoldemInput.Slots(FOLD, CALL, null), slots(10, 990, 60, false));
        assertEquals(new HoldemInput.Slots(FOLD, CALL, ALL_IN), slots(10, 75, 60, true));
        assertEquals(new HoldemInput.Slots(FOLD, ALL_IN, null), slots(10, 35, 60, false));
        assertEquals(new HoldemInput.Slots(FOLD, ALL_IN, null), slots(10, 50, 60, true));
    }

    private HoldemInput.Slots slots(int paid, int balance, int toMatch, boolean right) {
        return HoldemInput.slots(new BetDecision(1, 12, new BetOptions(paid, balance, toMatch, 40, 150, right)));
    }

    @Test
    public void onlyTheDisplayedLegalTargetCanBeSentOnce() {
        var input = new HoldemInput();
        var live = state(12, 20, 53);
        input.sync(live);
        input.edit(RAISE);
        var editor = input.amount();
        editor.pick(160);
        for (int invalid : List.of(-1, 0, 99, 1001)) {
            editor.pick(invalid);
            assertEquals(160, editor.target());
            assertTrue(input.submit(live, RAISE, invalid, 500).isEmpty());
        }
        assertEquals(new BetOptions.Payment(160, 150, 840), editor.preview());
        assertTrue(input.submit(live, RAISE, 100, 500).isEmpty());
        assertTrue(input.submit(live, CALL, 0, 500).isEmpty());
        assertEquals(160, input.submit(live, RAISE, 160, 500).orElseThrow().target());
        input.sync(state(12, 19, 53));
        assertTrue(input.submit(live, RAISE, 160, 1_000).isEmpty());
    }

    @Test
    public void betAndRaiseStepByTenWithoutRoundingSliderAmounts() {
        for (var options : List.of(DECISION.amounts(), new BetOptions(0, 847, 0, 20, 320, true))) {
            var amount = new HoldemAmount(options);
            int min = options.minRaiseTo();
            amount.slide(3.0 / (options.allInTo() - min));
            assertEquals(min + 3, amount.target());
            amount.step(1);
            assertEquals(min + 13, amount.target());
            amount.step(-1);
            assertEquals(min + 3, amount.target());
            amount.step(-1);
            assertEquals(min, amount.target());
            amount.pick(options.allInTo() - 4);
            amount.step(1);
            assertEquals(options.allInTo(), amount.target());
        }
    }

    @Test
    public void draggingClampsAtBothEndsAndAllInShortcutOnlyChangesThePreview() {
        var input = new HoldemInput();
        var live = state(12, 20, 53);
        input.sync(live);
        input.edit(RAISE);
        var amount = input.amount();
        amount.slide(-0.5);
        assertEquals(100, amount.target());
        amount.slide(0.5);
        assertEquals(550, amount.target());
        assertEquals(0.5, amount.fraction(), 0);
        amount.slide(1.5);
        assertEquals(1_000, amount.target());
        assertTrue(amount.dragging());
        amount.endDrag();
        assertFalse(amount.dragging());
        amount.step(-1);
        assertEquals(new BetOptions.Payment(990, 980, 10), amount.preview());
        amount.step(1);
        assertEquals(new BetOptions.Payment(1_000, 990, 0), amount.preview());
        for (var shortcut : DECISION.amounts().shortcuts()) {
            amount.pick(shortcut.target());
            assertEquals(shortcut.target(), input.target());
            assertFalse(input.allIn());
        }
        assertTrue(input.submit(live, RAISE, 1_000, 500).isEmpty());
        assertTrue(input.submit(live, ALL_IN, 1_000, 500).isEmpty());
        input.confirmAllIn();
        input.guardClick(500);
        assertTrue(input.submit(live, ALL_IN, 1_000, 749).isEmpty());
        assertTrue(input.submit(state(12, 20, 54), ALL_IN, 1_000, 750).isEmpty());
        assertTrue(input.submit(live, ALL_IN, 1_000, 750).isPresent());
        assertTrue(input.submit(live, ALL_IN, 1_000, 1_200).isEmpty());
    }

    @Test
    public void shortAllInCallAlsoRequiresSeparateConfirmationAndCannotBecomeANormalCall() {
        var input = new HoldemInput();
        var decision = new BetDecision(785, 12, new BetOptions(10, 35, 60, 40, 150, false));
        var live = state(12, 20, 54, decision);
        input.sync(live);
        assertEquals(new BetOptions.Payment(45, 35, 0), decision.amounts().previewCall());
        assertTrue(input.submit(live, ALL_IN, 45, 10).isEmpty());
        input.confirmAllIn();
        assertTrue(input.back());
        assertFalse(input.back());
        assertTrue(input.submit(live, ALL_IN, 45, 500).isEmpty());
        input.confirmAllIn();
        assertTrue(input.submit(live, CALL, 0, 900).isEmpty());
        assertTrue(input.submit(live, ALL_IN, 35, 900).isEmpty());
        assertTrue(input.submit(live, ALL_IN, 45, 900).isPresent());
    }

    @Test
    public void submissionTimeAndActualCallCostSurviveReopeningAndCountdownPackets() {
        var live = state(12, 20, 53);
        HoldemClient.receive(new HoldemUpdate(Optional.of(live), false));
        var first = new HoldemInput();
        first.sync(live);
        var request = first.submit(live, CALL, 0, 100).orElseThrow();
        assertTrue(request.sequence() > 0);
        assertEquals(990, HoldemClient.current().orElseThrow().view().seats().get(0).balance());
        assertTrue(HoldemClient.current().orElseThrow().motion().actions().isEmpty());
        first.sync(null);
        var next = state(12, 19, 53);
        HoldemClient.receive(new HoldemUpdate(Optional.of(next), true));
        var reopened = new HoldemInput();
        reopened.sync(next);
        var tracker = HoldemClient.SUBMISSION;
        assertEquals(SENDING, tracker.feedback(next, 599).phase());
        assertEquals(PENDING, tracker.feedback(next, 600).phase());
        var pending = tracker.feedback(next, 2099);
        assertEquals(PENDING, pending.phase());
        var message = (TranslatableContents) HoldemHelp.submission(pending, DECISION.amounts()).getContents();
        assertTrue(message.getKey().endsWith(".pending"));
        var call = (TranslatableContents) ((Component) message.getArgs()[0]).getContents();
        assertEquals(50, call.getArgs()[0]);
        assertEquals(DELAYED, tracker.feedback(next, 2100).phase());
        assertTrue(reopened.submitted());
        assertTrue(reopened.submit(next, FOLD, 0, 12000).isEmpty());
    }

    @Test
    public void fastRejectionStillGuardsDoubleClickAndRequiresFreshAllInConfirmation() {
        var live = state(12, 20, 53);
        var input = new HoldemInput();
        input.sync(live);
        input.edit(RAISE);
        input.amount().pick(1000);
        input.confirmAllIn();
        var request = input.submit(live, ALL_IN, 1000, 100).orElseThrow();
        assertFalse(input.allIn());
        assertNull(input.amount());
        var tracker = HoldemClient.SUBMISSION;
        var rejection = new HoldemUpdate(Optional.of(live), false, HoldemTime.ZERO, request.sequence());
        assertTrue(tracker.receive(rejection, 112));
        assertFalse(input.submitted());
        assertEquals(REJECTED, tracker.feedback(live, 112).phase());
        assertFalse(tracker.receive(rejection, 150));
        var reopened = new HoldemInput();
        reopened.sync(live);
        assertTrue(reopened.submit(live, CALL, 0, 349).isEmpty());
        assertTrue(reopened.acceptsClick(350));
        assertTrue(reopened.submit(live, ALL_IN, 1000, 350).isEmpty());
        assertEquals(REJECTED, tracker.feedback(live, 3111).phase());
        assertNull(tracker.feedback(live, 3112));
        assertTrue(reopened.submit(live, CALL, 0, 3112).isPresent());
        assertFalse(tracker.receive(rejection, 3113));
        assertTrue(reopened.submitted());
    }

    @Test
    public void staleRejectionCannotRollBackANewDecisionOrRestoreAPrivateView() {
        var live = state(12, 20, 53);
        HoldemClient.receive(new HoldemUpdate(Optional.of(live), false));
        var input = new HoldemInput();
        input.sync(live);
        var request = input.submit(live, CALL, 0, 100).orElseThrow();
        var rejection = new HoldemUpdate(Optional.of(live), false, HoldemTime.ZERO, request.sequence());
        HoldemClient.receive(rejection);
        assertFalse(input.submitted());
        assertTrue(input.submit(live, FOLD, 0, 350).isPresent());
        var later = state(12, 18, 53);
        HoldemClient.receive(new HoldemUpdate(Optional.of(later), false));
        HoldemClient.receive(rejection);
        assertSame(later, HoldemClient.current().orElseThrow());
        assertTrue(input.submitted());
        var fresh = state(12, 17, 54);
        HoldemClient.receive(new HoldemUpdate(Optional.of(fresh), false));
        input.sync(fresh);
        assertFalse(input.submitted());
        assertNull(HoldemClient.SUBMISSION.feedback(fresh, 800));
        var last = input.submit(fresh, CALL, 0, 800).orElseThrow();
        HoldemClient.clear();
        HoldemClient.receive(new HoldemUpdate(Optional.of(fresh), false, HoldemTime.ZERO, last.sequence()));
        assertTrue(HoldemClient.current().isEmpty());
        assertFalse(input.submitted());
    }

    @Test
    public void updatedDecisionOrLostSeatClearsWaitEvenWithoutASeparateReceipt() {
        var live = state(12, 20, 53);
        var input = new HoldemInput();
        input.sync(live);
        input.submit(live, CALL, 0, 100).orElseThrow();
        var next = state(12, 20, 53, new BetDecision(785, 12, DECISION.amounts()));
        HoldemClient.receive(new HoldemUpdate(Optional.of(next), false));
        input.sync(next);
        assertFalse(input.submitted());
        input.submit(next, CALL, 0, 500).orElseThrow();
        HoldemClient.receive(new HoldemUpdate(Optional.of(state(23, 20, 0)), false));
        HoldemClient.receive(new HoldemUpdate(Optional.of(next), true));
        assertTrue(input.submit(next, CALL, 0, 900).isPresent());
    }

    @Test
    public void rightClickOnlyRestoresOwnDecisionAndNeverOpensWaitingMenu() {
        var waiting = state(23, 20, 0);
        HoldemClient.receive(new HoldemUpdate(Optional.of(waiting), false));
        assertFalse(HoldemClient.pointer(waiting));
        HoldemClient.receive(new HoldemUpdate(Optional.of(waiting), true));
        assertFalse(HoldemClient.pointer(waiting));
        HoldemClient.receive(new HoldemUpdate(Optional.of(state(23, 19, 0)), false));
        assertFalse(HoldemClient.pointer(waiting));
        var active = state(12, 20, 53);
        HoldemClient.receive(new HoldemUpdate(Optional.of(active), false));
        assertTrue(HoldemClient.pointer(active));
        HoldemClient.fold();
        HoldemClient.receive(new HoldemUpdate(Optional.of(state(12, 19, 53)), false));
        assertFalse(HoldemClient.pointer(active));
        HoldemClient.receive(new HoldemUpdate(Optional.of(active), true));
        assertTrue(HoldemClient.pointer(active));
    }

    @Test
    public void publicAndPrivateViewsAreIndependentAndClearedOnExit() {
        var board = state(-1, 20, 0);
        HoldemClient.table(new HoldemTableUpdate(WORLD, BlockPos.ZERO, Optional.of(board)));
        assertTrue(HoldemClient.current().isEmpty());
        HoldemClient.receive(new HoldemUpdate(Optional.of(state(12, 20, 53)), false));
        assertEquals(board, HoldemClient.publicAt(WORLD, BlockPos.ZERO).orElseThrow());
        assertTrue(HoldemClient.publicAt(WORLD, BlockPos.ZERO.above()).isEmpty());
        HoldemClient.table(new HoldemTableUpdate(WORLD, BlockPos.ZERO, Optional.empty()));
        assertTrue(HoldemClient.publicAt(WORLD, BlockPos.ZERO).isEmpty());
        assertTrue(HoldemClient.current().isPresent());
        HoldemClient.clear();
        assertTrue(HoldemClient.current().isEmpty());
    }

    @Test
    public void guideFollowsThePlayerPointerAndDoesNotRequireHover() {
        assertTrue(HoldemGuide.visible(state(12, 20, 1), false, false));
        assertFalse(HoldemGuide.visible(state(12, 20, 1), false, true));
        assertFalse(HoldemGuide.visible(state(23, 20, 0), false, false));
        assertTrue(HoldemGuide.visible(state(23, 20, 0), true, false));
        assertFalse(HoldemGuide.visible(state(-1, 20, 0), true, false));
        assertFalse(HoldemGuide.visible(paused(false, false), true, false));
    }

    @Test
    public void releaseMustHitTheSameEnabledControlAndUsesItsCurrentAction() {
        var controls = new HoldemButtons();
        var fold = net.minecraft.network.chat.Component.literal("fold");
        var pass = net.minecraft.network.chat.Component.literal("check");
        Runnable fresh = () -> {};
        var original = controls.add(1, 5, 80, fold, () -> fail("stale button"));
        controls.clear();
        controls.add(1, 5, 80, fold, fresh);
        controls.add(83, 5, 80, pass, fresh);
        assertSame(fresh, controls.released(original, 80.9, 24.9));
        assertNull(controls.released(original, 81, 10));
        assertNull(controls.released(original, 100, 10));
        controls.clear();
        controls.add(1, 5, 80, pass, fresh);
        assertNull(controls.released(original, 20, 10));
        controls.clear();
        controls.add(1, 5, 80, fold, null);
        assertNull(controls.released(original, 20, 10));
    }
}
