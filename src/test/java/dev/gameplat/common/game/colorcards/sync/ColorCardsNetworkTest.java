package dev.gameplat.common.game.colorcards.sync;

import dev.gameplat.common.client.ClientColorCards;
import dev.gameplat.common.game.colorcards.network.request.ColorCardsActionRequest;
import dev.gameplat.common.game.colorcards.network.request.ColorCardsManageRequest;
import dev.gameplat.common.game.colorcards.network.update.CardDelivery;
import dev.gameplat.common.game.colorcards.network.update.ColorCardsUpdate;
import dev.gameplat.common.game.colorcards.network.update.ColorCardsUpdate.Panel;
import dev.gameplat.common.game.colorcards.session.ColorCardsSession;
import dev.gameplat.common.game.colorcards.session.SessionFixture;
import dev.gameplat.common.game.colorcards.view.ColorCardsSnapshot;
import dev.gameplat.engine.games.colorcards.Presence;
import dev.gameplat.engine.games.colorcards.RoundRandom;
import dev.gameplat.engine.games.colorcards.card.Card;
import dev.gameplat.engine.games.colorcards.card.CardColor;
import dev.gameplat.engine.games.colorcards.card.StandardDeck;
import dev.gameplat.engine.games.colorcards.card.CardKind;
import dev.gameplat.engine.games.colorcards.event.CardEffect;
import dev.gameplat.engine.games.colorcards.event.PublicAction;
import dev.gameplat.engine.games.colorcards.rules.ColorCards;
import dev.gameplat.engine.games.colorcards.view.ColorCardsView.Action;
import dev.gameplat.engine.room.GameRoom;
import io.netty.buffer.Unpooled;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import org.junit.After;
import org.junit.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.junit.Assert.*;

public class ColorCardsNetworkTest {
    private static final ResourceLocation DIM = ResourceLocation.tryParse("minecraft:overworld");
    private static final BlockPos POS = new BlockPos(12, 64, -8);
    private static final UUID TABLE_ID = new UUID(20, 1);
    private static final UUID HOST = new UUID(0, 1);
    private static final UUID GUEST = new UUID(0, 2);
    private static final UUID WATCHER = new UUID(0, 99);

    private long now = 10_000L;

    @After
    public void cleanup() {
        ClientColorCards.disconnect();
    }

    @Test
    public void announcementExpiresWithoutRefreshingAndCancelsOnDraw() {
        var base = ColorCardsSync.project(DIM, POS, startScripted(), HOST);
        ClientColorCards.replace(Optional.of(base), Panel.OPEN, 0);
        var single = announced(base, 1, 1);
        ClientColorCards.replace(Optional.of(single), Panel.KEEP, 100);
        ClientColorCards.replace(Optional.of(single), Panel.KEEP, 900);
        assertEquals(800L, ClientColorCards.announcementAge(900));
        assertEquals(Optional.of(HOST), ClientColorCards.announcement(1599));
        assertTrue(ClientColorCards.announcement(1600).isEmpty());
        ClientColorCards.replace(Optional.of(announced(base, 1, 2)), Panel.KEEP, 1700);
        ClientColorCards.replace(Optional.of(announced(base, 2, 1)), Panel.KEEP, 1800);
        assertEquals(Optional.of(HOST), ClientColorCards.announcement(1801));
        ClientColorCards.replace(Optional.of(announced(base, 2, 2)), Panel.KEEP, 1900);
        assertTrue(ClientColorCards.announcement(1900).isEmpty());
        ClientColorCards.replace(Optional.empty(), Panel.CLOSE, 2000);
        ClientColorCards.replace(Optional.of(single), Panel.OPEN, 2100);
        assertTrue(ClientColorCards.announcement(2100).isEmpty());
    }

    private static ColorCardsSnapshot announced(ColorCardsSnapshot base, long seq, int count) {
        return new ColorCardsSnapshot(DIM, POS, TABLE_ID, base.roundId(),
                List.of(new ColorCardsSnapshot.SeatEntry(0, HOST, "host", count)),
                base.table(), base.personal(), Optional.empty(), seq, Optional.of(HOST));
    }

