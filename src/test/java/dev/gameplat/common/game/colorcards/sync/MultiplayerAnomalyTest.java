package dev.gameplat.common.game.colorcards.sync;

import dev.gameplat.common.client.ClientTabletops;
import dev.gameplat.common.client.colorcards.tabletop.playback.TabletopPlayback;
import dev.gameplat.common.game.colorcards.network.update.TabletopUpdate;
import dev.gameplat.common.game.colorcards.session.ColorCardsSession;
import dev.gameplat.common.game.colorcards.session.SessionFixture;
import dev.gameplat.common.game.colorcards.view.ColorCardsTabletop.Phase;
import dev.gameplat.engine.games.colorcards.Presence;
import dev.gameplat.engine.games.colorcards.RoundRandom;
import dev.gameplat.engine.games.colorcards.card.StandardDeck;
import dev.gameplat.engine.games.colorcards.view.ColorCardsView;
import dev.gameplat.engine.room.GameRoom.Member;
import io.netty.buffer.Unpooled;
import net.minecraft.core.BlockPos;
import net.minecraft.network.Connection;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import org.junit.After;
import org.junit.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.junit.Assert.*;

/**
 * 5.2.31 多人异常全链路收包回归：
 * 覆盖路过与主动旁观、迟加入、让座/断线接替、跨桌隔离、离开 8 格范围及暂停重载，
 * 直接检验经过 FriendlyByteBuf 线协议编解码的实际收包、私牌隔离与旧动画清理。
 */
public class MultiplayerAnomalyTest {
    private static final ResourceLocation WORLD = ResourceLocation.tryParse("minecraft:overworld");
    private static final BlockPos TABLE1_POS = new BlockPos(7, 217, 7);
    private static final BlockPos TABLE2_POS = new BlockPos(30, 217, 7);
    private static final UUID TABLE1 = new UUID(52, 311);
    private static final UUID TABLE2 = new UUID(52, 312);
    private static final UUID A = new UUID(31, 1);
    private static final UUID B = new UUID(31, 2);
    private static final UUID C = new UUID(31, 3);
    private long now = 1_000L;

    @After
    public void cleanup() {
        ClientTabletops.disconnect();
    }

