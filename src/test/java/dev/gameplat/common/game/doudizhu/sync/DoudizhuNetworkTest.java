package dev.gameplat.common.game.doudizhu.sync;

import dev.gameplat.common.game.colorcards.session.ColorCardsSession;
import dev.gameplat.common.game.doudizhu.network.DoudizhuRequest;
import dev.gameplat.common.game.doudizhu.network.DoudizhuTableUpdate;
import dev.gameplat.common.game.doudizhu.network.DoudizhuUpdate;
import dev.gameplat.common.game.doudizhu.network.DoudizhuView;
import dev.gameplat.common.game.doudizhu.network.Management;
import dev.gameplat.common.game.doudizhu.network.PokerCodec;
import dev.gameplat.common.game.doudizhu.session.DoudizhuSession;
import dev.gameplat.common.world.table.TableMatchStorage;
import dev.gameplat.engine.control.ComputerRoster;
import dev.gameplat.engine.Presence;
import dev.gameplat.engine.games.colorcards.rules.ColorCards;
import dev.gameplat.engine.games.doudizhu.Doudizhu;
import dev.gameplat.engine.games.doudizhu.cards.PokerCard;
import dev.gameplat.engine.games.doudizhu.round.Action;
import dev.gameplat.engine.games.doudizhu.round.Phase;
import dev.gameplat.engine.games.doudizhu.round.Settlement.Spring;
import dev.gameplat.engine.room.GameRoom.Member;
import io.netty.buffer.Unpooled;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import org.junit.Test;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.junit.Assert.*;

public class DoudizhuNetworkTest {
    private static final ResourceLocation WORLD = ResourceLocation.tryParse("minecraft:overworld");
    private static final BlockPos POS = new BlockPos(12, 65, -20);
    private static final UUID A = UUID.randomUUID(), B = UUID.randomUUID(), C = UUID.randomUUID();
    private static final UUID GUEST = UUID.randomUUID();
    private static final List<Member> MEMBERS = List.of(new Member(A, 3, 8), new Member(B, 1, 9), new Member(C, 0, 10));
    private static final Map<UUID, String> NAMES = Map.of(A, "甲", B, "乙", C, "丙");
    private long now;
    private final DoudizhuSession session = DoudizhuSession.start(UUID.randomUUID(), MEMBERS, NAMES,
            ComputerRoster.EMPTY, 8321, () -> now, () -> {}, () -> {});

    private Optional<DoudizhuView> view(UUID viewer, boolean seated, boolean teammate) {
        return DoudizhuViews.project(session, DoudizhuViews.board(WORLD, POS, session), viewer,
                seated, false, (a, b) -> teammate, (a, b) -> teammate);
    }

    private static byte[] packet(DoudizhuView v) {
        var update = new DoudizhuUpdate(Optional.of(v), false);
        var out = new FriendlyByteBuf(Unpooled.buffer());
        try {
            PokerCodec.writeView(update, out);
            byte[] data = new byte[out.readableBytes()];
            out.getBytes(0, data);
            assertEquals(update, PokerCodec.readView(out));
            assertFalse(out.isReadable());
            return data;
        } finally {
            out.release();
        }
    }

    private static void excludes(byte[] bytes, List<PokerCard> cards) {
        String wire = new String(bytes, StandardCharsets.ISO_8859_1);
        for (var card : cards) assertFalse(card.id(), wire.contains(card.id()));
    }

    @Test
    public void openingIsConsumedOncePerDealAndNeverRestoredFromStorage() {
        assertTrue(session.takeNewDeal());
        assertFalse(session.takeNewDeal());
        var restored = DoudizhuSession.restore(session.tableId(), session.roundId(), session.bindings(),
                session.round().snapshot(), () -> {}, () -> {});
        for (var member : MEMBERS) restored.updatePresence(member.playerId(), Presence.SEATED);
        assertFalse(restored.paused());
        assertFalse(restored.takeNewDeal());
        for (int i = 0; i < 12 && session.round().dealNumber() == 1; i++) {
            session.round().advance(session.round().remainingMillis());
        }
        assertEquals(2, session.round().dealNumber());
        assertTrue(session.takeNewDeal());
        assertFalse(session.takeNewDeal());
    }