    @Test
    public void handingOverRevokesOldPrivateSnapshotAndActionForBothReplacementPaths() {
        for (boolean offline : new boolean[]{false, true}) {
            var session = startScripted();
            var before = ColorCardsSync.project(DIM, POS, session, HOST);
            var personal = before.personal().orElseThrow();
            var token = personal.decision().orElseThrow().token();
            ClientColorCards.replace(Optional.of(before), Panel.OPEN);
            if (offline) {
                assertTrue(session.updatePresence(HOST, Presence.OFFLINE));
                assertFalse(session.takeOverSeat(personal.seat(), WATCHER, "E", false));
            } else {
                assertTrue(session.yieldSeat(HOST));
            }
            assertTrue(session.view(HOST).personal().isEmpty());
            assertTrue(session.view(WATCHER).personal().isEmpty());
            assertTrue(session.takeOverSeat(personal.seat(), WATCHER, "E", offline));
            session.markOnline(HOST);
            var old = ColorCardsSync.project(DIM, POS, session, HOST);
            assertFalse(old.sameSyncState(before));
            var packet = encodeAndDecode(new ColorCardsUpdate(Optional.of(old), Panel.KEEP)).update();
            ClientColorCards.replace(packet.snapshot(), packet.panel());
            assertTrue(ClientColorCards.current().orElseThrow().personal().isEmpty());
            var next = ColorCardsSync.project(DIM, POS, session, WATCHER);
            var inherited = encodeAndDecode(new ColorCardsUpdate(Optional.of(next), Panel.OPEN))
                    .update().snapshot().orElseThrow().personal().orElseThrow();
            assertEquals(personal.hand(), inherited.hand());
            var current = inherited.decision().orElseThrow().token();
            assertFalse(session.act(HOST, token, Action.DRAW).accepted());
            assertFalse(session.act(HOST, current, Action.DRAW).accepted());
            assertTrue(session.drainFrame().actions().isEmpty());
            assertTrue(session.act(WATCHER, current, Action.DRAW).accepted());
            assertEquals(List.of(new PublicAction(List.of(new PublicAction.Drew(personal.seat(), 1)))),
                    session.drainFrame().actions());
            assertTrue(ColorCardsSync.project(DIM, POS, session, HOST).personal().isEmpty());
        }
    }

    @Test
    public void perRecipientPacketsIsolatePrivateHandsAndSpectatorPayload() {
        var session = startScripted();
        var hostPacket = encodeAndDecode(new ColorCardsUpdate(
                Optional.of(ColorCardsSync.project(DIM, POS, session, HOST)), Panel.OPEN));
        var guestPacket = encodeAndDecode(new ColorCardsUpdate(
                Optional.of(ColorCardsSync.project(DIM, POS, session, GUEST)), Panel.OPEN));
        var watchPacket = encodeAndDecode(new ColorCardsUpdate(
                Optional.of(ColorCardsSync.project(DIM, POS, session, WATCHER)), Panel.OPEN));

        var hostSnap = hostPacket.update().snapshot().orElseThrow();
        var guestSnap = guestPacket.update().snapshot().orElseThrow();
        var watchSnap = watchPacket.update().snapshot().orElseThrow();

        // 公共信息三方一致，旁观者包不携带任何私牌字节。
        assertEquals(hostSnap.table(), guestSnap.table());
        assertEquals(hostSnap.table(), watchSnap.table());
        assertEquals(hostSnap.seats(), watchSnap.seats());
        assertTrue(watchSnap.personal().isEmpty());
        assertTrue("Spectator payload should be strictly smaller than player payload",
                watchPacket.bytes() < guestPacket.bytes() && guestPacket.bytes() < hostPacket.bytes());

        // 玩家 A 与玩家 B 各自仅收到自己的 7 张牌，完全互斥。
        var hostHand = hostSnap.personal().orElseThrow().hand();
        var guestHand = guestSnap.personal().orElseThrow().hand();
        assertEquals(7, hostHand.size());
        assertEquals(7, guestHand.size());
        assertTrue(hostHand.stream().noneMatch(guestHand::contains));
        assertTrue(hostSnap.personal().orElseThrow().decision().isPresent());
        assertTrue(guestSnap.personal().orElseThrow().decision().isEmpty());
    }

