package dev.gameplat.common.client.colorcards.input;

import dev.gameplat.common.client.ClientColorCards;
import dev.gameplat.common.game.colorcards.network.update.ColorCardsUpdate.Panel;
import dev.gameplat.common.game.colorcards.view.ColorCardsSnapshot;
import dev.gameplat.common.game.colorcards.view.ColorCardsSnapshot.ManageCaps;
import dev.gameplat.common.game.colorcards.view.ColorCardsSnapshot.SeatEntry;
import dev.gameplat.engine.games.colorcards.PublicTimer;
import dev.gameplat.engine.games.colorcards.card.Card;
import dev.gameplat.engine.games.colorcards.card.CardColor;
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

import static dev.gameplat.common.client.colorcards.input.CardInputMode.Surface.*;
import static dev.gameplat.engine.games.colorcards.card.CardColor.BLUE;
import static dev.gameplat.engine.games.colorcards.card.CardColor.GREEN;
import static dev.gameplat.engine.games.colorcards.card.CardColor.RED;
import static dev.gameplat.engine.games.colorcards.card.CardColor.YELLOW;
import static dev.gameplat.engine.games.colorcards.view.ColorCardsView.Action.*;
import static org.junit.Assert.*;

public class ColorCardsFoldTest {
    private static final UUID TABLE = new UUID(81, 1), ROUND = new UUID(81, 2);
    private static final UUID PLAYER = new UUID(81, 3), OTHER = new UUID(81, 4);
    private static final Card SHIELD = new Card(CardColor.NONE, CardKind.SHIELD, Card.NO_NUMBER, 1);

    private static Decision decision(long token, Action action) {
        var id = new Token(ROUND, token, 3);
        return action == CHOOSE_COLOR
                ? new Decision(id, Set.of(action), List.of(), false, List.of(RED, GREEN, BLUE, YELLOW))
                : new Decision(id, Set.of(PLAY, action), List.of(SHIELD), action == DRAW, List.of());
    }

    private static ColorCardsSnapshot view(long window, Decision decision, long remaining, UUID owner) {
        boolean paused = window == 0;
        var table = new Table(SHIELD, new TableColors(RED, RED), 70, 3, true, 0, 0, false,
                remaining, paused, paused ? PublicTimer.NONE : new PublicTimer(window, 30_000));
        return new ColorCardsSnapshot(ResourceLocation.tryParse("minecraft:overworld"), BlockPos.ZERO,
                TABLE, ROUND, List.of(new SeatEntry(3, owner, "A", 1)), Optional.of(table),
                Optional.of(new Personal(3, List.of(SHIELD), Optional.ofNullable(decision))),
                Optional.empty(), 0, Optional.empty(), new ManageCaps(paused, true, true, List.of(), 1));
    }

    @After
    public void clear() {
        ClientColorCards.replace(Optional.empty(), Panel.CLOSE, 0);
    }

    @Test
    public void clockAndTokenRefreshPreserveFoldUntilExplicitReopen() {
        ClientColorCards.replace(Optional.of(view(1, decision(1, DRAW), 30_000, PLAYER)), Panel.OPEN, 0);
        assertEquals(SCREEN, ClientColorCards.surface(PLAYER, true, false, false));
        assertTrue(ClientColorCards.fold());
        var refreshed = decision(2, DRAW);
        var next = Optional.of(view(1, refreshed, 29_000, PLAYER));
        ClientColorCards.replace(next, Panel.KEEP, 1000);
        assertEquals(HUD, ClientColorCards.surface(PLAYER, true, false, true));
        assertEquals(NONE, ClientColorCards.surface(PLAYER, false, false, false));
        assertEquals(NONE, ClientColorCards.surface(OTHER, true, false, false));
        assertEquals(28_000, ClientColorCards.progress(2000).orElseThrow().remainingMillis());
        assertFalse(ClientColorCards.beginSubmission(TABLE, refreshed.token()));
        ClientColorCards.replace(next, Panel.OPEN, 2000);
        assertEquals(SCREEN, ClientColorCards.surface(PLAYER, true, false, false));
        assertFalse(ClientColorCards.folded());
    }

