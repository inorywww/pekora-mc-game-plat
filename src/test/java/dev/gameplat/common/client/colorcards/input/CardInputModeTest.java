package dev.gameplat.common.client.colorcards.input;

import dev.gameplat.common.game.colorcards.session.SessionFixture;
import dev.gameplat.common.game.colorcards.sync.ColorCardsSync;
import dev.gameplat.common.game.colorcards.view.ColorCardsSnapshot;
import dev.gameplat.common.game.colorcards.view.ColorCardsSnapshot.ManageCaps;
import dev.gameplat.common.game.colorcards.view.ColorCardsSnapshot.SeatEntry;
import dev.gameplat.common.game.colorcards.view.ColorCardsSnapshot.SeatStatus;
import dev.gameplat.engine.games.colorcards.PublicTimer;
import dev.gameplat.engine.games.colorcards.RoundRandom;
import dev.gameplat.engine.games.colorcards.card.Card;
import dev.gameplat.engine.games.colorcards.card.CardKind;
import dev.gameplat.engine.games.colorcards.card.StandardDeck;
import dev.gameplat.engine.games.colorcards.rules.TableColors;
import dev.gameplat.engine.games.colorcards.view.ColorCardsView.*;
import dev.gameplat.engine.games.colorcards.view.Settlement;
import dev.gameplat.engine.room.GameRoom.Member;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import org.junit.Test;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static dev.gameplat.common.client.colorcards.input.CardInputMode.*;
import static dev.gameplat.engine.games.colorcards.card.CardColor.*;
import static dev.gameplat.engine.games.colorcards.view.ColorCardsView.Action.*;
import static org.junit.Assert.*;

public class CardInputModeTest {
    private static final ResourceLocation WORLD = ResourceLocation.tryParse("minecraft:overworld");
    private static final UUID A = new UUID(538, 1), B = new UUID(538, 2);
    private static final UUID TABLE = new UUID(538, 3), ROUND = new UUID(538, 4);
    private static final Token TOKEN = new Token(ROUND, 2, 8);
    private static final Card RED_FIVE = new Card(RED, CardKind.NUMBER, 5, 1);
    private static final Card SHIELD = new Card(NONE, CardKind.SHIELD, Card.NO_NUMBER, 1);
    private static final List<Card> HAND = List.of(RED_FIVE, SHIELD);
    private static final Decision NORMAL = new Decision(TOKEN, Set.of(PLAY, DRAW), HAND, true, List.of());

    private int acting = 8;
    private long remaining = 30_000;
    private boolean paused;
    private SeatStatus status = SeatStatus.SEATED;
    private ManageCaps caps = ManageCaps.NONE;

    private ColorCardsSnapshot snapshot(Decision decision) {
        var table = new Table(new Card(RED, CardKind.NUMBER, 1, 1), new TableColors(RED, RED),
                80, acting, true, 0, 0, false, remaining, paused,
                new PublicTimer(1, 30_000L));
        return new ColorCardsSnapshot(WORLD, BlockPos.ZERO, TABLE, ROUND,
                List.of(new SeatEntry(8, Optional.of(A), "A", HAND.size(), status)),
                Optional.of(table), Optional.of(new Personal(8, HAND, Optional.ofNullable(decision))),
                Optional.empty(), 0, Optional.empty(), caps);
    }

    @Test
    public void collapsedHintRequiresLiveSeatedDecision() {
        remaining = 7500;
        assertTrue(CardInputMode.showCollapsedHint(snapshot(NORMAL), A));
        assertFalse(CardInputMode.showCollapsedHint(snapshot(NORMAL), B));
        assertFalse(CardInputMode.showCollapsedHint(snapshot(null), A));
        var penalty = new Decision(TOKEN, Set.of(PLAY, ACCEPT_PENALTY), HAND, false, List.of());
        assertTrue(CardInputMode.showCollapsedHint(snapshot(penalty), A));
        var choose = new Decision(TOKEN, Set.of(CHOOSE_COLOR), List.of(), false, List.of(RED));
        assertTrue(CardInputMode.showCollapsedHint(snapshot(choose), A));
        for (var action : List.of(PASS_BONUS, ACCEPT_LIGHTNING)) {
            var response = new Decision(TOKEN, Set.of(PLAY, action), List.of(SHIELD), false, List.of());
            assertTrue(CardInputMode.showCollapsedHint(snapshot(response), A));
        }
        remaining = 0;
        assertFalse(CardInputMode.showCollapsedHint(snapshot(NORMAL), A));
        remaining = 7500;
        paused = true;
        assertFalse(CardInputMode.showCollapsedHint(snapshot(choose), A));
        paused = false;
        status = SeatStatus.AWAY;
        assertFalse(CardInputMode.showCollapsedHint(snapshot(choose), A));
    }

