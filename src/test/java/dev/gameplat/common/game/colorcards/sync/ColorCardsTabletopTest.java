package dev.gameplat.common.game.colorcards.sync;

import dev.gameplat.common.world.table.TableMatchStorage;
import dev.gameplat.common.game.colorcards.session.ColorCardsSession;
import dev.gameplat.common.game.colorcards.session.SessionFixture;
import dev.gameplat.common.game.colorcards.view.ColorCardsTabletop;
import dev.gameplat.engine.Presence;
import dev.gameplat.engine.games.colorcards.RoundRandom;
import dev.gameplat.engine.games.colorcards.card.CardColor;
import dev.gameplat.engine.games.colorcards.card.CardKind;
import dev.gameplat.engine.games.colorcards.card.StandardDeck;
import dev.gameplat.engine.games.colorcards.rules.ColorCards;
import dev.gameplat.engine.room.GameRoom.Member;
import net.minecraft.nbt.CompoundTag;
import org.junit.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static dev.gameplat.common.game.colorcards.view.ColorCardsTabletop.Phase.*;
import static org.junit.Assert.*;

public class ColorCardsTabletopTest {
    private static final UUID TABLE = new UUID(1, 1);
    private static final UUID A = new UUID(0, 1);
    private static final UUID B = new UUID(0, 2);
    private static final List<Member> MEMBERS = List.of(new Member(B, 3, 10), new Member(A, 1, 20));

    @Test
    public void mapsSparseChairsAndPreservesBacksAcrossPauseReloadAndClear() {
        var storage = new TableMatchStorage(ColorCards.GAME.id());
        assertTrue(storage.latestSession(ColorCardsSession.class).map(ColorCardsSession::tabletop).isEmpty());
        var session = storage.start(TABLE, MEMBERS, Map.of(A, "Alice", B, "Bob"), 42L, () -> {}, () -> {});
        var opening = storage.latestSession(ColorCardsSession.class).orElseThrow().tabletop();
        assertEquals(TABLE, opening.tableId());
        assertEquals(session.roundId(), opening.roundId());
        assertEquals(PLAYING, opening.phase());
        assertEquals(List.of(1, 3), opening.hands().stream().map(ColorCardsTabletop.Hand::chairIndex).toList());
        assertEquals(Optional.of(A), opening.hands().get(0).operator());
        assertThrows(UnsupportedOperationException.class, () -> opening.hands().clear());

        assertTrue(session.updatePresence(A, Presence.OFFLINE));
        assertTrue(session.updatePresence(B, Presence.OFFLINE));
        var paused = storage.latestSession(ColorCardsSession.class).orElseThrow().tabletop();
        assertEquals(PAUSED, paused.phase());
        assertEquals(opening.hands(), paused.hands());
        assertEquals(opening.piles(), paused.piles());
        var tag = new CompoundTag();
        storage.save(tag);
        storage.load(TABLE, tag, () -> {}, () -> {});
        assertEquals(paused, storage.latestSession(ColorCardsSession.class).orElseThrow().tabletop());
        storage.clear();
        assertTrue(storage.latestSession(ColorCardsSession.class).map(ColorCardsSession::tabletop).isEmpty());
    }

    @Test
    public void closingWildStaysNeutralAfterPersonalTableDisappears() {
        var ids = new ArrayList<>(List.of(
                "red/0/1", "red/8/1", "red/1/1", "red/9/1", "red/2/1", "blue/0/1",
                "red/3/1", "blue/1/1", "red/4/1", "blue/2/1", "red/5/1", "blue/3/1",
                "none/wild/1", "blue/4/1", "red/7/1"));
        for (var card : StandardDeck.cards()) if (!ids.contains(card.id())) ids.add(card.id());
        var random = RoundRandom.scripted(42, List.of(20, 10), ids, 20, List.of());
        long[] clock = {0L};
        var session = SessionFixture.start(TABLE, MEMBERS, Map.of(), random, () -> clock[0], () -> {});
        clock[0] += 2_000L;
        assertTrue(session.tick());
        play(session, A, "red/0/1", "red/1/1", "red/2/1", "red/3/1", "red/4/1");
        play(session, B, "red/8/1");
        play(session, A, "red/5/1");
        play(session, B, "red/9/1");
        play(session, A, "none/wild/1");
        assertTrue(session.view(A).table().isEmpty());
        var end = session.tabletop();
        assertEquals(SETTLED, end.phase());
        assertEquals(0, end.hands().get(0).count());
        assertEquals(10, end.piles().discardSize());
        assertEquals(CardKind.WILD, end.piles().kind());
        assertEquals(CardColor.NONE, end.piles().faceColor());
        assertFalse(end.piles().awaitingColor());
    }

    private static void play(ColorCardsSession session, UUID actor, String... cards) {
        var token = session.view(actor).personal().orElseThrow().decision().orElseThrow().token();
        assertTrue(session.play(actor, token, List.of(cards)).accepted());
    }
}
