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
    public void releaseAllowsCountdownRefreshOnceAndGuardsTheNextDecisionFromReleaseTime() {
        var play = view(PLAY_TOKEN, 30000);
        var next = view(PLAY_TOKEN, 28000);
        guard.presented(play, POINTER, false);
        assertFalse(guard.allowRelease(play, POINTER, false, 10, 30, 999));
        assertTrue(guard.allowClick(play, POINTER, false, 10, 30, 1000));
        guard.presented(next, POINTER, false);
        assertTrue(guard.allowRelease(next, POINTER, false, 30, 32, 3000));
        assertFalse(guard.allowRelease(next, POINTER, false, 30, 32, 3001));
        var color = view(COLOR_TOKEN, 10000);
        guard.presented(color, POINTER, false);
        assertFalse(guard.allowClick(color, POINTER, false, 30, 32, 3060));
        assertTrue(guard.allowClick(color, POINTER, false, 30, 32, 3250));
    }

    @Test
    public void releaseRejectsAnInterveningDecisionOrLayerEvenIfTheOldOneReturns() {
        var before = view(PLAY_TOKEN, 30000);
        var other = view(COLOR_TOKEN, 10000);
        guard.presented(before, POINTER, false);
        assertTrue(guard.allowClick(before, POINTER, false, 10, 20, 200));
        assertFalse(guard.allowRelease(other, POINTER, false, 10, 20, 220));
        assertTrue(guard.allowClick(before, POINTER, false, 10, 20, 700));
        guard.presented(other, POINTER, false);
        guard.presented(before, POINTER, false);
        assertFalse(guard.allowRelease(before, POINTER, false, 10, 20, 760));
        assertTrue(guard.allowClick(before, POINTER, false, 10, 20, 1000));
        assertFalse(guard.allowRelease(before, POINTER, true, 10, 20, 1010));
        assertTrue(guard.allowClick(before, POINTER, false, 10, 20, 1200));
        guard.reset();
        guard.presented(before, POINTER, false);
        assertFalse(guard.allowRelease(before, POINTER, false, 10, 20, 1500));
    }

    @Test
    public void refocusInvalidatesThePreviousFrame() {
        var play = view(PLAY_TOKEN, 2000);
        guard.presented(play, POINTER, false);
        guard.reset();
        assertFalse(guard.allowClick(play, POINTER, false, 60, 20, 1010));
        guard.presented(play, POINTER, false);
        assertTrue(guard.allowClick(play, POINTER, false, 60, 20, 1210));
    }

    @Test
    public void temporaryCoverKeepsSubscriptionAndUnloadClearsPrivateState() {
        var snap = view(PLAY_TOKEN, 30000);
        ClientColorCards.replace(Optional.of(snap), Panel.OPEN, 0);
        ClientColorCards.replace(Optional.of(view(PLAY_TOKEN, 27000)), Panel.KEEP, 3000);
        assertTrue(ClientColorCards.expanded());
        ClientColorCards.replace(Optional.of(view(COLOR_TOKEN, 9000)), Panel.KEEP, 4000);
        assertTrue(ClientColorCards.expanded());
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