    @Test
    public void colorChoiceAnnouncementSettlementAndClearRoundTrip() {
        var session = startScripted();
        // 先出万能摸四进入选色，验证选色决策包往返。
        var tok = session.view(HOST).personal().orElseThrow().decision().orElseThrow().token();
        assertTrue(session.play(HOST, tok, List.of("none/wild_draw_four/1")).accepted());
        var colorSnap = encodeAndDecode(new ColorCardsUpdate(
                Optional.of(ColorCardsSync.project(DIM, POS, session, HOST)), Panel.KEEP))
                .update().snapshot().orElseThrow();
        assertEquals(List.of(CardColor.RED, CardColor.YELLOW, CardColor.BLUE, CardColor.GREEN),
                colorSnap.personal().orElseThrow().decision().orElseThrow().colorChoices());
        assertTrue(session.chooseColor(HOST,
                colorSnap.personal().orElseThrow().decision().orElseThrow().token(), CardColor.RED).accepted());

        // GUEST 无反制，仅本人收到接受按钮。对外仍按可反制的 15 秒计时。
        var guest = encodeAndDecode(new ColorCardsUpdate(
                Optional.of(ColorCardsSync.project(DIM, POS, session, GUEST)), Panel.KEEP))
                .update().snapshot().orElseThrow().personal().orElseThrow();
        assertEquals(7, guest.hand().size());
        var accept = guest.decision().orElseThrow();
        assertTrue(accept.automatic());
        assertEquals(Set.of(Action.ACCEPT_PENALTY), accept.actions());
        assertFalse(ColorCardsSync.dispatchAction(session, HOST,
                ColorCardsActionRequest.simple(TABLE_ID, accept.token(), Action.ACCEPT_PENALTY)));
        var watched = encodeAndDecode(new ColorCardsUpdate(
                Optional.of(ColorCardsSync.project(DIM, POS, session, WATCHER)), Panel.KEEP))
                .update().snapshot().orElseThrow();
        assertTrue(watched.table().orElseThrow().timer().hasDecision());
        assertEquals(15_000, watched.table().orElseThrow().remainingMillis());
        assertTrue(watched.personal().isEmpty());
        assertTrue(session.view(HOST).personal().orElseThrow().decision().isEmpty());
        now += 2_999;
        assertFalse(session.tick());
        assertEquals(7, session.view(GUEST).personal().orElseThrow().hand().size());
        var beforeDraw = session.drainFrame().actions();
        assertEquals(2, beforeDraw.size());
        assertEquals(List.of(new CardEffect.ColorChosen(tok.seat(), CardColor.RED),
                new CardEffect.PenaltySent(tok.seat(), guest.seat(), CardKind.WILD_DRAW_FOUR, 4)),
                beforeDraw.get(1).events());
        now++;
        assertTrue(session.tick());
        var paid = encodeAndDecode(new ColorCardsUpdate(
                Optional.of(ColorCardsSync.project(DIM, POS, session, GUEST)), Panel.KEEP))
                .update().snapshot().orElseThrow();
        assertEquals(11, paid.personal().orElseThrow().hand().size());
        assertTrue(paid.personal().orElseThrow().decision().isEmpty());
        assertFalse(paid.table().orElseThrow().timer().hasDecision());
        assertFalse(ColorCardsSync.dispatchAction(session, GUEST,
                ColorCardsActionRequest.simple(TABLE_ID, accept.token(), Action.ACCEPT_PENALTY)));
        now += 1_999;
        assertFalse(session.tick());
        now++;
        assertTrue(session.tick());
        assertEquals(30000, session.view(HOST).table().orElseThrow().remainingMillis());
        assertTrue(session.play(HOST,
                session.view(HOST).personal().orElseThrow().decision().orElseThrow().token(),
                List.of("red/0/1", "red/1/1", "red/2/1", "red/3/1", "red/4/1")).announceOne());
        var announceSnap = encodeAndDecode(new ColorCardsUpdate(
                Optional.of(ColorCardsSync.project(DIM, POS, session, WATCHER)), Panel.KEEP))
                .update().snapshot().orElseThrow();
        assertEquals(1L, announceSnap.announceSeq());
        assertEquals(Optional.of(HOST), announceSnap.announcedPlayer());

        // GUEST 打一张红 8，HOST 打最后一张红 5 终局结算，验证结算包不含 table/personal。
        assertTrue(session.play(GUEST,
                session.view(GUEST).personal().orElseThrow().decision().orElseThrow().token(),
                List.of("red/8/1")).accepted());
        assertTrue(session.play(HOST,
                session.view(HOST).personal().orElseThrow().decision().orElseThrow().token(),
                List.of("red/5/1")).accepted());
        var settledSnap = encodeAndDecode(new ColorCardsUpdate(
                Optional.of(ColorCardsSync.project(DIM, POS, session, HOST)), Panel.KEEP))
                .update().snapshot().orElseThrow();
        assertTrue(settledSnap.table().isEmpty());
        assertTrue(settledSnap.personal().isEmpty());
        assertTrue(settledSnap.settlement().isPresent());
        var actions = session.drainFrame().actions();
        assertEquals(4, actions.size());
        // 自动接受与罚摸在等待到期后一起公开，后续三次出牌各占一个动作。
        assertEquals(List.of(new CardEffect.PenaltyAccepted(guest.seat(), 4),
                new PublicAction.Drew(guest.seat(), 4)), actions.get(0).events());
        var last = actions.get(actions.size() - 1).events();
        assertTrue(last.get(last.size() - 1) instanceof PublicAction.RoundEnded);

        // 空更新清除包往返。
        var clear = encodeAndDecode(new ColorCardsUpdate(Optional.empty(), Panel.CLOSE)).update();
        assertTrue(clear.snapshot().isEmpty());
        assertEquals(Panel.CLOSE, clear.panel());

        // 空席（主动让座）与 ManageCaps 编解码往返：无 NPE，旁观者收到可接手空席列表且仍零私牌。
        var yieldSession = startScripted();
        assertTrue(yieldSession.yieldSeat(GUEST));
        var specSnap = ColorCardsSync.project(DIM, POS, yieldSession, WATCHER);
        var specDecoded = encodeAndDecode(new ColorCardsUpdate(Optional.of(specSnap), Panel.OPEN))
                .update().snapshot().orElseThrow();
        assertTrue(specDecoded.personal().isEmpty());
        assertEquals(ColorCardsSnapshot.SeatStatus.VACANT, specDecoded.seats().get(1).status());
        assertTrue(specDecoded.seats().get(1).playerId().isEmpty());
        assertEquals(List.of(specDecoded.seats().get(1).seat()), specDecoded.manage().takeoverSeats());
    }

