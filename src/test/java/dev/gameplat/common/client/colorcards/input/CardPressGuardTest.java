package dev.gameplat.common.client.colorcards.input;

import dev.gameplat.common.client.ClientColorCards;
import dev.gameplat.common.game.colorcards.network.update.ColorCardsUpdate.Panel;
import dev.gameplat.common.game.colorcards.view.ColorCardsSnapshot;
import dev.gameplat.engine.games.colorcards.PublicTimer;
import dev.gameplat.engine.games.colorcards.card.Card;
import dev.gameplat.engine.games.colorcards.card.CardKind;
import dev.gameplat.engine.games.colorcards.rules.TableColors;
import dev.gameplat.engine.games.colorcards.view.ColorCardsView.*;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import org.junit.After;
import org.junit.Test;
import org.lwjgl.glfw.GLFW;

import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static dev.gameplat.common.client.colorcards.input.CardInputMode.*;
import static dev.gameplat.engine.games.colorcards.card.CardColor.*;
import static dev.gameplat.engine.games.colorcards.view.ColorCardsView.Action.*;
import static org.junit.Assert.*;

public class CardPressGuardTest {
    private static final UUID TABLE = new UUID(1, 1), ROUND = new UUID(1, 2);
    private static final Token PLAY_TOKEN = new Token(ROUND, 7, 3);
    private static final Token COLOR_TOKEN = new Token(ROUND, 8, 3);
    private final CardPressGuard guard = new CardPressGuard();

    private static ColorCardsSnapshot view(Token token, long remaining) {
        var card = new Card(NONE, CardKind.WILD, Card.NO_NUMBER, 1);
        var table = new Table(card, new TableColors(RED, RED), 70,
                token == null ? 8 : 3, true, 0, 0, false, remaining, false,
                new PublicTimer(1, 30_000L));
        var decision = Optional.ofNullable(token).map(t -> t.equals(COLOR_TOKEN)
                ? new Decision(t, Set.of(CHOOSE_COLOR), List.of(), false, List.of(RED, GREEN, BLUE, YELLOW))
                : new Decision(t, Set.of(PLAY, DRAW), List.of(card), true, List.of()));
        return new ColorCardsSnapshot(ResourceLocation.tryParse("minecraft:overworld"), BlockPos.ZERO,
                TABLE, ROUND, List.of(), Optional.of(table), Optional.of(new Personal(3, List.of(card), decision)),
                Optional.empty(), 0, Optional.empty());
    }

    @Test
    public void activationClickCannotBeginLookOrSubmitEvenAfterRender() {
        guard.refocused(1000);
        guard.presented(view(PLAY_TOKEN, 2000), POINTER, false);
        assertFalse(guard.pressButton(0, 1010));
        assertFalse(guard.pressButton(1, 1020));
        assertFalse(guard.pressButton(0, 1400));
        guard.releaseButton(0);
        assertTrue(guard.pressButton(0, 1401));
    }

    @Test
    public void refocusDuringRightLookRequiresReleaseAndANewFrame() {
        int right = GLFW.GLFW_MOUSE_BUTTON_RIGHT;
        var play = view(PLAY_TOKEN, 2000);
        guard.presented(play, POINTER, false);
        assertTrue(guard.pressButton(right, 900));
        // 重新取得焦点时，HeldInputs 会重建仍被按住的物理键集合。
        guard.reset();
        guard.pressButton(right);
        guard.refocused(1000);
        assertFalse(guard.allowClick(play, POINTER, false, 60, 20, 1010));
        guard.presented(play, POINTER, false);
        assertFalse(guard.pressButton(right, 1200));
        guard.releaseButton(right);
        assertTrue(guard.pressButton(right, 1201));
        guard.releaseButton(right);
        assertTrue(guard.pressButton(GLFW.GLFW_MOUSE_BUTTON_LEFT, 1210));
        assertTrue(guard.allowClick(play, POINTER, false, 60, 20, 1210));
    }

