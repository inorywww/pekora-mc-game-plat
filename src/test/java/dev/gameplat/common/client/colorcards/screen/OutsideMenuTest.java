package dev.gameplat.common.client.colorcards.screen;

import dev.gameplat.common.client.ClientColorCards;
import dev.gameplat.common.client.colorcards.DecisionSamples;
import dev.gameplat.common.client.colorcards.input.CardInputMode.Surface;
import dev.gameplat.common.client.colorcards.screen.ColorCardsUiLayout.Button;
import dev.gameplat.common.game.colorcards.network.request.ColorCardsManageRequest;
import dev.gameplat.common.game.colorcards.network.update.CardDelivery;
import dev.gameplat.common.game.colorcards.network.update.ColorCardsUpdate;
import dev.gameplat.common.game.colorcards.network.update.OutsideManagement;
import dev.gameplat.common.game.colorcards.network.update.OutsideManagement.Seat;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import org.junit.After;
import org.junit.Test;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static dev.gameplat.common.client.colorcards.screen.ColorCardsUiLayout.ButtonKind.*;
import static dev.gameplat.common.game.colorcards.network.request.ColorCardsManageRequest.Kind.*;
import static dev.gameplat.common.game.colorcards.network.update.CardDelivery.Result.*;
import static dev.gameplat.common.game.colorcards.network.update.ColorCardsUpdate.Panel.*;
import static org.junit.Assert.*;

public class OutsideMenuTest {
    private static final ResourceLocation DIM = ResourceLocation.tryParse("minecraft:overworld");
    private static final UUID TABLE = UUID.randomUUID(), ROUND = UUID.randomUUID();

    private static OutsideManagement view(boolean clear, Seat... seats) {
        return new OutsideManagement(DIM, BlockPos.ZERO, TABLE, ROUND, 15, UUID.randomUUID(), clear, List.of(seats));
    }

    @Test
    public void allEightTargetsFitAndHitTheirOwnSeatEvenOnSmallWindows() {
        var seats = java.util.stream.IntStream.range(0, 8).mapToObj(i -> new Seat(40 - i, i + 1, "P" + i))
                .toArray(Seat[]::new);
        var menu = new OutsideMenu(view(true, seats));
        for (int height : List.of(240, 540)) {
            var box = menu.layout(320, height);
            assertTrue(box.top() > 0 && box.top() + box.height() < height);
            assertEquals(10, box.buttons().size());
            for (int i = 0; i < 8; i++) {
                var button = box.buttons().get(i);
                assertEquals(40 - i, ColorCardsUiLayout.hitButton(box.buttons(), button.x() + 1, button.y() + 1)
                        .orElseThrow().targetSeat());
            }
        }
    }

    private static void deliver(long seq, OutsideManagement view) {
        ClientColorCards.receive(new CardDelivery(seq, 0, UPDATE,
                new ColorCardsUpdate(Optional.empty(), CLOSE, Optional.ofNullable(view))), 100);
    }

    private static Optional<ColorCardsManageRequest> click(OutsideMenu menu, Button button, long ms) {
        int x = button.x() + 1, y = button.y() + 1;
        return menu.press(320, 240, x, y, ms).flatMap(press -> menu.release(press, 320, 240, x, y, ms));
    }

    private static OutsideMenu open(OutsideManagement view) {
        deliver(1, view);
        var menu = new OutsideMenu(view);
        menu.presented();
        assertTrue(click(menu, menu.layout(320, 240).buttons().get(0), 1000).isEmpty());
        assertNotNull(menu.pending());
        return menu;
    }

    @After
    public void clear() {
        ClientColorCards.disconnect();
    }

    @Test
    public void onlyAuthorizedRowsPlusCancelFitTheSmallestScreen() {
        var full = new OutsideMenu(view(true, new Seat(8, 1, ""), new Seat(3, 2, "B"), new Seat(6, 3, ""), new Seat(1, 4, "D")));
        var layout = full.layout(320, 240);
        assertEquals(6, layout.buttons().size());
        assertTrue(layout.top() > 0 && layout.top() + layout.height() < 240);
        int bottom = layout.top();
        for (Button button : layout.buttons()) {
            assertTrue(button.y() > bottom);
            assertTrue(button.x() > layout.left() && button.x() + button.width() < layout.left() + layout.width());
            bottom = button.y() + button.height();
            assertEquals(button.kind() == CLEAR_MATCH, ManagePanel.danger(button));
        }
        var takeover = new OutsideMenu(view(false, new Seat(3, 2, "B")));
        assertEquals(List.of(TAKE_OVER_SEAT, CANCEL_MANAGE),
                takeover.layout(320, 240).buttons().stream().map(Button::kind).toList());
        var clear = new OutsideMenu(view(true));
        assertEquals(List.of(CLEAR_MATCH, CANCEL_MANAGE),
                clear.layout(320, 240).buttons().stream().map(Button::kind).toList());
    }