    @Test
    public void actionRequestRoundTripAndRejectsOversizedSelection() {
        var session = startScripted();
        var tok = session.view(HOST).personal().orElseThrow().decision().orElseThrow().token();
        for (var req : List.of(
                ColorCardsActionRequest.play(TABLE_ID, tok, List.of("red/0/1", "red/1/1", "red/2/1")),
                ColorCardsActionRequest.chooseColor(TABLE_ID, tok, CardColor.GREEN),
                ColorCardsActionRequest.simple(TABLE_ID, tok, Action.DRAW),
                ColorCardsActionRequest.simple(TABLE_ID, tok, Action.PASS_EMPTY),
                ColorCardsActionRequest.simple(TABLE_ID, tok, Action.ACCEPT_LIGHTNING))) {
            var buf = new FriendlyByteBuf(Unpooled.buffer());
            try {
                req.encode(buf);
                assertEquals(req, ColorCardsActionRequest.decode(buf));
                assertEquals(0, buf.readableBytes());
            } finally {
                buf.release();
            }
        }

        // 构造恶意超过 5 张的选牌请求，解码时必须拒绝。
        var malicious = new FriendlyByteBuf(Unpooled.buffer());
        try {
            malicious.writeUUID(TABLE_ID);
            malicious.writeUUID(tok.roundId());
            malicious.writeVarLong(tok.number());
            malicious.writeVarInt(tok.seat());
            malicious.writeEnum(Action.PLAY);
            malicious.writeVarInt(6);
            assertThrows(IllegalArgumentException.class, () -> ColorCardsActionRequest.decode(malicious));
        } finally {
            malicious.release();
        }

        // 全部管理请求类型编解码往返（恢复、让座、清空、替补）。
        var view = ColorCardsSync.project(DIM, POS, session, HOST);
        for (var kind : ColorCardsManageRequest.Kind.values()) {
            var req = ColorCardsManageRequest.from(view, kind, kind == ColorCardsManageRequest.Kind.TAKE_OVER ? 1 : -1);
            var manageBuf = new FriendlyByteBuf(Unpooled.buffer());
            try {
                req.encode(manageBuf);
                assertEquals(req, ColorCardsManageRequest.decode(manageBuf));
                assertEquals(0, manageBuf.readableBytes());
            } finally {
                manageBuf.release();
            }
        }
    }