    @Test
    public void passerbySpectatorLateJoinLeaveRangeAndCrossTableIsolatePrivatesAndOldAnimations() {
        var session1 = startScripted(TABLE1, "red/5/1", "red/6/1");
        var session2 = startScripted(TABLE2, "green/3/1", "green/4/1");
        // 先走过准备期并在桌 1 推进一次出牌。
        now += 5_000L;
        session1.tick();
        session2.tick();
        var trackerA = new TabletopTracker();
        var dispatch1 = new TabletopDispatch(WORLD, TABLE1_POS, session1);
        dispatch1.observe(trackerA);
        flushWire(trackerA); // 消费首次开局标记与准备期动作

        var aDec = session1.view(A).personal().orElseThrow().decision().orElseThrow();
        assertTrue(session1.play(A, aDec.token(), List.of("red/5/1")).accepted());
        new TabletopDispatch(WORLD, TABLE1_POS, session1).observe(trackerA);
        var aPackets = flushWire(trackerA);
        assertEquals(1, aPackets.size());
        assertFalse("在座玩家 A 收到桌 1 实时出牌动作事件", aPackets.get(0).actions().isEmpty());

        // 1) 迟加入路过者 C 在桌 1 8 格内上线：收包直接对齐当前权威桌面，不重播发牌或历史出牌，且零私牌。
        assertTrue(TabletopTracker.nearby(WORLD, Vec3.atCenterOf(TABLE1_POS).add(4, 0, 0), WORLD, TABLE1_POS));
        assertFalse(TabletopTracker.nearby(WORLD, Vec3.atCenterOf(TABLE1_POS).add(10, 0, 0), WORLD, TABLE1_POS));

        var trackerC = new TabletopTracker();
        var connC = new Connection(PacketFlow.CLIENTBOUND);
        ClientTabletops.connect(connC);
        new TabletopDispatch(WORLD, TABLE1_POS, session1).observe(trackerC);
        var latePackets = flushWire(trackerC);
        assertEquals(1, latePackets.size());
        assertFalse("迟加入不得重播开局发牌", latePackets.get(0).opening());
        assertTrue("迟加入不得重播历史出牌动画", latePackets.get(0).actions().isEmpty());
        assertTrue("路过/主动旁观者 C 不得获得任何私牌", session1.view(C).personal().isEmpty());
        ClientTabletops.receive(connC, WORLD, latePackets.get(0));
        assertTrue(ClientTabletops.at(WORLD, TABLE1_POS).isPresent());
        assertTrue("迟加入首帧无残留播放队列", ClientTabletops.playbackAt(WORLD, TABLE1_POS).isEmpty());

        // 2) C 站在桌 1 旁观看 B 出牌（路过/旁观实时看到公开动画，仍零私牌）。
        var bDec = session1.view(B).personal().orElseThrow().decision().orElseThrow();
        assertTrue(session1.play(B, bDec.token(), List.of("red/6/1")).accepted());
        new TabletopDispatch(WORLD, TABLE1_POS, session1).observe(trackerC);
        var spectatePackets = flushWire(trackerC);
        assertEquals(1, spectatePackets.size());
        assertFalse(spectatePackets.get(0).actions().isEmpty());
        assertTrue("主动旁观期间 C 仍零私牌", session1.view(C).personal().isEmpty());
        ClientTabletops.receive(connC, WORLD, spectatePackets.get(0));
        assertTrue("旁观期间应实时收到出牌播放帧", ClientTabletops.playbackAt(WORLD, TABLE1_POS).isPresent());

        // 3) C 离开桌 1 超过 8 格并跨至桌 2：桌 1 收到移除包清空缓存与旧动画，桌 2 独立同步互不干扰。
        new TabletopDispatch(WORLD, TABLE2_POS, session2).observe(trackerC);
        var movePackets = flushWire(trackerC);
        assertEquals(2, movePackets.size());
        assertTrue("离开桌 1 范围应先下发空快照移除桌 1", movePackets.get(0).tabletop().isEmpty());
        assertEquals(TABLE1, movePackets.get(0).key().tableId());
        assertTrue("进入桌 2 范围下发桌 2 独立快照", movePackets.get(1).tabletop().isPresent());
        assertEquals(TABLE2, movePackets.get(1).key().tableId());
        for (var p : movePackets) ClientTabletops.receive(connC, WORLD, p);
        assertTrue("离开桌 1 后客户端缓存与旧动画已彻底清空", ClientTabletops.at(WORLD, TABLE1_POS).isEmpty());
        assertTrue("桌 2 缓存独立存在且无串桌", ClientTabletops.at(WORLD, TABLE2_POS).isPresent());

        // 4) C 离开期间桌 1 又发生动作，C 返回桌 1 时不重播错过动画，直接对齐最新状态。
        var aDec2 = session1.view(A).personal().orElseThrow().decision().orElseThrow();
        assertTrue(session1.act(A, aDec2.token(), ColorCardsView.Action.DRAW).accepted());
        new TabletopDispatch(WORLD, TABLE1_POS, session1).observe(trackerC);
        var returnPackets = flushWire(trackerC);
        assertEquals(2, returnPackets.size()); // 移除桌 2 + 对齐桌 1
        assertTrue(returnPackets.get(1).actions().isEmpty());
        for (var p : returnPackets) ClientTabletops.receive(connC, WORLD, p);
        assertTrue("返回桌 1 不重播离开期间错过的旧动画", ClientTabletops.playbackAt(WORLD, TABLE1_POS).isEmpty());
        assertEquals(session1.tabletop(), ClientTabletops.at(WORLD, TABLE1_POS).orElseThrow());
    }

    @Test
    public void yieldAndTakeoverRevokesOldOperatorImmediatelyAndFlipsWorldHandVisibility() {
        var session = startScripted(TABLE1, "red/5/1", "red/6/1");
        now += 5_000L;
        session.tick();
        var aDec = session.view(A).personal().orElseThrow().decision().orElseThrow();
        assertTrue(session.play(A, aDec.token(), List.of("red/5/1")).accepted());
        var bOldToken = session.view(B).personal().orElseThrow().decision().orElseThrow().token();
        assertTrue(session.view(B).personal().isPresent());
        assertTrue(session.view(C).personal().isEmpty());

        // B 主动让座后，C 接替席位 3（椅位 2）：B 立即失去私牌与旧令牌效力，C 立即继承手牌并隐藏世界本席牌背。
        assertTrue(session.yieldSeat(B));
        assertTrue("让座后旧操作者 B 立即失去私牌", session.view(B).personal().isEmpty());
        assertTrue("让座后 B 的旧动作请求立即被拒", !session.play(B, bOldToken, List.of("red/6/1")).accepted());
        assertTrue(session.takeOverSeat(3, C, "TableC", false));
        assertTrue("接替后 B 仍零私牌", session.view(B).personal().isEmpty());
        assertTrue("接替后 C 立即获得该席私牌与当前决策", session.view(C).personal().isPresent());

        // 核对世界手牌操作者绑定切换：让座后空席对所有人显示牌背，接替后立即切至新操作者 C。
        var tabletop = session.tabletop();
        var seat3Hand = tabletop.hands().stream().filter(h -> h.seat() == 3).findFirst().orElseThrow();
        assertEquals("接替后世界桌面该席操作者立即切换为 C（C 隐藏本席牌背、B 恢复显示）",
                java.util.Optional.of(C), seat3Hand.operator());
    }

