package dev.gameplat.common.game.texasholdem.sync;

import dev.gameplat.common.game.texasholdem.network.HoldemRequest;
import dev.gameplat.common.game.texasholdem.network.HoldemState;
import dev.gameplat.common.game.texasholdem.session.HoldemSession;
import dev.gameplat.common.world.room.HoldemPanels;
import dev.gameplat.common.world.table.TableMatchStorage;
import dev.gameplat.engine.control.ComputerRoster;
import dev.gameplat.engine.Presence;
import dev.gameplat.engine.games.texasholdem.TexasHoldem;
import dev.gameplat.engine.room.GameRoom.Member;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import org.junit.Test;
import dev.gameplat.common.game.texasholdem.network.HoldemReady;
import dev.gameplat.common.game.texasholdem.network.HoldemUpdate;
import io.netty.buffer.Unpooled;
import net.minecraft.network.FriendlyByteBuf;
import java.util.concurrent.atomic.AtomicLong;

import static dev.gameplat.engine.games.texasholdem.betting.BetDecision.Action.FOLD;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static dev.gameplat.common.game.texasholdem.network.HoldemRequest.Kind.*;
import static dev.gameplat.engine.games.texasholdem.betting.BetDecision.Action.CALL;
import static dev.gameplat.engine.games.texasholdem.betting.BetDecision.Action.RAISE;
import static org.junit.Assert.*;

public class HoldemSyncTest {
    private static final ResourceLocation WORLD = ResourceLocation.tryBuild("minecraft", "overworld");
    private static final BlockPos POS = new BlockPos(15, 92, -16);
    private final UUID a = UUID.randomUUID(), b = UUID.randomUUID(), table = UUID.randomUUID();
    private final TableMatchStorage storage = new TableMatchStorage(TexasHoldem.GAME.id());
    private final HoldemSession session = (HoldemSession) storage.start(table,
            List.of(new Member(a, 3, 42), new Member(b, 7, 21)), Map.of(), 4096, () -> {}, () -> {});

    private static HoldemState personal(HoldemSession session, UUID player) {
        return HoldemSync.state(WORLD, POS, session, player, true, Optional.empty());
    }

    @Test
    public void onlyReadingParticipantsReceiveAndMayUseReadiness() {
        var clock = new AtomicLong();
        var game = HoldemSession.start(table, session.members(), Map.of(), ComputerRoster.EMPTY,
                4096, clock::get, () -> {}, () -> {});
        clock.set(4_200);
        game.tick();
        var betting = personal(game, a);
        assertFalse(HoldemSync.accepts(betting, HoldemRequest.ready(betting)));
        assertTrue(game.submit(a, betting.token(), FOLD, 0));
        assertEquals(0, personal(game, a).token());
        var result = personal(game, a).view().result().orElseThrow();
        clock.addAndGet(result.displayMillis() - result.readingMillis() - 1);
        game.tick();
        assertEquals(0, personal(game, a).token());
        assertEquals(HoldemReady.NONE, personal(game, a).ready());
        clock.incrementAndGet();
        game.tick();
        var reading = personal(game, a);
        var request = HoldemRequest.ready(reading);
        var buf = new FriendlyByteBuf(Unpooled.buffer());
        try {
            request.encode(buf);
            assertEquals(request, HoldemRequest.decode(buf));
            assertTrue(HoldemSync.accepts(reading, request));
            var prompt = HoldemSync.state(WORLD, POS, game, a, true, Optional.of(new HoldemPanels.Prompt(17, false)));
            assertFalse(HoldemSync.accepts(prompt, request));
            assertTrue(game.ready(a, request.token()));
            var mine = personal(game, a);
            assertFalse(HoldemSync.accepts(mine, request));
            assertEquals(new HoldemReady(1, 2, true), mine.ready());
            assertEquals(new HoldemReady(1, 2, false), personal(game, b).ready());
            var update = new HoldemUpdate(Optional.of(mine), false, game.time());
            update.encode(buf);
            assertEquals(update, HoldemUpdate.decode(buf));
            assertFalse(buf.isReadable());
            assertEquals(0, game.publicTime().remaining());
            for (var outside : List.of(HoldemSync.board(WORLD, POS, game), personal(game, null))) {
                assertEquals(HoldemReady.NONE, outside.ready());
                assertEquals(0, outside.token());
                assertEquals(0, outside.seconds());
                assertFalse(HoldemSync.accepts(outside, request));
            }
            assertTrue(game.ready(b, request.token()));
            assertFalse(HoldemSync.accepts(personal(game, b), request));
        } finally {
            buf.release();
        }
    }

    @Test
    public void onlyActualDecisionCanCommitAtOriginalTable() {
        assertTrue(session.match().finishDeal(1, 0));
        var view = personal(session, a);
        var bet = HoldemRequest.bet(view, RAISE, 100);
        assertTrue(HoldemSync.accepts(view, bet));
        assertFalse(HoldemSync.accepts(personal(session, b), bet));
        assertFalse(HoldemSync.accepts(personal(session, null), bet));
        assertFalse(HoldemSync.accepts(HoldemSync.board(WORLD, POS, session), bet));
        for (long n : new long[]{Long.MIN_VALUE, -1, 0, 39, 1000, Long.MAX_VALUE}) {
            assertFalse(HoldemSync.accepts(view, HoldemRequest.bet(view, RAISE, n)));
        }
        var other = ResourceLocation.tryBuild("minecraft", "the_end");
        long t = session.token();
        var round = session.roundId();
        for (var stale : List.of(new HoldemRequest(other, POS, table, round, t, BET, CALL, 0),
                new HoldemRequest(WORLD, POS.north(), table, round, t, BET, CALL, 0),
                new HoldemRequest(WORLD, POS, UUID.randomUUID(), round, t, BET, CALL, 0),
                new HoldemRequest(WORLD, POS, table, UUID.randomUUID(), t, BET, CALL, 0),
                new HoldemRequest(WORLD, POS, table, round, t + 1, BET, CALL, 0))) {
            assertFalse(HoldemSync.accepts(view, stale));
        }
        assertTrue(session.submit(a, t, RAISE, 100));
        assertFalse(HoldemSync.accepts(personal(session, a), bet));
        assertFalse(HoldemSync.accepts(personal(session, b), bet));
    }

