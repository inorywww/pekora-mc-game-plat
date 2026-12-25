package dev.gameplat.common.game.colorcards.sync;

import dev.gameplat.common.client.colorcards.tabletop.playback.TabletopPlayback;
import dev.gameplat.common.client.colorcards.tabletop.scene.TabletopScene.LightningPhase;
import dev.gameplat.common.client.colorcards.tabletop.scene.TabletopScene.PenaltyPhase;
import dev.gameplat.common.client.colorcards.tabletop.scene.TabletopScene.StrikeOutcome;
import dev.gameplat.common.game.colorcards.network.update.TabletopUpdate;
import dev.gameplat.common.game.colorcards.session.ColorCardsSession;
import dev.gameplat.common.game.colorcards.session.SessionFixture;
import dev.gameplat.engine.games.colorcards.RoundRandom;
import dev.gameplat.engine.games.colorcards.card.CardKind;
import dev.gameplat.engine.games.colorcards.card.StandardDeck;
import dev.gameplat.engine.games.colorcards.event.CardEffect.ShieldUse;
import dev.gameplat.engine.room.GameRoom.Member;
import io.netty.buffer.Unpooled;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import org.junit.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static dev.gameplat.engine.games.colorcards.card.CardColor.*;
import static org.junit.Assert.*;

/**
 * 5.2.32 四席特殊效果综合端到端回归：
 * 经真实服务端会话与线协议分发，串联验证四席 +2/+4 叠加、万能选色扩色、防御反转反弹、
 * 防御跳过绕行、护盾普通防御沿用底色、闪电传递/未中升级/命中双色环/护盾击盾不盖顶、
 * 及原桌重开清除旧局效果。
 */
public class FourSeatSpecialEffectsTest {
    private static final ResourceLocation WORLD = ResourceLocation.tryParse("minecraft:overworld");
    private static final BlockPos POS = BlockPos.ZERO;
    private static final UUID TABLE = new UUID(52, 32);
    private static final UUID A = new UUID(32, 1);
    private static final UUID B = new UUID(32, 2);
    private static final UUID C = new UUID(32, 3);
    private static final UUID D = new UUID(32, 4);
    private long now = 1_000L;