    @Test
    public void repeatedFocusChangesRefreshTheClickGuardWithoutReplayingShortcuts() {
        int alt = GLFW.GLFW_KEY_LEFT_ALT;
        int recenter = GLFW.GLFW_KEY_R;
        int left = GLFW.GLFW_MOUSE_BUTTON_LEFT;
        guard.refocused(1000);
        guard.reset();
        guard.pressKey(alt);
        guard.pressKey(recenter);
        guard.refocused(1120);
        assertFalse(guard.pressButton(left, 1160));
        assertFalse(guard.pressButton(left, 1400));
        guard.releaseButton(left);
        assertTrue(guard.pressButton(left, 1401));
        assertFalse(guard.pressKey(alt));
        guard.releaseKey(alt);
        assertTrue(guard.pressKey(alt));
        assertFalse(guard.pressKey(recenter));
        guard.releaseKey(recenter);
        assertTrue(guard.pressKey(recenter));
    }

    @Test
    public void temporaryCoverDoesNotExpandCollapsedPanelAndUnloadClearsPrivateState() {
        var snap = view(PLAY_TOKEN, 30000);
        ClientColorCards.replace(Optional.of(snap), Panel.OPEN, 0);
        ClientColorCards.replace(Optional.of(view(PLAY_TOKEN, 27000)), Panel.KEEP, 3000);
        assertTrue(ClientColorCards.expanded());
        ClientColorCards.collapse();
        ClientColorCards.replace(Optional.of(view(COLOR_TOKEN, 9000)), Panel.KEEP, 4000);
        assertFalse(ClientColorCards.expanded());
        ClientColorCards.unload(ResourceLocation.tryParse("minecraft:the_nether"));
        assertTrue(ClientColorCards.hasActiveMatch());
        ClientColorCards.replace(Optional.of(snap), Panel.OPEN, 4500);
        assertTrue(ClientColorCards.beginSubmission(TABLE, PLAY_TOKEN));
        ClientColorCards.unload(snap.dimension());
        assertTrue(ClientColorCards.current().isEmpty());
        assertFalse(ClientColorCards.expanded());
        ClientColorCards.replace(Optional.of(snap), Panel.OPEN, 5000);
        assertFalse(ClientColorCards.beginSubmission(TABLE, PLAY_TOKEN));
    }

    @After
    public void clear() {
        ClientColorCards.disconnect();
    }

    @Test
    public void heldButtonsAndRepeatedKeysNeedSeparateReleases() {
        guard.reset();
        guard.pressKey(256);
        guard.pressButton(0);
        guard.pressButton(1);
        guard.presented(view(null, 1000), FREE_LOOK, false);
        guard.presented(view(PLAY_TOKEN, 30000), POINTER, false);
        assertFalse(guard.pressKey(256));
        assertFalse(guard.pressButton(0));
        guard.releaseButton(0);
        assertTrue(guard.pressButton(0));
        guard.presented(view(COLOR_TOKEN, 10000), POINTER, false);
        assertFalse(guard.pressButton(0));
        assertFalse(guard.pressButton(1));
        guard.releaseKey(256);
        assertTrue(guard.pressKey(256));
        assertFalse(guard.pressKey(256));
        guard.releaseButton(1);
        assertTrue(guard.pressButton(1));
    }

    @Test
    public void staleFrameAndDoubleClickCannotChooseColor() {
        var play = view(PLAY_TOKEN, 1000);
        var color = view(COLOR_TOKEN, 10000);
        guard.presented(play, POINTER, false);
        assertTrue(guard.allowClick(play, POINTER, false, 100, 90, 1000));
        assertFalse(guard.allowClick(color, POINTER, false, 130, 90, 1020));
        guard.presented(color, POINTER, false);
        assertFalse(guard.allowClick(color, POINTER, false, 102, 91, 1100));
        assertTrue(guard.allowClick(color, POINTER, false, 100, 90, 1250));
    }

    @Test
    public void sameTokenResetCannotActivateNewLeftAction() {
        for (var action : List.of(DRAW, ACCEPT_PENALTY, ACCEPT_LIGHTNING, PASS_BONUS)) {
            var input = new CardPressGuard();
            var v = view(PLAY_TOKEN, 30000);
            var hand = v.personal().orElseThrow().hand();
            var d = new Decision(PLAY_TOKEN, Set.of(action, PLAY), hand, action == DRAW, List.of());
            var snap = new ColorCardsSnapshot(v.dimension(), v.center(), TABLE, ROUND, v.seats(), v.table(),
                    Optional.of(new Personal(3, hand, Optional.of(d))), Optional.empty(), 0, Optional.empty());
            input.presented(snap, POINTER, false);
            assertTrue(input.allowClick(snap, POINTER, false, 110, 140, 0));
            input.selectionCleared(true);
            assertFalse(input.allowClick(snap, POINTER, false, 110, 140, 40));
            input.presented(snap, POINTER, false);
            assertFalse(input.allowClick(snap, POINTER, false, 113, 142, 249));
            assertTrue(input.allowClick(snap, POINTER, false, 110, 140, 250));
        }
    }