    @Test
    public void managementConfirmationIsSeparateFromOrdinaryRevisionAndPublicView() {
        assertTrue(session.match().finishDeal(1, 0));
        var publicView = HoldemSync.board(WORLD, POS, session);
        var outside = personal(session, null);
        assertEquals(publicView.view(), outside.view());
        assertFalse(HoldemSync.accepts(publicView, HoldemRequest.manage(publicView, CLEAR)));
        assertTrue(HoldemSync.accepts(outside, HoldemRequest.manage(outside, CLEAR)));
        assertFalse(HoldemSync.accepts(outside, HoldemRequest.manage(outside, CONFIRM_CLEAR)));
        var confirm = HoldemSync.state(WORLD, POS, session, null, true, Optional.of(new HoldemPanels.Prompt(session.revision() + 77, false)));
        assertFalse(HoldemSync.accepts(confirm, HoldemRequest.manage(outside, CONFIRM_CLEAR)));
        assertTrue(HoldemSync.accepts(confirm, HoldemRequest.manage(confirm, CONFIRM_CLEAR)));
        assertFalse(HoldemSync.accepts(confirm, HoldemRequest.manage(confirm, CLEAR)));
    }

    @Test
    public void replacementAndClearNeverShareAuthorityAndOutsideHasNoMaidIdentity() {
        UUID c = UUID.randomUUID();
        var mixed = HoldemSession.start(table, List.of(new Member(a, 3, 42), new Member(b, 7, 21),
                new Member(c, 4, 8)), Map.of(), new ComputerRoster(Map.of(), Map.of(21, b, 8, c)),
                101, () -> {}, () -> {});
        var owner = personal(mixed, a);
        assertEquals(Map.of(21, b, 8, c), owner.drivers().maidIds());
        assertEquals(mixed.match().viewFor(a).ownCards(), owner.view().ownCards());
        assertTrue(owner.view().showdown().isEmpty());
        assertTrue(personal(mixed, null).drivers().maidIds().isEmpty());
        assertTrue(HoldemSync.board(WORLD, POS, mixed).drivers().maidIds().isEmpty());

        mixed.updatePresence(a, Presence.AWAY);
        mixed.updateComputerPresence(21, false);
        mixed.updatePresence(a, Presence.SEATED);
        var prompt = personal(mixed, a);
        assertTrue(prompt.needsMaidReplacement());
        assertTrue(HoldemSync.accepts(prompt, HoldemRequest.manage(prompt, RESUME)));
        assertFalse(HoldemSync.accepts(prompt, HoldemRequest.manage(prompt, CONFIRM_REPLACE)));
        for (boolean replace : new boolean[]{true, false}) {
            var confirmed = HoldemSync.state(WORLD, POS, mixed, a, true,
                    Optional.of(new HoldemPanels.Prompt(mixed.revision() + 17, replace)));
            assertEquals(replace, HoldemSync.accepts(confirmed, HoldemRequest.manage(confirmed, CONFIRM_REPLACE)));
            assertEquals(!replace, HoldemSync.accepts(confirmed, HoldemRequest.manage(confirmed, CONFIRM_CLEAR)));
            assertFalse(HoldemSync.accepts(confirmed, HoldemRequest.manage(confirmed, RESUME)));
        }
        mixed.disconnects().updateChairs(255 ^ (1 << 7));
        assertFalse(personal(mixed, a).needsMaidReplacement());
        assertTrue(personal(mixed, a).drivers().missingChairs().contains(21));
    }

    @Test
    public void liveReloadPreservesCardsAndNextDecisionButInvalidatesPackets() {
        assertTrue(session.match().finishDeal(1, 0));
        assertTrue(session.submit(a, session.token(), RAISE, 125));
        var old = personal(session, b);
        var tag = new CompoundTag();
        storage.save(tag);
        storage.load(table, tag, () -> 0L, () -> {}, () -> {});
        var restored = storage.activeSession(HoldemSession.class).orElseThrow();
        assertTrue(session.controls().closed());
        assertTrue(restored.paused());
        assertEquals(session.match().snapshot(), restored.match().snapshot());
        restored.updatePresence(b, Presence.SEATED);
        assertTrue(personal(restored, b).canResume());
        assertFalse(personal(restored, null).canResume());
        restored.updatePresence(a, Presence.SEATED);
        var next = personal(restored, b);
        assertEquals(old.view(), next.view());
        assertEquals(old.decision().orElseThrow().amounts(), next.decision().orElseThrow().amounts());
        assertFalse(HoldemSync.accepts(next, HoldemRequest.bet(old, CALL, 0)));
        assertTrue(HoldemSync.accepts(next, HoldemRequest.bet(next, CALL, 0)));
    }
}