    @Test
    public void publicAndPrivateBytesExcludeAllOtherHandsAndDarkBottom() {
        var board = DoudizhuViews.board(WORLD, POS, session);
        var state = session.round().snapshot();
        assertTrue(board.bottom().isEmpty());
        var out = new FriendlyByteBuf(Unpooled.buffer());
        try {
            var update = new DoudizhuTableUpdate(WORLD, POS, Optional.of(board), true, Spring.NONE);
            PokerCodec.writeTable(update, out);
            byte[] bytes = new byte[out.readableBytes()];
            out.getBytes(0, bytes);
            excludes(bytes, PokerCard.deck());
            assertEquals(update, PokerCodec.readTable(out));
            assertFalse(out.isReadable());
            var clear = new DoudizhuTableUpdate(WORLD, POS, Optional.empty());
            PokerCodec.writeTable(clear, out);
            assertEquals(clear, PokerCodec.readTable(out));
            var revoke = new DoudizhuUpdate(Optional.empty(), false);
            PokerCodec.writeView(revoke, out);
            assertEquals(revoke, PokerCodec.readView(out));
        } finally {
            out.release();
        }
        for (var member : MEMBERS) {
            var v = view(member.playerId(), true, true).orElseThrow();
            assertEquals(state.hands().get(member.seatId()), v.hand());
            byte[] wire = packet(v);
            excludes(wire, state.bottom());
            state.hands().forEach((seat, cards) -> {
                if (seat != member.seatId()) excludes(wire, cards);
            });
        }
        assertTrue(view(GUEST, false, false).isEmpty());
        assertTrue(view(GUEST, true, true).isEmpty());
        assertTrue(view(A, false, true).isEmpty());
    }

    @Test
    public void onlyTheBottomBecomesPublicAtRevealAndDecisionsGetTheirFullClock() {
        var round = session.round();
        var hidden = round.snapshot();
        round.advance(2000);
        for (var action : List.of(Action.CALL, Action.DECLINE_ROB, Action.DECLINE_ROB)) {
            var actor = MEMBERS.stream().filter(m -> round.actions(m.seatId()).contains(action)).findFirst().orElseThrow();
            assertTrue(session.act(actor.playerId(), round.window(), action, List.of()));
            round.advance(round.remainingMillis());
        }
        assertEquals(Phase.LANDLORD, round.phase());
        round.advance(999);
        for (var member : MEMBERS) {
            var before = view(member.playerId(), true, false).orElseThrow();
            assertTrue(before.board().bottom().isEmpty());
            assertEquals(17, before.hand().size());
            excludes(packet(before), hidden.bottom());
        }
        round.advance(1);
        assertEquals(Phase.REVEAL, round.phase());
        for (var member : MEMBERS) {
            var v = view(member.playerId(), true, false).orElseThrow();
            assertEquals(hidden.bottom(), v.board().bottom());
            assertEquals(0, v.board().seconds());
            assertTrue(v.actions().isEmpty());
            boolean landlord = v.self() == v.board().landlord();
            assertEquals(landlord ? 20 : 17, v.hand().size());
            assertEquals(landlord, v.hand().containsAll(hidden.bottom()));
            var wire = packet(v);
            hidden.hands().forEach((seat, cards) -> {
                if (seat != v.self()) excludes(wire, cards);
            });
        }
        round.advance(2999);
        assertEquals(Phase.REVEAL, round.phase());
        round.advance(1);
        for (var member : MEMBERS) {
            var v = view(member.playerId(), true, false).orElseThrow();
            assertEquals(16, v.board().seconds());
            assertTrue(v.actions().contains(Action.DOUBLE));
        }
        round.advance(16_000);
        round.advance(2000);
        assertEquals(Phase.LEAD, round.phase());
        assertEquals(60, DoudizhuViews.board(WORLD, POS, session).seconds());
    }