    @Test
    public void escapeWaitsForRedrawAndResetAllowsDistinctTarget() {
        var snap = view(PLAY_TOKEN, 30000);
        guard.presented(snap, POINTER, false);
        guard.selectionCleared(false);
        assertFalse(guard.allowClick(snap, POINTER, false, 110, 140, 100));
        guard.presented(snap, POINTER, false);
        assertTrue(guard.allowClick(snap, POINTER, false, 110, 140, 120));
        guard.selectionCleared(true);
        guard.presented(snap, POINTER, false);
        assertTrue(guard.allowClick(snap, POINTER, false, 120, 178, 150));
    }

    @Test
    public void distinctClicksAndCountdownRefreshStayResponsive() {
        var play = view(PLAY_TOKEN, 1000);
        var color = view(COLOR_TOKEN, 10000);
        guard.presented(play, POINTER, false);
        assertTrue(guard.allowClick(play, POINTER, false, 100, 90, 0));
        assertTrue(guard.allowClick(view(PLAY_TOKEN, 500), POINTER, false, 100, 90, 50));
        guard.presented(color, POINTER, false);
        assertTrue(guard.allowClick(color, POINTER, false, 140, 90, 90));
        assertFalse(guard.allowClick(color, POINTER, true, 140, 90, 500));
    }

    @Test
    public void slowNetworkAndReopeningCannotResubmitOrReplayEarlierToken() {
        ClientColorCards.replace(Optional.of(view(PLAY_TOKEN, 30000)), Panel.OPEN, 0);
        assertTrue(ClientColorCards.beginSubmission(TABLE, PLAY_TOKEN));
        ClientColorCards.replace(Optional.of(view(PLAY_TOKEN, 29000)), Panel.KEEP, 1000);
        assertFalse(ClientColorCards.beginSubmission(TABLE, PLAY_TOKEN));
        ClientColorCards.collapse();
        ClientColorCards.replace(Optional.of(view(PLAY_TOKEN, 28000)), Panel.OPEN, 2000);
        assertFalse(ClientColorCards.beginSubmission(TABLE, PLAY_TOKEN));
        ClientColorCards.replace(Optional.of(view(COLOR_TOKEN, 10000)), Panel.KEEP, 2050);
        assertFalse(ClientColorCards.beginSubmission(TABLE, PLAY_TOKEN));
        assertTrue(ClientColorCards.beginSubmission(TABLE, COLOR_TOKEN));
        assertFalse(ClientColorCards.beginSubmission(TABLE, COLOR_TOKEN));
        ClientColorCards.replace(Optional.of(view(PLAY_TOKEN, 27000)), Panel.KEEP, 2100);
        assertFalse(ClientColorCards.beginSubmission(TABLE, PLAY_TOKEN));
    }

    @Test
    public void timeoutSeatChangeAndDisconnectRevokeSubmission() {
        ClientColorCards.replace(Optional.of(view(PLAY_TOKEN, 0)), Panel.OPEN, 0);
        assertFalse(ClientColorCards.beginSubmission(TABLE, PLAY_TOKEN));
        ClientColorCards.replace(Optional.of(view(null, 30000)), Panel.KEEP, 100);
        assertFalse(ClientColorCards.beginSubmission(TABLE, PLAY_TOKEN));
        ClientColorCards.replace(Optional.of(view(COLOR_TOKEN, 10000)), Panel.KEEP, 200);
        assertFalse(ClientColorCards.beginSubmission(ROUND, COLOR_TOKEN));
        assertFalse(ClientColorCards.beginSubmission(TABLE, new Token(ROUND, 8, 8)));
        assertTrue(ClientColorCards.beginSubmission(TABLE, COLOR_TOKEN));
        ClientColorCards.disconnect();
        assertFalse(ClientColorCards.beginSubmission(TABLE, COLOR_TOKEN));
        ClientColorCards.replace(Optional.of(view(COLOR_TOKEN, 9000)), Panel.OPEN, 300);
        assertTrue(ClientColorCards.beginSubmission(TABLE, COLOR_TOKEN));
    }
}