    @Test
    public void leavingSpectatorIgnoresInFlightSettlementButAllowsExplicitReentryAndSwitch() {
        var first = ColorCardsSync.project(DIM, POS, startScripted(), WATCHER);
        var settlement = new ColorCardsSnapshot(DIM, POS, first.tableId(), first.roundId(), first.seats(),
                Optional.empty(), Optional.empty(),
                Optional.of(new dev.gameplat.engine.games.colorcards.view.Settlement(first.roundId(), List.of())),
                0, Optional.empty());
        receive(1, first, Panel.OPEN);
        ClientColorCards.exitSpectating();
        receive(2, first, Panel.KEEP);
        receive(4, settlement, Panel.KEEP);
        receive(3, first, Panel.OPEN);
        assertTrue(ClientColorCards.current().isEmpty());
        assertFalse(ClientColorCards.expanded());
        receive(5, first, Panel.OPEN);
        assertTrue(ClientColorCards.expanded());
        var second = new ColorCardsSnapshot(DIM, POS.east(5), new UUID(20, 2), first.roundId(), first.seats(),
                first.table(), Optional.empty(), Optional.empty(), 0, Optional.empty());
        receive(7, second, Panel.OPEN);
        receive(6, settlement, Panel.KEEP);
        assertEquals(Optional.of(second), ClientColorCards.current());
        ClientColorCards.unload(DIM);
        assertTrue(ClientColorCards.current().isEmpty());
        assertFalse(ClientColorCards.expanded());
        ClientColorCards.disconnect();
        receive(1, first, Panel.OPEN);
        assertTrue(ClientColorCards.expanded());
        receive(2, null, Panel.CLOSE);
        assertTrue(ClientColorCards.current().isEmpty());
    }

    private static void receive(long sequence, ColorCardsSnapshot view, Panel panel) {
        ClientColorCards.receive(new CardDelivery(sequence, 0, CardDelivery.Result.UPDATE,
                new ColorCardsUpdate(Optional.ofNullable(view), panel)), sequence);
    }

    @Test
    public void clientCacheAndSecondLevelSyncThrottleBehaveCorrectly() {
        var session = startScripted();
        var snap1 = ColorCardsSync.project(DIM, POS, session, HOST);
        now += 400L; // 30000ms -> 29600ms，向上取整均为 30 秒，不重复发包。
        var snap2 = ColorCardsSync.project(DIM, POS, session, HOST);
        assertTrue(snap2.sameSyncState(snap1));
        now += 650L; // 28950ms，跨至 29 秒，需要同步。
        var snap3 = ColorCardsSync.project(DIM, POS, session, HOST);
        assertFalse(snap3.sameSyncState(snap1));

        // 在座者切换前台不丢订阅，收到新私人快照即可恢复。
        ClientColorCards.replace(Optional.of(snap1), Panel.OPEN);
        assertTrue(ClientColorCards.expanded());
        assertTrue(ClientColorCards.hasActiveMatch());
        ClientColorCards.replace(Optional.of(snap1), Panel.CLOSE);
        assertFalse(ClientColorCards.expanded());
        ClientColorCards.replace(Optional.of(snap3), Panel.KEEP);
        assertTrue(ClientColorCards.expanded());
        ClientColorCards.replace(Optional.of(snap3), Panel.OPEN);
        assertTrue(ClientColorCards.expanded());

        // 模拟结算关闭：各自关闭后同局结算不再重开，但新局开始自动清除旧关闭标记。
        var settled = new ColorCardsSnapshot(DIM, POS, TABLE_ID, snap1.roundId(), snap1.seats(),
                Optional.empty(), Optional.empty(),
                Optional.of(new dev.gameplat.engine.games.colorcards.view.Settlement(snap1.roundId(), List.of())),
                0L, Optional.empty());
        ClientColorCards.replace(Optional.of(settled), Panel.KEEP);
        assertTrue(ClientColorCards.hasVisibleSettlement());
        ClientColorCards.dismissSettlement();
        assertEquals(Optional.of(settled), ClientColorCards.current());
        assertFalse(ClientColorCards.hasActiveMatch());
        assertFalse(ClientColorCards.hasVisibleSettlement());
        assertFalse(ClientColorCards.expanded());
        ClientColorCards.replace(Optional.of(settled), Panel.KEEP);
        assertFalse(ClientColorCards.hasVisibleSettlement());

        // 离座收到空包，再查桌或重新入座收到 OPEN，旧结算仍保持关闭。
        ClientColorCards.replace(Optional.empty(), Panel.CLOSE);
        ClientColorCards.replace(Optional.of(settled), Panel.OPEN);
        assertFalse(ClientColorCards.expanded());
        assertFalse(ClientColorCards.hasVisibleSettlement());

        var nextRound = startScripted();
        var nextSnap = ColorCardsSync.project(DIM, POS, nextRound, HOST);
        ClientColorCards.replace(Optional.of(nextSnap), Panel.OPEN);
        assertTrue(ClientColorCards.expanded());
        assertTrue(ClientColorCards.hasActiveMatch());

        ClientColorCards.replace(Optional.empty(), Panel.CLOSE);
        assertTrue(ClientColorCards.current().isEmpty());
        assertFalse(ClientColorCards.expanded());

        // 旁观退出后若恰好有在途 KEEP 同步包到达，不能重新展开，直到服务端发来空清除包。
        var specSnap = ColorCardsSync.project(DIM, POS, nextRound, WATCHER);
        assertTrue(specSnap.personal().isEmpty());
        ClientColorCards.replace(Optional.of(specSnap), Panel.OPEN);
        assertTrue(ClientColorCards.expanded());
        ClientColorCards.replace(Optional.empty(), Panel.CLOSE);
        assertFalse(ClientColorCards.expanded());
        ClientColorCards.replace(Optional.of(specSnap), Panel.KEEP);
        assertFalse(ClientColorCards.expanded());
        ClientColorCards.replace(Optional.empty(), Panel.CLOSE);
        assertTrue(ClientColorCards.current().isEmpty());
    }