    @Test
    public void pauseAndSaveReloadClearsPendingAnimationsAndPreservesExactState() throws Exception {
        var session = startScripted(TABLE1, "red/5/1", "red/6/1");
        now += 5_000L;
        session.tick();

        var playback = new TabletopPlayback();
        var tracker = new TabletopTracker();
        new TabletopDispatch(WORLD, TABLE1_POS, session).observe(tracker);
        var init = flushWire(tracker).get(0);
        playback.receive(init.tabletop().orElseThrow(), init.actions(), 0);

        var aDec = session.view(A).personal().orElseThrow().decision().orElseThrow();
        assertTrue(session.play(A, aDec.token(), List.of("red/5/1")).accepted());
        new TabletopDispatch(WORLD, TABLE1_POS, session).observe(tracker);
        var playPkt = flushWire(tracker).get(0);
        playback.receive(playPkt.tabletop().orElseThrow(), playPkt.actions(), 100);
        assertTrue("暂停前存在正在播放的出牌帧", playback.sample(200).isPresent());

        // 全员离座触发暂停并存盘，随后模拟停服重启读档重载。
        assertTrue(session.updatePresence(A, Presence.OFFLINE));
        assertTrue(session.updatePresence(B, Presence.OFFLINE));
        assertEquals(Phase.PAUSED, session.tabletop().phase());

        var save = session.exportSave();
        var reloaded = ColorCardsSession.restore(TABLE1, save, Map.of(8, 0, 3, 2),
                Map.of(A, "TableA", B, "TableB"), 0L, null, () -> now, () -> {}, () -> {});
        assertEquals(Phase.PAUSED, reloaded.tabletop().phase());
        assertEquals(session.tabletop().piles(), reloaded.tabletop().piles());

        // 客户端收到暂停重载快照：旧动画立即清空，手牌与顶牌与停服前完全一致，且不重播发牌或旧动作。
        var reloadTracker = new TabletopTracker();
        new TabletopDispatch(WORLD, TABLE1_POS, reloaded).observe(reloadTracker);
        var reloadPkt = flushWire(reloadTracker).get(0);
        assertFalse(reloadPkt.opening());
        assertTrue(reloadPkt.actions().isEmpty());
        playback.receive(reloadPkt.tabletop().orElseThrow(), reloadPkt.actions(), 250);
        assertTrue("暂停重载后旧动画彻底清空", playback.sample(250).isEmpty());
        assertEquals(reloaded.tabletop().piles(), playback.scene(250).piles());
    }

    private ColorCardsSession startScripted(UUID tableId, String cardA, String cardB) {
        var ids = new ArrayList<String>();
        for (int i = 0; i < 7; i++) {
            ids.add(i == 0 ? cardA : "blue/" + i + "/1");
            ids.add(i == 0 ? cardB : "yellow/" + i + "/1");
        }
        ids.add("red/9/1");
        for (var card : StandardDeck.cards()) if (!ids.contains(card.id())) ids.add(card.id());
        var random = RoundRandom.scripted(42, List.of(8, 3), ids, 8, List.of());
        return SessionFixture.start(tableId, List.of(new Member(A, 0, 8), new Member(B, 2, 3)),
                Map.of(A, "TableA", B, "TableB"), random, () -> now, () -> {});
    }

    private static List<TabletopUpdate> flushWire(TabletopTracker tracker) {
        var packets = new ArrayList<TabletopUpdate>();
        tracker.flush(update -> {
            var bytes = new FriendlyByteBuf(Unpooled.buffer());
            try {
                update.encode(bytes);
                packets.add(TabletopUpdate.decode(bytes));
            } finally {
                bytes.release();
            }
        });
        return packets;
    }
}