    @Test
    public void automaticActionsAlsoSupportFoldingAndRestoreOnWindowChange() {
        ClientColorCards.replace(Optional.of(view(1, decision(1, DRAW), 20_000, PLAYER)), Panel.OPEN, 0);
        assertTrue(ClientColorCards.fold());
        var auto = new Decision(new Token(ROUND, 2, 3), Set.of(PASS_EMPTY), List.of(), false, List.of());
        ClientColorCards.replace(Optional.of(view(2, auto, 29_000, PLAYER)), Panel.KEEP, 1000);
        assertFalse(ClientColorCards.folded());
        assertEquals(SCREEN, ClientColorCards.surface(PLAYER, true, false, false));
        assertEquals(SCREEN, ClientColorCards.surface(PLAYER, true, false, true));
        assertTrue(ClientColorCards.fold());
        assertEquals(HUD, ClientColorCards.surface(PLAYER, true, false, false));
        assertFalse(ClientColorCards.beginSubmission(TABLE, auto.token()));
        ClientColorCards.replace(Optional.of(view(2, auto, 28_000, PLAYER)), Panel.KEEP, 2000);
        assertEquals(HUD, ClientColorCards.surface(PLAYER, true, false, true));
        ClientColorCards.replace(Optional.of(view(3, decision(3, DRAW), 30_000, PLAYER)), Panel.KEEP, 4000);
        assertEquals(SCREEN, ClientColorCards.surface(PLAYER, true, false, true));
        assertEquals(SCREEN, ClientColorCards.surface(PLAYER, true, false, false));
    }

    @Test
    public void consecutiveDecisionsRestoreEvenWithoutAnInterveningWaitingFrame() {
        int window = 0;
        for (var action : List.of(DRAW, CHOOSE_COLOR, ACCEPT_PENALTY, ACCEPT_LIGHTNING, PASS_BONUS, DRAW, DRAW)) {
            var choice = decision(++window, action);
            ClientColorCards.replace(Optional.of(view(window, choice, 9000, PLAYER)), Panel.KEEP, 0);
            assertEquals(SCREEN, ClientColorCards.surface(PLAYER, true, false, false));
            assertTrue(ClientColorCards.fold());
            assertEquals(HUD, ClientColorCards.surface(PLAYER, true, false, false));
            assertEquals(choice, ClientColorCards.current().orElseThrow().personal().orElseThrow().decision().orElseThrow());
        }
        ClientColorCards.replace(Optional.of(view(window, null, 0, PLAYER)), Panel.KEEP, 9000);
        assertFalse(ClientColorCards.folded());
        assertFalse(ClientColorCards.fold());
        assertEquals(HUD, ClientColorCards.surface(PLAYER, true, false, false));
        assertEquals(SCREEN, ClientColorCards.surface(PLAYER, true, false, true));
    }

    @Test
    public void resumeTakeoverAndUnsubscribeClearThePreviousFold() {
        var active = Optional.of(view(1, decision(1, DRAW), 15_000, PLAYER));
        ClientColorCards.replace(active, Panel.KEEP, 0);
        assertTrue(ClientColorCards.fold());
        ClientColorCards.replace(Optional.of(view(0, null, 0, PLAYER)), Panel.KEEP, 100);
        assertEquals(SCREEN, ClientColorCards.surface(PLAYER, true, false, false));
        assertTrue(ClientColorCards.fold());
        ClientColorCards.replace(active, Panel.KEEP, 200);
        assertTrue(ClientColorCards.fold());
        ClientColorCards.replace(Optional.of(view(1, decision(2, DRAW), 14_000, OTHER)), Panel.KEEP, 1000);
        assertEquals(SCREEN, ClientColorCards.surface(OTHER, true, false, false));
        assertTrue(ClientColorCards.fold());
        ClientColorCards.replace(Optional.empty(), Panel.CLOSE, 1500);
        assertFalse(ClientColorCards.folded());
        assertFalse(ClientColorCards.fold());
    }
}