    @Test
    public void doublesStayPrivateUntilAllThreeLockAndNoActionsLeakAfterSettlement() {
        var r = session.round();
        r.advance(2000);
        for (int i = 0; i < 3; i++) {
            var action = i == 0 ? Action.CALL : Action.DECLINE_ROB;
            var member = MEMBERS.stream().filter(m -> r.actions(m.seatId()).contains(action)).findFirst().orElseThrow();
            assertTrue(session.act(member.playerId(), r.window(), action, List.of()));
            r.advance(Long.MAX_VALUE);
        }
        assertEquals(Phase.DOUBLE, r.phase());
        // 同一份手牌、叫抢和席位分别走加倍与不加倍，其他人看到的整份公开数据应完全相同。
        var other = DoudizhuSession.restore(session.tableId(), session.roundId(), session.bindings(),
                r.snapshot(), () -> {}, () -> {});
        for (var member : MEMBERS) other.updatePresence(member.playerId(), Presence.SEATED);
        assertTrue(other.act(A, other.round().window(), Action.DECLINE_DOUBLE, List.of()));
        assertTrue(session.act(A, r.window(), Action.DOUBLE, List.of()));
        assertEquals(DoudizhuViews.board(WORLD, POS, other), DoudizhuViews.board(WORLD, POS, session));
        var b = view(B, true, true).orElseThrow();
        assertTrue(b.result().isEmpty());
        assertEquals(3, b.board().bottom().size());
        assertTrue(b.board().seats().stream().allMatch(s -> s.doubled() == -1));
        assertTrue(b.board().seats().get(0).chosen());
        assertEquals(1, b.board().multiplier());
        var bytes = packet(b);
        for (int seat : List.of(8, 10)) {
            excludes(bytes, r.hand(seat).stream().filter(c -> !r.bottom().contains(c)).toList());
        }
        assertTrue(session.act(B, r.window(), Action.DECLINE_DOUBLE, List.of()));
        assertTrue(session.act(C, r.window(), Action.DOUBLE, List.of()));
        var revealed = view(B, true, true).orElseThrow();
        assertEquals(List.of(2, 1, 2), revealed.board().seats().stream().map(s -> s.doubled()).toList());
        for (int i = 0; i < 300 && !session.isSettled(); i++) {
            r.advance(Long.MAX_VALUE);
            var visible = view(A, true, false).orElseThrow();
            if (r.phase() == Phase.AUTO_PASS || r.phase() == Phase.FOLLOW) {
                assertEquals("FOLLOW", visible.board().phase());
                assertEquals(40, visible.board().seconds());
                int actor = visible.board().seats().stream().filter(s -> s.acting()).findFirst().orElseThrow().id();
                var local = view(session.operator(actor).orElseThrow(), true, false).orElseThrow();
                boolean choice = r.phase() == Phase.FOLLOW;
                assertEquals(!choice, local.automaticPass());
                assertTrue(DoudizhuSync.matches(local, DoudizhuRequest.action(local, Action.PASS, List.of())));
                assertEquals(choice, DoudizhuSync.matches(local, DoudizhuRequest.action(local, Action.PLAY, local.hand())));
            }
            if (r.phase() == Phase.FINISH) assertTrue(visible.points().isEmpty());
        }
        var end = view(B, true, false).orElseThrow();
        var result = r.settlement().orElseThrow();
        assertEquals(result.points(), end.points());
        assertEquals(result.spring(), end.result().orElseThrow().spring());
        assertEquals(result.rocketPlayed(), end.result().get().rocket());
        assertEquals(result.bidMultiplier(), end.result().get().bid());
        assertTrue(end.actions().isEmpty());
        assertFalse(end.canClear());
        assertTrue(view(GUEST, false, true).isEmpty());
        packet(end);
    }

    @Test
    public void springMultiplierIsPublicDuringFinishButPointsWaitForSettlement() {
        var round = session.round();
        for (int i = 0; i < 500 && round.phase() != Phase.FINISH; i++) round.advance(round.remainingMillis());
        assertEquals(Phase.FINISH, round.phase());
        var result = round.settlement().orElseThrow();
        assertEquals(Spring.SPRING, result.spring());
        var finishing = view(A, true, false).orElseThrow();
        assertEquals(result.commonMultiplier(), finishing.board().multiplier());
        assertTrue(finishing.result().isEmpty());
        packet(finishing);
        round.advance(round.remainingMillis());
        var settled = view(A, true, false).orElseThrow();
        assertEquals(finishing.board().multiplier(), settled.board().multiplier());
        assertEquals(result.points(), settled.points());
    }