    @Test
    @SuppressWarnings("deprecation")
    public void actionEnumOrdinalsStayStableAndDeprecatedKeepOrStaleTokensAreRejected() {
        // 核对网络编码依赖的动作枚举序号未因废弃 KEEP 而错位。
        assertEquals(0, Action.PLAY.ordinal());
        assertEquals(1, Action.DRAW.ordinal());
        assertEquals(2, Action.KEEP.ordinal());
        assertEquals(3, Action.PASS_BONUS.ordinal());
        assertEquals(4, Action.CHOOSE_COLOR.ordinal());
        assertEquals(5, Action.ACCEPT_LIGHTNING.ordinal());
        assertEquals(6, Action.ACCEPT_PENALTY.ordinal());
        assertEquals(7, Action.PASS_EMPTY.ordinal());

        // 构造 GUEST 无红牌/无 7 的局面：HOST 主动摸牌后，GUEST 自动摸一张并回到 HOST（新令牌号）。
        var room = new GameRoom(ColorCards.GAME, 4);
        room.join(HOST, 0);
        room.join(GUEST, 2);
        var ids = new ArrayList<>(List.of(
                "red/0/1", "blue/0/1",
                "red/1/1", "blue/1/1",
                "red/2/1", "blue/2/1",
                "red/3/1", "blue/3/1",
                "red/4/1", "green/0/1",
                "red/5/1", "green/1/1",
                "red/6/1", "green/2/1",
                "red/7/1",
                "red/8/1", "green/3/1"));
        for (Card card : StandardDeck.cards()) {
            if (!ids.contains(card.id())) ids.add(card.id());
        }
        var seats = room.members().stream().map(GameRoom.Member::seatId).toList();
        var session = SessionFixture.start(TABLE_ID, room.members(),
                Map.of(HOST, "Alice", GUEST, "Bob"),
                RoundRandom.scripted(42L, seats, ids, seats.get(0), List.of()), () -> now, room::resetReadiness);
        now += 2_000L;
        assertTrue(session.tick());

        var oldTok = session.view(HOST).personal().orElseThrow().decision().orElseThrow().token();
        assertThrows(IllegalArgumentException.class,
                () -> ColorCardsActionRequest.simple(TABLE_ID, oldTok, Action.KEEP));

        // 模拟网络上仍收到旧版 KEEP 动作包：解码不崩，服务端分发直接拒绝且不改变牌局状态。
        var legacyBuf = new FriendlyByteBuf(Unpooled.buffer());
        ColorCardsActionRequest decodedKeep;
        try {
            new ColorCardsActionRequest(TABLE_ID, oldTok.roundId(), oldTok.number(), oldTok.seat(),
                    Action.KEEP, List.of(), Optional.empty()).encode(legacyBuf);
            decodedKeep = ColorCardsActionRequest.decode(legacyBuf);
        } finally {
            legacyBuf.release();
        }
        assertFalse(ColorCardsSync.dispatchAction(session, HOST, decodedKeep));
        assertEquals(7, session.view(HOST).personal().orElseThrow().hand().size());
        assertEquals(oldTok, session.view(HOST).personal().orElseThrow().decision().orElseThrow().token());

        // HOST 主动摸牌后立即换到 GUEST，等满 3 秒才自动摸 1 张并回到 HOST。
        var snapBefore = ColorCardsSync.project(DIM, POS, session, HOST);
        ClientColorCards.replace(Optional.of(snapBefore), Panel.OPEN);
        assertTrue(ColorCardsSync.dispatchAction(session, HOST,
                ColorCardsActionRequest.simple(TABLE_ID, oldTok, Action.DRAW)));

        assertFalse(ColorCardsSync.dispatchAction(session, HOST,
                ColorCardsActionRequest.simple(TABLE_ID, oldTok, Action.DRAW)));
        var guest = session.view(GUEST).personal().orElseThrow();
        assertEquals(7, guest.hand().size());
        assertTrue(guest.decision().orElseThrow().automatic());
        assertEquals(Set.of(Action.DRAW), guest.decision().orElseThrow().actions());
        now += 2_999;
        assertFalse(session.tick());
        now++;
        assertTrue(session.tick());
        var snapAfter = ColorCardsSync.project(DIM, POS, session, HOST);
        var nextDec = snapAfter.personal().orElseThrow().decision().orElseThrow();
        assertFalse(nextDec.actions().contains(Action.KEEP));
        assertTrue(nextDec.token().number() > oldTok.number());
        assertEquals(8, snapAfter.personal().orElseThrow().hand().size());
        assertEquals(8, snapAfter.seats().get(1).remaining());
        assertFalse("Stale DRAW token must be rejected after turn cycles back",
                ColorCardsSync.dispatchAction(session, HOST,
                        ColorCardsActionRequest.simple(TABLE_ID, oldTok, Action.DRAW)));
        assertFalse("Stale PLAY token must be rejected after turn cycles back",
                ColorCardsSync.dispatchAction(session, HOST,
                        ColorCardsActionRequest.play(TABLE_ID, oldTok, List.of("red/0/1"))));

        // 新决策自动可用，不必右键桌子再发 OPEN。
        ClientColorCards.replace(Optional.of(snapAfter), Panel.KEEP);
        assertTrue(ClientColorCards.expanded());
    }