    @Test
    public void fourSeatsChainPenaltyReverseSkipWildShieldLightningAndRestartCleanly() {
        List<String> handA = List.of("red/draw_two/1", "none/shield/2", "none/lightning/1", "red/1/1", "red/2/1", "red/3/1", "red/4/1");
        List<String> handB = List.of("none/wild_draw_four/1", "green/skip/1", "green/1/1", "green/2/1", "green/3/1", "green/4/1", "green/5/1");
        List<String> handC = List.of("green/reverse/1", "none/shield/1", "blue/1/1", "blue/2/1", "blue/3/1", "blue/4/1", "blue/5/1");
        List<String> handD = List.of("green/6/1", "green/7/1", "yellow/1/1", "yellow/2/1", "yellow/3/1", "yellow/4/1", "yellow/5/1");

        var ids = new ArrayList<String>();
        for (int i = 0; i < 7; i++) {
            ids.add(handA.get(i));
            ids.add(handB.get(i));
            ids.add(handC.get(i));
            ids.add(handD.get(i));
        }
        ids.add("red/9/1");
        for (var card : StandardDeck.cards()) if (!ids.contains(card.id())) ids.add(card.id());

        var members = List.of(new Member(A, 0, 10), new Member(B, 1, 20), new Member(C, 2, 30), new Member(D, 3, 40));
        var names = Map.of(A, "A", B, "B", C, "C", D, "D");
        // 闪电依次在 D 判定未中（BLUE != GREEN -> 威力 3）、在 C 判定命中（GREEN == GREEN）
        var random = RoundRandom.scripted(5232L, List.of(10, 20, 30, 40), ids, 10, List.of(BLUE, GREEN));
        var session = SessionFixture.start(TABLE, members, names, random, () -> now, () -> {});

        var tracker = new TabletopTracker();
        var playback = new TabletopPlayback();
        long t = 0L;

        // 1) 开局发牌并结束准备期。
        t = dispatch(session, tracker, playback, t);
        now += 5_000L;
        session.tick();
        t = dispatch(session, tracker, playback, t);

        // 2) A(椅0) 打红 +2 -> 传给 B(椅1)。
        play(session, A, "red/draw_two/1");
        var p1 = receiveNext(session, tracker, playback, t);
        assertEquals(PenaltyPhase.SEND, playback.scene(t + 450).penaltyEffect().orElseThrow().phase());
        assertEquals(2, playback.scene(t + 450).penaltyEffect().orElseThrow().amount());
        assertEquals(1, playback.scene(t + 450).penaltyEffect().orElseThrow().targetChair());
        t += 1_000L;

        // 3) B(椅1) 叠万能 +4 并选绿色 -> 先 400ms 绿色扩色，再合并 +6 传给 C(椅2)。
        play(session, B, "none/wild_draw_four/1");
        receiveNext(session, tracker, playback, t);
        assertTrue(playback.scene(t + 350).piles().awaitingColor());
        t += 500L;
        var bColorTok = session.view(B).personal().orElseThrow().decision().orElseThrow().token();
        assertTrue(session.chooseColor(B, bColorTok, GREEN).accepted());
        receiveNext(session, tracker, playback, t);
        assertEquals(GREEN, playback.scene(t + 200).colorSpread().orElseThrow().color());
        var sent6 = playback.scene(t + 600).penaltyEffect().orElseThrow();
        assertEquals(6, sent6.amount());
        assertTrue(sent6.stacked());
        assertEquals(2, sent6.targetChair());
        t += 1_000L;

        // 4) C(椅2) 打绿反转防御 -> 方向改为逆时针，+6 沿原路反弹回 B(椅1)。
        play(session, C, "green/reverse/1");
        receiveNext(session, tracker, playback, t);
        var rev = playback.scene(t + 500).reverseEffect().orElseThrow();
        assertTrue(rev.defense());
        assertFalse(rev.clockwise());
        assertEquals(1, rev.targetChair());
        var bounce = playback.scene(t + 950).penaltyEffect().orElseThrow();
        assertEquals(6, bounce.amount());
        assertEquals(1, bounce.targetChair());
        t += 1_500L;

        // 5) B(椅1) 打绿跳过防御 -> 跳过符号亮起，+6 绕过 B 沿逆时针传给 A(椅0)。
        play(session, B, "green/skip/1");
        receiveNext(session, tracker, playback, t);
        var skip = playback.scene(t + 550).skipEffect().orElseThrow();
        assertTrue(skip.bypass());
        assertEquals(1, skip.sourceChair());
        assertEquals(0, skip.targetChair());
        t += 1_200L;

        // 6) A(椅0) 打护盾普通防御 -> 600ms 蓝白弧面，顶牌为护盾且沿用底色 GREEN，惩罚清零。
        play(session, A, "none/shield/2");
        receiveNext(session, tracker, playback, t);
        var ordShield = playback.scene(t + 550);
        assertEquals(ShieldUse.ORDINARY, ordShield.shieldEffect().orElseThrow().use());
        assertEquals(CardKind.SHIELD, ordShield.piles().kind());
        assertEquals(GREEN, ordShield.piles().faceColor());
        t += 1_200L;

        // 7) 逆时针轮到 D(椅3) 出绿 6 -> 轮到 C(椅2) 跳过/出牌略，先由 D 出绿 6、C 出护盾前让 A 施放闪电：
        // 当前逆时针顺序：A(0) -> D(3) -> C(2) -> B(1) -> A(0)。
        now += session.tabletop().turn().orElseThrow().transitionMillis();
        assertTrue(session.tick());
        play(session, D, "green/6/1");
        t = dispatch(session, tracker, playback, t + 1_000L);
        play(session, C, "blue/1/1"); // C 无绿数字，检查实际合法牌：用护盾前先摸牌或让 B 推进
        // 核实：若 C 无绿牌则自动摸牌跳过 C，直接到 B(椅1) 打绿 1 -> 回到 A(椅0)！
        // 上一行 blue/1/1 不会被接受；按真实合法窗口推进到 A。
        for (int step = 0; session.view(A).personal().flatMap(p -> p.decision()).isEmpty(); step++) {
            assertTrue("No progress towards seat A", step < 32);
            if (!session.view(null).table().orElseThrow().timer().hasDecision()) {
                now += 3000;
                assertTrue(session.tick());
                t = dispatch(session, tracker, playback, t + 3000);
                continue;
            }
            for (UUID u : List.of(D, C, B)) {
                var dec = session.view(u).personal().flatMap(p -> p.decision());
                if (dec.isPresent()) {
                    var d = dec.get();
                    var chosen = d.playable().stream()
                            .filter(card -> !card.id().equals("none/shield/1"))
                            .findFirst();
                    if (chosen.isPresent()) {
                        assertTrue(session.play(u, d.token(), List.of(chosen.get().id())).accepted());
                    } else {
                        assertTrue(session.act(u, d.token(), dev.gameplat.engine.games.colorcards.view.ColorCardsView.Action.DRAW).accepted());
                    }
                    t = dispatch(session, tracker, playback, t + 1_000L);
                    break;
                }
            }
        }

        // 8) A(椅0) 施放闪电 -> 逆时针传给 D(椅3) 判定未中升至威力 3 -> D 出绿 7 传给 C(椅2) 判定命中 -> C 打护盾击盾不盖顶！
        play(session, A, "none/lightning/1");
        receiveNext(session, tracker, playback, t);
        var passToD = playback.scene(t + 500).lightning().orElseThrow();
        assertEquals(LightningPhase.PASSING, passToD.phase());
        assertEquals(0, passToD.chair());
        assertEquals(3, passToD.targetChair());
        assertFalse(passToD.clockwise());
        assertEquals(2, passToD.power());
        var checkD = playback.scene(t + 950);
        assertFalse(checkD.lightningCheck().orElseThrow().hit());
        assertEquals(3, checkD.lightning().orElseThrow().power());
        t += 1_500L;

        // D 出绿 7 -> 雷球以威力 3 传给 C(椅2) 并命中双色判定环（GREEN == GREEN）。
        now += session.tabletop().turn().orElseThrow().transitionMillis();
        assertTrue(session.tick());
        play(session, D, "green/7/1");
        receiveNext(session, tracker, playback, t);
        var checkC = playback.scene(t + 950);
        assertTrue("C 席应触发闪电命中双色判定环", checkC.lightningCheck().orElseThrow().hit());
        assertEquals(2, checkC.lightningCheck().orElseThrow().chair());
        t += 1_500L;

        // C 用护盾挡闪电 -> 600ms 击盾电弧 + 蓝白盾面，顶牌严格保持绿 7 不被护盾盖顶！
        play(session, C, "none/shield/1");
        receiveNext(session, tracker, playback, t);
        var blockScene = playback.scene(t + 550);
        assertEquals(ShieldUse.LIGHTNING, blockScene.shieldEffect().orElseThrow().use());
        assertEquals(StrikeOutcome.SHIELD_BLOCKED, blockScene.lightningStrike().orElseThrow().outcome());
        assertEquals("挡闪电不得盖掉原顶牌绿 7", CardKind.NUMBER, blockScene.piles().kind());
        assertEquals(7, blockScene.piles().number());
        assertEquals(GREEN, blockScene.piles().faceColor());

        // 9) 原桌重开新局（不同 roundId，newDeal=true）：旧局全部残留效果彻底清除并进入新发牌。
        var restarted = ColorCardsSession.start(TABLE, members, names, 99999L, () -> {}, () -> {});
        new TabletopDispatch(WORLD, POS, restarted).observe(tracker);
        var packets = flushWire(tracker);
        var freshPkt = packets.get(packets.size() - 1);
        assertTrue(freshPkt.opening());
        playback.receive(freshPkt.tabletop().orElseThrow(), freshPkt.actions(), t + 2_000L, true);
        var fresh = playback.scene(t + 2_050L);
        assertTrue(fresh.lightning().isEmpty());
        assertTrue(fresh.shieldEffect().isEmpty());
        assertTrue(fresh.penaltyEffect().isEmpty());
        assertEquals(0, fresh.piles().discardSize());
        assertFalse("原桌重开应启动新一轮发牌", fresh.flights().isEmpty());
    }

    private static void play(ColorCardsSession session, UUID actor, String cardId) {
        var personal = session.view(actor).personal();
        if (personal.isEmpty() || personal.get().decision().isEmpty()) return;
        var tok = personal.get().decision().get().token();
        session.play(actor, tok, List.of(cardId));
    }

    private static TabletopUpdate receiveNext(ColorCardsSession session, TabletopTracker tracker,
                                              TabletopPlayback playback, long nowMillis) {
        new TabletopDispatch(WORLD, POS, session).observe(tracker);
        var packets = flushWire(tracker);
        assertFalse(packets.isEmpty());
        var last = packets.get(packets.size() - 1);
        playback.receive(last.tabletop().orElseThrow(), last.actions(), nowMillis, last.opening());
        return last;
    }

    private static long dispatch(ColorCardsSession session, TabletopTracker tracker,
                                 TabletopPlayback playback, long nowMillis) {
        new TabletopDispatch(WORLD, POS, session).observe(tracker);
        for (var pkt : flushWire(tracker)) {
            if (pkt.tabletop().isPresent()) {
                playback.receive(pkt.tabletop().get(), pkt.actions(), nowMillis, pkt.opening());
            }
        }
        return nowMillis + 500L;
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