    private static void waiting(ColorCardsSnapshot view, UUID viewer) {
        assertEquals(FREE_LOOK, resolve(view, viewer, true, false, false));
        assertEquals(INSPECT, resolve(view, viewer, true, false, true));
    }

    @Test
    public void actualDealKeepsFirstPlayerLookingUntilServerOpensDecision() {
        long[] now = {0};
        var random = RoundRandom.scripted(538, List.of(8, 3),
                StandardDeck.cards().stream().map(Card::id).toList(), 8, List.of());
        var session = SessionFixture.start(TABLE, List.of(new Member(A, 0, 8), new Member(B, 2, 3)),
                Map.of(), random, () -> now[0], () -> {});
        waiting(ColorCardsSync.project(WORLD, BlockPos.ZERO, session, A), A);
        now[0] = 2000;
        assertTrue(session.tick());
        assertEquals(POINTER, resolve(ColorCardsSync.project(WORLD, BlockPos.ZERO, session, A), A, true, false, true));
        waiting(ColorCardsSync.project(WORLD, BlockPos.ZERO, session, B), B);
        var watcher = new UUID(538, 5);
        var publicView = ColorCardsSync.project(WORLD, BlockPos.ZERO, session, watcher);
        waiting(publicView, watcher);
        assertEquals(POINTER, resolve(publicView, watcher, true, true, false));
    }

    @Test
    public void inspectingFollowsLatestDecisionAndDialogWithoutLatching() {
        var idle = snapshot(null);
        assertEquals(INSPECT, resolve(idle, A, true, false, true));
        assertEquals(POINTER, resolve(snapshot(NORMAL), A, true, false, true));
        assertEquals(INSPECT, resolve(idle, A, true, false, true));
        assertEquals(POINTER, resolve(idle, A, true, true, false));
        assertEquals(FREE_LOOK, resolve(idle, A, true, false, false));
    }

    @Test
    public void inspectClickCannotCarryOverToANewResponseAtTheSamePosition() {
        var guard = new CardPressGuard();
        var idle = snapshot(null);
        var inspect = resolve(idle, A, true, false, true);
        guard.presented(idle, inspect, false);
        assertFalse(inspect.allowsCardAction(idle, A));
        assertTrue(guard.allowClick(idle, inspect, false, 80, 90, 1000));

        // 按住查看键时收到反制，松键也要保留操作指针。旧帧和紧接着的双击都不能出牌。
        var response = snapshot(new Decision(TOKEN, Set.of(PLAY, ACCEPT_PENALTY), List.of(SHIELD), false, List.of()));
        var mode = resolve(response, A, true, false, true);
        assertEquals(POINTER, mode);
        assertEquals(mode, resolve(response, A, true, false, false));
        assertTrue(mode.allowsCardAction(response, A));
        assertFalse(guard.allowClick(response, mode, false, 100, 90, 1020));
        guard.presented(response, mode, false);
        assertFalse(guard.allowClick(response, mode, false, 81, 90, 1080));
        assertTrue(guard.allowClick(response, mode, false, 81, 90, 1300));
    }

    @Test
    public void backgroundTurnExpiresBeforeReturningToTheWindow() {
        var choice = snapshot(NORMAL);
        assertEquals(POINTER, resolve(choice, A, true, false, true));
        assertEquals(VANILLA, resolve(choice, A, false, false, true));
        remaining = 0;
        var expired = snapshot(NORMAL);
        assertFalse(POINTER.allowsCardAction(expired, A));
        assertEquals(FREE_LOOK, resolve(expired, A, true, false, false));
        remaining = 10_000;
        var color = snapshot(new Decision(new Token(ROUND, 3, 8), Set.of(CHOOSE_COLOR),
                List.of(), false, List.of(RED, BLUE)));
        assertEquals(VANILLA, resolve(color, A, false, false, false));
        assertEquals(POINTER, resolve(color, A, true, false, false));
    }

    @Test
    public void actualChoicesKeepPointerEvenWhenInspectIsHeld() {
        for (var decision : List.of(NORMAL,
                new Decision(TOKEN, Set.of(PLAY), HAND, true, List.of()),
                new Decision(TOKEN, Set.of(CHOOSE_COLOR), List.of(), false, List.of(RED, BLUE, GREEN, YELLOW)),
                new Decision(TOKEN, Set.of(PLAY, PASS_BONUS), HAND, false, List.of()),
                new Decision(TOKEN, Set.of(PLAY, ACCEPT_PENALTY), List.of(SHIELD), false, List.of()),
                new Decision(TOKEN, Set.of(PLAY, ACCEPT_LIGHTNING), List.of(SHIELD), false, List.of()))) {
            var view = snapshot(decision);
            assertEquals(POINTER, resolve(view, A, true, false, false));
            assertEquals(POINTER, resolve(view, A, true, false, true));
        }
    }