    private ColorCardsSession startScripted() {
        var room = new GameRoom(ColorCards.GAME, 4);
        room.join(HOST, 0);
        room.join(GUEST, 2);
        var ids = new ArrayList<>(List.of(
                "none/wild_draw_four/1", "red/8/1",
                "red/0/1", "red/9/1",
                "red/1/1", "blue/0/1",
                "red/2/1", "blue/1/1",
                "red/3/1", "blue/2/1",
                "red/4/1", "blue/3/1",
                "red/5/1", "blue/4/1",
                "red/7/1"));
        for (Card card : StandardDeck.cards()) {
            if (!ids.contains(card.id())) ids.add(card.id());
        }
        var seats = room.members().stream().map(GameRoom.Member::seatId).toList();
        var random = RoundRandom.scripted(42L, seats, ids, seats.get(0), List.of());
        var session = SessionFixture.start(TABLE_ID, room.members(),
                Map.of(HOST, "Alice", GUEST, "Bob"), random, () -> now, room::resetReadiness);
        now += 2_000L;
        assertTrue(session.tick());
        return session;
    }

    private record Encoded(ColorCardsUpdate update, int bytes) {}

    private static Encoded encodeAndDecode(ColorCardsUpdate sent) {
        var buf = new FriendlyByteBuf(Unpooled.buffer());
        try {
            sent.encode(buf);
            int size = buf.readableBytes();
            var decoded = ColorCardsUpdate.decode(buf);
            assertEquals(sent, decoded);
            assertEquals(0, buf.readableBytes());
            return new Encoded(decoded, size);
        } finally {
            buf.release();
        }
    }
}
