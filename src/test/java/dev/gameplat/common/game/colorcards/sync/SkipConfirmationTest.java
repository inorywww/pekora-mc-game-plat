package dev.gameplat.common.game.colorcards.sync;

import dev.gameplat.common.game.colorcards.network.request.ColorCardsActionRequest;
import dev.gameplat.common.game.colorcards.network.update.ColorCardsUpdate;
import dev.gameplat.common.game.colorcards.session.ColorCardsSession;
import dev.gameplat.common.game.colorcards.session.SessionFixture;
import dev.gameplat.engine.games.colorcards.RoundRandom;
import dev.gameplat.engine.games.colorcards.card.StandardDeck;
import dev.gameplat.engine.games.colorcards.event.CardEffect;
import dev.gameplat.engine.room.GameRoom.Member;
import io.netty.buffer.Unpooled;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import org.junit.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static dev.gameplat.engine.games.colorcards.view.ColorCardsView.Action.*;
import static org.junit.Assert.*;

public class SkipConfirmationTest {
    private static final UUID TABLE = new UUID(20, 1);
    private static final UUID A = new UUID(0, 1), B = new UUID(0, 2);
    private long now;

    private ColorCardsSession playSkip() {
        var ids = new ArrayList<String>();
        ids.add("red/skip/1");
        ids.add("red/1/1");
        for (var card : StandardDeck.NEW_GAME.contents()) {
            if (ids.size() == 14) ids.add("red/9/1");
            if (!card.id().equals("red/9/1") && !ids.contains(card.id())) ids.add(card.id());
        }
        var random = RoundRandom.scripted(42L, List.of(8, 3), ids, 8, List.of());
        var session = SessionFixture.start(TABLE, List.of(new Member(A, 0, 8), new Member(B, 2, 3)),
                Map.of(), random, () -> now, () -> {});
        now += 2000;
        assertTrue(session.tick());
        var opener = session.view(A).personal().orElseThrow().decision().orElseThrow().token();
        assertFalse(session.act(A, opener, CONFIRM_SKIP).accepted());
        assertTrue(session.play(A, opener, List.of("red/skip/1")).accepted());
        assertEquals(2000, session.tabletop().turn().orElseThrow().transitionMillis());
        assertTrue(session.drainFrame().actions().stream().flatMap(action -> action.events().stream())
                .anyMatch(new CardEffect.Skipped(8, 3)::equals));
        return session;
    }

    @Test
    public void onlyTheSkippedPlayerMayAdvanceWithoutPlayingOrDrawing() {
        var session = playSkip();
        now += 800;
        var view = ColorCardsSync.project(ResourceLocation.tryParse("minecraft:overworld"), BlockPos.ZERO, session, B);
        var buf = new FriendlyByteBuf(Unpooled.buffer());
        try {
            new ColorCardsUpdate(Optional.of(view), ColorCardsUpdate.Panel.KEEP).encode(buf);
            var received = ColorCardsUpdate.decode(buf).snapshot().orElseThrow();
            assertEquals(1200, received.table().orElseThrow().remainingMillis());
            assertTrue(session.view(A).personal().orElseThrow().decision().isEmpty());
            var decision = received.personal().orElseThrow().decision().orElseThrow();
            assertEquals(Set.of(CONFIRM_SKIP), decision.actions());
            assertTrue(decision.automatic());
            assertTrue(decision.playable().isEmpty());
            var token = decision.token();
            var before = session.exportSave();
            ColorCardsActionRequest.simple(TABLE, token, CONFIRM_SKIP).encode(buf);
            var click = ColorCardsActionRequest.decode(buf);
            assertFalse(ColorCardsSync.dispatchAction(session, A, click));
            assertFalse(ColorCardsSync.dispatchAction(session, B,
                    new ColorCardsActionRequest(TABLE, token.roundId(), token.number(), 3,
                            CONFIRM_SKIP, List.of("red/1/1"), Optional.empty())));
            assertFalse(session.play(B, token, List.of("red/1/1")).accepted());
            assertFalse(session.act(B, token, DRAW).accepted());
            assertFalse(session.act(B, token, PASS_EMPTY).accepted());
            assertTrue(ColorCardsSync.dispatchAction(session, B, click));
            assertFalse(ColorCardsSync.dispatchAction(session, B, click));
            assertEquals(8, session.exportSave().actingSeat());
            assertEquals(before.seats(), session.exportSave().seats());
            assertEquals(before.stock(), session.exportSave().stock());
            assertTrue(session.drainFrame().actions().isEmpty());
        } finally {
            buf.release();
        }
    }

    @Test
    public void expirationWinsAgainstTheSameTickClickWithoutASecondWait() {
        var session = playSkip();
        var token = session.view(B).personal().orElseThrow().decision().orElseThrow().token();
        now += 1999;
        assertFalse(session.tick());
        now++;
        assertFalse(session.act(B, token, CONFIRM_SKIP).accepted());
        assertTrue(session.tick());
        assertFalse(session.tick());
        assertEquals(8, session.exportSave().actingSeat());
        assertEquals(30_000, session.view(A).table().orElseThrow().remainingMillis());
        assertTrue(session.drainFrame().actions().isEmpty());
    }
}