    @Test
    public void managedPortraitSurvivesReconnectButOnlySeatingReturnsTheHand() {
        var hand = view(A, true, false).orElseThrow().hand();
        assertTrue(session.updatePresence(A, Presence.OFFLINE));
        now = 5_000;
        session.serverTick();
        var confirmation = view(GUEST, false, true).orElseThrow();
        assertEquals(List.of(8), confirmation.replacements());
        assertTrue(view(GUEST, false, false).isEmpty());
        excludes(packet(confirmation), PokerCard.deck());
        var out = new FriendlyByteBuf(Unpooled.buffer());
        try {
            PokerCodec.writeTable(new DoudizhuTableUpdate(WORLD, POS, Optional.of(confirmation.board())), out);
            var board = PokerCodec.readTable(out).board().orElseThrow();
            assertEquals(confirmation.board(), board);
            assertFalse(out.isReadable());
            var seat = board.seats().get(0);
            assertEquals("甲", seat.name());
            assertEquals("OFFLINE", seat.presence());
            assertEquals(Optional.of(A), seat.managedPlayer());
            assertTrue(board.seats().get(1).managedPlayer().isEmpty());
        } finally {
            out.release();
        }
        session.markOnline(A);
        assertTrue(view(A, true, false).isEmpty());
        assertTrue(view(A, false, false).isEmpty());
        var stale = DoudizhuRequest.manage(confirmation, Management.TAKE_OVER, 8);
        var blocked = view(GUEST, false, true).orElseThrow();
        assertFalse(DoudizhuSync.matches(blocked, stale));
        assertTrue(blocked.replacements().isEmpty());
        assertEquals("AWAY", blocked.board().seats().get(0).presence());
        assertEquals(Optional.of(A), blocked.board().seats().get(0).managedPlayer());
        assertTrue(session.updatePresence(A, Presence.SEATED));
        var back = view(A, true, false).orElseThrow();
        assertTrue(back.board().seats().get(0).managedPlayer().isEmpty());
        assertEquals(hand, back.hand());
        packet(back);
    }

    @Test
    public void onlyAuthorisedReplacementCanReceiveCardsAndOldOperatorIsRevoked() {
        session.updatePresence(A, Presence.AWAY);
        assertTrue(view(GUEST, false, true).orElseThrow().replacements().isEmpty());
        session.updatePresence(A, Presence.OFFLINE);
        now = 5_000;
        session.serverTick();
        assertTrue(session.isManaged(8));
        assertTrue(view(GUEST, false, false).isEmpty());
        var confirmation = view(GUEST, false, true).orElseThrow();
        assertEquals(List.of(8), confirmation.replacements());
        assertTrue(confirmation.actions().isEmpty());
        assertTrue(confirmation.hand().isEmpty());
        excludes(packet(confirmation), PokerCard.deck());
        assertTrue(session.takeOverSeat(8, GUEST, "丁", true));
        assertTrue(view(A, true, true).isEmpty());
        assertTrue(view(A, false, false).isEmpty());
        var guest = view(GUEST, true, false).orElseThrow();
        assertTrue(guest.board().seats().get(0).managedPlayer().isEmpty());
        assertEquals("丁", guest.board().seats().get(0).name());
        assertEquals(session.round().hand(8), guest.hand());
        assertFalse(DoudizhuSync.matches(guest, DoudizhuRequest.manage(confirmation, Management.CLEAR, -1)));
        packet(guest);
    }