    @Test
    public void releasingOnAnotherSeatOrOffTheConfirmationKeepsTheMenuAndAuthorization() {
        var view = view(true, new Seat(3, 2, "B"), new Seat(6, 3, "C"));
        deliver(1, view);
        var menu = new OutsideMenu(view);
        menu.presented();
        var rows = menu.layout(320, 240).buttons();
        var first = rows.get(0);
        var other = rows.get(1);
        var press = menu.press(320, 240, first.x(), first.y(), 1000).orElseThrow();
        assertNull(menu.pending());
        assertTrue(menu.release(press, 320, 240, other.x(), other.y(), 1100).isEmpty());
        assertTrue(menu.release(press, 320, 240, 0, 0, 1200).isEmpty());
        assertNull(menu.pending());
        assertTrue(click(menu, first, 1300).isEmpty());
        assertEquals(first, menu.pending());
        menu.presented();
        var box = ColorCardsUiLayout.confirmBox(320, 240);
        var ok = box.confirmButton();
        assertTrue(menu.press(320, 240, ok.x(), ok.y(), 1400).isEmpty());
        var confirm = menu.press(320, 240, ok.x(), ok.y(), 1700).orElseThrow();
        assertTrue(menu.release(confirm, 320, 240, box.cancelButton().x(), box.cancelButton().y(), 1800).isEmpty());
        assertEquals(first, menu.pending());
        assertEquals(view, ClientColorCards.management().orElseThrow());
        assertEquals(ColorCardsManageRequest.from(view, TAKE_OVER, 3), click(menu, ok, 1900).orElseThrow());
    }

    @Test
    public void takeoverAndClearRequirePresentedConfirmationAndConsumeAccessOnlyOnce() {
        for (var view : List.of(view(true), view(false, new Seat(8, 1, "")), view(true, new Seat(3, 2, "B")))) {
            var menu = open(view);
            var confirm = ColorCardsUiLayout.confirmBox(320, 240).confirmButton();
            assertTrue(click(menu, confirm, 1010).isEmpty());
            menu.presented();
            assertTrue(click(menu, confirm, 1050).isEmpty());
            var request = click(menu, confirm, 1500).orElseThrow();
            var expected = view.seats().isEmpty() ? ColorCardsManageRequest.from(view, CLEAR, -1)
                    : ColorCardsManageRequest.from(view, TAKE_OVER, view.seats().get(0).id());
            assertEquals(expected, request);
            assertTrue(click(menu, confirm, 1900).isEmpty());
            assertTrue(menu.close().isEmpty());
            assertTrue(ClientColorCards.management().isEmpty());
            ClientColorCards.disconnect();
        }
    }

    @Test
    public void cancelStepsBackAndCloseSuppressesOnlyTheDismissedAccess() {
        var view = view(true);
        var menu = open(view);
        menu.presented();
        assertTrue(click(menu, ColorCardsUiLayout.confirmBox(320, 240).cancelButton(), 1500).isEmpty());
        assertNull(menu.pending());
        assertEquals(view, ClientColorCards.management().orElseThrow());
        assertEquals(ColorCardsManageRequest.from(view, CLOSE_ACCESS, -1), menu.close().orElseThrow());
        assertTrue(menu.close().isEmpty());
        deliver(2, view);
        assertTrue(ClientColorCards.management().isEmpty());
        var reopened = view(true);
        deliver(3, reopened);
        deliver(2, null);
        assertEquals(reopened, ClientColorCards.management().orElseThrow());
        deliver(4, null);
        assertTrue(ClientColorCards.management().isEmpty());
    }

    @Test
    public void changingTablesAndUnloadingPreventRetargetingAConfirmation() {
        var view = view(false, new Seat(8, 1, ""));
        var menu = open(view);
        menu.presented();
        var next = new OutsideManagement(DIM, BlockPos.ZERO, UUID.randomUUID(), UUID.randomUUID(),
                16, UUID.randomUUID(), true, List.of());
        deliver(2, next);
        assertTrue(click(menu, ColorCardsUiLayout.confirmBox(320, 240).confirmButton(), 1500).isEmpty());
        assertTrue(menu.close().isEmpty());
        assertEquals(next, ClientColorCards.management().orElseThrow());
        ClientColorCards.unload(DIM);
        deliver(3, next);
        assertTrue(ClientColorCards.management().isEmpty());
    }

    @Test
    public void managementHasNoHandHudAnnouncementOrSettlementAndRejectsLateReplies() {
        var match = DecisionSamples.penalty(2, "red/reverse/1");
        ClientColorCards.replace(Optional.of(match), OPEN, 0);
        assertTrue(ClientColorCards.beginSubmission(match.tableId(), match.personal().get().decision().get().token()));
        var access = view(true);
        deliver(1, access);
        ClientColorCards.receive(new CardDelivery(2, 1, REJECTED, new ColorCardsUpdate(Optional.empty(), CLOSE)), 200);
        ClientColorCards.receive(new CardDelivery(3, 1, ACCEPTED, new ColorCardsUpdate(Optional.of(match), KEEP)), 220);
        ClientColorCards.receive(new CardDelivery(4, 1, REFRESHED, new ColorCardsUpdate(Optional.empty(), CLOSE)), 240);
        assertEquals(access, ClientColorCards.management().orElseThrow());
        assertTrue(ClientColorCards.pollRefresh(5_000).isEmpty());
        assertTrue(ClientColorCards.current().isEmpty());
        assertFalse(ClientColorCards.hasActiveMatch());
        assertFalse(ClientColorCards.hasVisibleSettlement());
        assertFalse(ClientColorCards.expanded());
        assertTrue(ClientColorCards.progress(200).isEmpty());
        assertTrue(ClientColorCards.announcement(200).isEmpty());
        assertEquals(Surface.NONE, ClientColorCards.surface(UUID.randomUUID(), false, true, true));
        ClientColorCards.receive(new CardDelivery(5, 0, UPDATE, new ColorCardsUpdate(Optional.of(match), KEEP)), 300);
        assertTrue(ClientColorCards.management().isEmpty());
        assertTrue(ClientColorCards.expanded());
        assertEquals(match, ClientColorCards.current().orElseThrow());
    }
}
