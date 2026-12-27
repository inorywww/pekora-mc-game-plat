package dev.gameplat.common.client.colorcards.screen;

import dev.gameplat.common.client.ClientColorCards;
import dev.gameplat.common.client.colorcards.input.CardInputMode;
import dev.gameplat.common.client.colorcards.input.CardInputMode.Surface;
import dev.gameplat.common.game.colorcards.network.request.ColorCardsActionRequest;
import dev.gameplat.common.game.colorcards.network.update.ColorCardsUpdate.Panel;
import dev.gameplat.common.game.colorcards.session.ColorCardsSession;
import dev.gameplat.common.game.colorcards.session.SessionFixture;
import dev.gameplat.common.game.colorcards.sync.ColorCardsSync;
import dev.gameplat.common.game.colorcards.view.ColorCardsSnapshot;
import dev.gameplat.engine.games.colorcards.RoundRandom;
import dev.gameplat.engine.games.colorcards.card.StandardDeck;
import dev.gameplat.engine.room.GameRoom.Member;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import org.junit.After;
import org.junit.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static dev.gameplat.engine.games.colorcards.card.CardColor.*;
import static org.junit.Assert.*;

public class MatchDisplayTest {
    private static final UUID TABLE = new UUID(11, 1), A = new UUID(11, 2), B = new UUID(11, 3);
    private long now;

    private ColorCardsSession start() {
        var ids = new ArrayList<>(List.of("none/wild/1", "red/8/1", "red/clear_color/1", "blue/0/1"));
        for (int i = 1; i <= 5; i++) {
            ids.add("red/" + i + "/1");
            ids.add("blue/" + i + "/1");
        }
        ids.add("red/9/1");
        for (var card : StandardDeck.cards()) if (!ids.contains(card.id())) ids.add(card.id());
        return SessionFixture.start(TABLE, List.of(new Member(A, 0, 8), new Member(B, 2, 3)), Map.of(),
                RoundRandom.scripted(11, List.of(8, 3), ids, 8, List.of()), () -> now, () -> {});
    }

    private ColorCardsSnapshot update(ColorCardsSession session) {
        var view = ColorCardsSync.project(ResourceLocation.tryParse("minecraft:overworld"), BlockPos.ZERO, session, A);
        ClientColorCards.replace(Optional.of(view), Panel.KEEP, now);
        return view;
    }

    private Surface surface(boolean foreground) {
        return CardInputMode.surface(ClientColorCards.current().orElse(null), A, true,
                foreground && ClientColorCards.expanded(), false, false);
    }

    @After
    public void clear() {
        ClientColorCards.disconnect();
    }

    @Test
    public void dealChoiceCoverWaitSettlementAndSameTableRestart() {
        var game = start();
        var first = update(game);
        assertEquals(Surface.HUD, surface(true));
        now += 2000;
        assertTrue(game.tick());
        var turn = update(game);
        assertEquals(Surface.SCREEN, surface(true));
        var decision = turn.personal().orElseThrow().decision().orElseThrow();
        var selection = ClientColorCards.display().selection;
        var wild = decision.playable().stream().filter(c -> c.id().equals("none/wild/1")).findFirst().orElseThrow();
        assertTrue(selection.toggle(turn, wild));
        assertEquals(Surface.NONE, surface(false));
        assertTrue(game.play(A, decision.token(), List.of(wild.id())).accepted());
        var choice = update(game).personal().orElseThrow().decision().orElseThrow();
        assertFalse(selection.hasSelection());
        assertEquals(Surface.NONE, surface(false));
        now += 1500;
        update(game);
        assertEquals(8500, ClientColorCards.progress(now).orElseThrow().remainingMillis());
        assertEquals(Surface.SCREEN, surface(true));
        var clover = ClientColorCards.display().clover;
        var request = ClientColorCards.prepare(ColorCardsActionRequest.chooseColor(TABLE, choice.token(), RED)).orElseThrow();
        clover.pick(request.token(), request.color().orElseThrow(), now);
        assertTrue(ClientColorCards.prepare(ColorCardsActionRequest.chooseColor(TABLE, choice.token(), GREEN)).isEmpty());
        assertTrue(game.chooseColor(A, choice.token(), RED).accepted());
        update(game);
        assertEquals(Surface.HUD, surface(true));
        assertEquals(RED, clover.release(now + 20));
        var other = game.view(B).personal().orElseThrow().decision().orElseThrow();
        assertTrue(game.play(B, other.token(), List.of("red/8/1")).accepted());
        var last = update(game).personal().orElseThrow().decision().orElseThrow();
        assertEquals(Surface.SCREEN, surface(true));
        assertEquals(NONE, clover.release(now + 30));
        assertTrue(game.play(A, last.token(), List.of("red/clear_color/1")).accepted());
        assertTrue(update(game).settlement().isPresent());
        assertEquals(Surface.SCREEN, surface(true));
        ClientColorCards.dismissSettlement();
        update(game);
        assertEquals(Surface.NONE, surface(true));
        assertNotEquals(first.roundId(), update(start()).roundId());
        assertEquals(Surface.HUD, surface(true));
    }

    @Test
    public void oldOperatorCannotRetainPrivateOrInteractiveLayer() {
        var game = start();
        now += 2000;
        assertTrue(game.tick());
        var turn = update(game);
        var decision = turn.personal().orElseThrow().decision().orElseThrow();
        var selection = ClientColorCards.display().selection;
        assertTrue(selection.toggle(turn, decision.playable().get(0)));
        assertTrue(game.yieldSeat(A));
        var replacement = new UUID(11, 4);
        assertTrue(game.takeOverSeat(8, replacement, "C", false));
        assertTrue(update(game).personal().isEmpty());
        assertTrue(ClientColorCards.current().isEmpty());
        assertTrue(ClientColorCards.progress(now).isEmpty());
        assertFalse(ClientColorCards.hasActiveMatch());
        assertFalse(selection.hasSelection());
        assertEquals(Surface.NONE, surface(true));
        assertFalse(ClientColorCards.beginSubmission(TABLE, decision.token()));
        assertFalse(game.play(A, decision.token(), List.of("none/wild/1")).accepted());
        assertTrue(game.view(replacement).personal().orElseThrow().decision().isPresent());
    }
}