    @Test
    public void requestsAreBoundToDimensionCenterTableRoundActorAndWindow() {
        var r = session.round();
        r.advance(2000);
        var v = MEMBERS.stream().map(m -> view(m.playerId(), true, false).orElseThrow())
                .filter(s -> s.actions().contains(Action.CALL)).findFirst().orElseThrow();
        var b = v.board();
        var good = DoudizhuRequest.action(v, Action.CALL, List.of());
        for (var request : List.of(good, DoudizhuRequest.manage(v, Management.YIELD, -1),
                DoudizhuRequest.action(v, Action.PLAY, v.hand()))) {
            var buf = new FriendlyByteBuf(Unpooled.buffer());
            try {
                request.encode(buf);
                assertEquals(request, DoudizhuRequest.decode(buf));
                assertFalse(buf.isReadable());
            } finally {
                buf.release();
            }
        }
        assertTrue(DoudizhuSync.matches(v, good));
        for (int i = 0; i < 5; i++) {
            var bad = new DoudizhuRequest(i == 0 ? ResourceLocation.tryParse("minecraft:the_end") : WORLD,
                    i == 1 ? POS.above() : POS, i == 2 ? UUID.randomUUID() : b.tableId(),
                    i == 3 ? UUID.randomUUID() : b.roundId(), i == 4 ? v.window() + 1 : v.window(),
                    Action.CALL, List.of(), null, -1);
            assertFalse(DoudizhuSync.matches(v, bad));
        }
        UUID actor = session.operator(v.self()).orElseThrow();
        assertFalse(session.act(GUEST, v.window(), Action.CALL, List.of()));
        assertTrue(session.act(actor, v.window(), Action.CALL, List.of()));
        assertFalse(session.act(actor, v.window(), Action.CALL, List.of()));
    }

    @Test
    public void reconnectRequiresActualReturnAndVacancyNeverGrantsThePreviousOperatorAccess() {
        var original = view(A, true, false).orElseThrow();
        assertTrue(session.updatePresence(A, Presence.OFFLINE));
        session.markOnline(A);
        assertTrue(view(A, true, false).isEmpty());
        assertTrue(view(A, false, false).isEmpty());
        assertTrue(session.updatePresence(A, Presence.SEATED));
        var returned = view(A, true, false).orElseThrow();
        assertEquals(original.hand(), returned.hand());
        assertNotEquals(original.window(), returned.window());
        assertFalse(DoudizhuSync.matches(returned, DoudizhuRequest.manage(original, Management.YIELD, -1)));
        assertTrue(session.yieldSeat(A));
        var offered = view(GUEST, false, false).orElseThrow();
        assertEquals(List.of(8), offered.replacements());
        assertFalse(offered.canClear());
        excludes(packet(offered), PokerCard.deck());
        assertTrue(session.takeOverSeat(8, GUEST, "丁", false));
        assertTrue(view(A, true, false).isEmpty());
        assertEquals(original.hand(), view(GUEST, true, false).orElseThrow().hand());
    }

    @Test
    public void wrongGameAndBrokenVersionsAreNotSilentlyOverwritten() {
        var storage = new TableMatchStorage(Doudizhu.GAME.id());
        storage.start(session.tableId(), MEMBERS, NAMES, 15, () -> {}, () -> {});
        var original = new CompoundTag();
        storage.save(original);
        var colors = new TableMatchStorage(ColorCards.GAME.id());
        colors.load(session.tableId(), original, () -> {}, () -> {});
        assertTrue(colors.hasBlockedCorruptSnapshot());
        storage.load(session.tableId(), original, () -> {}, () -> {});
        assertTrue(storage.latestSession(DoudizhuSession.class).orElseThrow().paused());
        assertTrue(storage.activeSession(ColorCardsSession.class).isEmpty());
        var broken = original.copy();
        broken.getCompound(TableMatchStorage.KEY_MATCH_SNAPSHOT).putInt("FormatVersion", 100);
        storage.load(session.tableId(), broken, () -> {}, () -> {});
        assertTrue(storage.hasBlockedCorruptSnapshot());
        assertThrows(IllegalStateException.class, () -> storage.start(session.tableId(), MEMBERS,
                NAMES, 3, () -> {}, () -> {}));
        var preserved = new CompoundTag();
        storage.save(preserved);
        assertEquals(broken, preserved);
        storage.clear();
        assertFalse(storage.hasBlockedCorruptSnapshot());
        assertTrue(storage.latestSession(DoudizhuSession.class).isEmpty());
    }
}