    @Test
    public void automaticAndLegacyWindowsDoNotWakePointer() {
        waiting(snapshot(null), A);
        for (Action action : List.of(DRAW, PLAY, CHOOSE_COLOR, ACCEPT_LIGHTNING, ACCEPT_PENALTY, PASS_BONUS)) {
            waiting(snapshot(new Decision(TOKEN, Set.of(action), List.of(), false, List.of())), A);
        }
    }

    @Test
    public void staleCredentialsAndSeatChangesCannotWakePointer() {
        for (var token : List.of(new Token(TABLE, 2, 8), new Token(ROUND, 2, 3), new Token(ROUND, 0, 8))) {
            waiting(snapshot(new Decision(token, Set.of(PLAY), HAND, false, List.of())), A);
        }
        waiting(snapshot(NORMAL), B);
        status = SeatStatus.AWAY;
        waiting(snapshot(NORMAL), A);
        status = SeatStatus.SEATED;
        acting = 3;
        waiting(snapshot(NORMAL), A);
        acting = 8;
        remaining = 0;
        waiting(snapshot(NORMAL), A);
    }

    @Test
    public void resumeRequiresPermissionAndManagementOverridesWaiting() {
        paused = true;
        caps = new ManageCaps(false, true, true, List.of(), 7);
        waiting(snapshot(NORMAL), A);
        assertEquals(POINTER, resolve(snapshot(null), A, true, true, false));
        caps = new ManageCaps(true, false, false, List.of(), 7);
        assertEquals(POINTER, resolve(snapshot(null), A, true, false, true));
        waiting(snapshot(null), B);
    }

    @Test
    public void returningFromAnotherScreenUsesLatestRoundAndSeatNotPreviousPointer() {
        var active = snapshot(NORMAL);
        assertTrue(resolve(active, A, true, false, false).allowsCardAction(active, A));
        assertFalse(resolve(active, A, false, true, true).allowsCardAction(active, A));
        var changed = new ColorCardsSnapshot(WORLD, BlockPos.ZERO, TABLE, UUID.randomUUID(),
                active.seats(), active.table(), active.personal(), Optional.empty(), 0, Optional.empty());
        assertFalse(POINTER.allowsCardAction(changed, A));
        assertFalse(POINTER.allowsCardAction(active, B));
        status = SeatStatus.AWAY;
        assertFalse(POINTER.allowsCardAction(snapshot(NORMAL), A));
        status = SeatStatus.SEATED;
        assertFalse(resolve(snapshot(null), A, true, true, false).allowsCardAction(snapshot(null), A));
        paused = true;
        caps = new ManageCaps(true, false, false, List.of(), 7);
        var resume = snapshot(NORMAL);
        assertEquals(POINTER, resolve(resume, A, true, false, false));
        assertFalse(POINTER.allowsCardAction(resume, A));
    }

    @Test
    public void pausedSpectatorCanInspectButHasNoSeatOrCardActions() {
        paused = true;
        var v = snapshot(null);
        var guest = new ColorCardsSnapshot(WORLD, BlockPos.ZERO, TABLE, ROUND, v.seats(),
                v.table(), Optional.empty(), Optional.empty(), 0, Optional.empty(),
                new ManageCaps(false, false, true, List.of(8), 42));
        waiting(guest, B);
        assertEquals(POINTER, resolve(guest, B, true, true, false));
        assertFalse(POINTER.allowsCardAction(guest, B));
        assertFalse(CardInputMode.showCollapsedHint(guest, B));
    }

    @Test
    public void managementKeepsPointerAfterInspectReleaseUntilClosed() {
        var idle = snapshot(null);
        assertEquals(INSPECT, resolve(idle, A, true, false, true));
        assertEquals(POINTER, resolve(idle, A, true, true, false));
        assertEquals(POINTER, resolve(snapshot(NORMAL), A, true, false, false));
        assertEquals(FREE_LOOK, resolve(idle, A, true, false, false));
        assertEquals(VANILLA, resolve(idle, A, false, true, false));
    }

    @Test
    public void foregroundTakesPriorityOverDialogsSettlementAndDecision() {
        var result = new ColorCardsSnapshot(WORLD, BlockPos.ZERO, TABLE, ROUND, List.of(), Optional.empty(),
                Optional.empty(), Optional.of(new Settlement(ROUND, List.of())), 0, Optional.empty());
        assertEquals(POINTER, resolve(result, A, true, false, false));
        assertEquals(VANILLA, resolve(result, A, false, true, true));
        assertEquals(VANILLA, resolve(snapshot(NORMAL), A, false, false, true));
        assertEquals(VANILLA, resolve(null, A, true, true, true));
    }
}
