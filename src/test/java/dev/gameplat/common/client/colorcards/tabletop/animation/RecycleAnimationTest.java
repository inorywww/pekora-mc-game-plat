package dev.gameplat.common.client.colorcards.tabletop.animation;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.gameplat.common.client.colorcards.tabletop.layout.PileProfile;
import dev.gameplat.common.client.colorcards.tabletop.layout.TabletopLayout;
import dev.gameplat.common.client.colorcards.tabletop.playback.TabletopPlayback;
import dev.gameplat.common.client.colorcards.tabletop.scene.TabletopScene.LightningPhase;
import dev.gameplat.common.game.colorcards.view.ColorCardsTabletop;
import dev.gameplat.common.game.colorcards.view.ColorCardsTabletop.Hand;
import dev.gameplat.common.game.colorcards.view.ColorCardsTabletop.Phase;
import dev.gameplat.common.world.table.TableBlockEntity;
import dev.gameplat.engine.games.colorcards.card.CardColor;
import dev.gameplat.engine.games.colorcards.card.CardKind;
import dev.gameplat.engine.games.colorcards.event.CardEffect.PenaltyAccepted;
import dev.gameplat.engine.games.colorcards.event.LightningEffect.Accepted;
import dev.gameplat.engine.games.colorcards.event.PublicAction;
import dev.gameplat.engine.games.colorcards.event.PublicAction.Drew;
import dev.gameplat.engine.games.colorcards.event.PublicAction.Recycled;
import dev.gameplat.engine.games.colorcards.view.PublicPiles;
import dev.gameplat.engine.games.colorcards.view.PublicTurn;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import org.joml.Vector3f;
import org.junit.Test;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static dev.gameplat.engine.games.colorcards.card.CardColor.*;
import static dev.gameplat.engine.games.colorcards.card.CardKind.*;
import static org.junit.Assert.*;

public class RecycleAnimationTest {
    private static final UUID TABLE_ID = new UUID(52, 29);
    private static final UUID ROUND_ID = new UUID(52, 290);

    @Test
    public void recycleFlipsStackBackToCornerOver400msWithinRenderBoundsAndKeepsVisibleTop() {
        var playback = new TabletopPlayback();
        var before = playing(20, 0, 19, RED, NUMBER, 7, Optional.empty());
        var after = playing(30, 17, 1, RED, NUMBER, 7, Optional.empty());

        playback.receive(before, List.of(), 0);
        playback.receive(after, List.of(new PublicAction(List.of(
                new Recycled(18),
                new Drew(20, 1)))), 0);

        // 0..400ms：精确 400ms 成叠翻回角落，静态弃牌堆立即缩至仅留 1 张可见顶牌，摸牌堆落地前仍为 0。
        assertEquals(400, playback.sample(0).orElseThrow().durationMillis());
        var mid = playback.scene(200);
        var stack = mid.recycleStack().orElseThrow();
        assertEquals(18, stack.count());
        assertEquals(0.5f, stack.progress(), 1e-4f);
        assertEquals("洗牌期间保留桌心可见顶牌", 1, mid.piles().discardSize());
        assertEquals(RED, mid.piles().faceColor());
        assertEquals(NUMBER, mid.piles().kind());
        assertEquals(7, mid.piles().number());
        assertEquals("成叠落地前角落摸牌堆尚未增厚", 0, mid.piles().stockSize());
        assertTrue(mid.flights().isEmpty());

        // 400ms 后成叠落入角落，立即衔接单张摸牌。
        var afterShuffle = playback.scene(450);
        assertTrue(afterShuffle.recycleStack().isEmpty());
        assertEquals(17, afterShuffle.piles().stockSize());
        assertEquals(1, afterShuffle.piles().discardSize());
        assertEquals(1, afterShuffle.flights().size());

        // 校验四向桌子下 CardMotion.recycle 的起终点对齐、翻面与 1.75 格渲染上界。
        float hw = (float) TabletopLayout.CARD_WIDTH / 2f;
        float hh = (float) TabletopLayout.CARD_HEIGHT / 2f;
        float depth = PileProfile.of(18).height();
        for (Direction facing : Direction.Plane.HORIZONTAL) {
            var layout = TabletopLayout.forFacing(facing);
            var motion = CardMotion.recycle(layout, 18);
            Vector3f startPos = samplePoint(motion, 0f, 0f, 0f, depth / 2f);
            Vector3f endPos = samplePoint(motion, 1f, 0f, 0f, depth / 2f);
            assertEquals(layout.discard().anchor().base().x, startPos.x, 1e-3f);
            assertEquals(layout.discard().anchor().base().z, startPos.z, 1e-3f);
            assertEquals(layout.stock().anchor().base().x, endPos.x, 1e-3f);
            assertEquals(layout.stock().anchor().base().z, endPos.z, 1e-3f);
            // 起点牌背朝下（法线 -Y），终点翻回牌背朝上（法线 +Y）。
            assertTrue("起点应处于翻面前倒扣态", sampleNormalY(motion, 0f) < -0.95f);
            assertTrue("终点应翻回牌背朝上落入摸牌堆", sampleNormalY(motion, 1f) > 0.95f);

            var bounds = TableBlockEntity.tabletopBounds(BlockPos.ZERO);
            for (float p : new float[]{0f, 0.25f, 0.5f, 0.75f, 1f}) {
                for (float x : new float[]{-hw, hw}) {
                    for (float y : new float[]{-hh, hh}) {
                        for (float z : new float[]{0f, depth}) {
                            Vector3f corner = samplePoint(motion, p, x, y, z);
                            assertTrue("洗牌整叠顶点必须位于桌心渲染边界内: " + corner,
                                    bounds.contains(corner.x, corner.y, corner.z));
                        }
                    }
                }
            }
        }
    }

    @Test
    public void continuousPenaltyDrawSpansMidwayRecycleWithoutHidingTop() {
        var playback = new TabletopPlayback();
        var before = playing(20, 2, 11, BLUE, DRAW_TWO, -1, Optional.empty());
        var after = playing(30, 6, 1, BLUE, DRAW_TWO, -1, Optional.empty());

        playback.receive(before, List.of(), 0);
        playback.receive(after, List.of(new PublicAction(List.of(
                new PenaltyAccepted(20, 6),
                new Drew(20, 2),
                new Recycled(10),
                new Drew(20, 4)))), 0);

        // 接受占前 600 ms，随后第一批摸牌、回收、第二批摸牌各 400 ms。
        assertTrue(playback.scene(599).flights().isEmpty());
        var firstDraw = playback.scene(700);
        assertTrue(firstDraw.recycleStack().isEmpty());
        assertEquals(6, firstDraw.drawNotice().orElseThrow().count());

        var midRecycle = playback.scene(1_200);
        var stack = midRecycle.recycleStack().orElseThrow();
        assertEquals(10, stack.count());
        assertEquals(0.5f, stack.progress(), 1e-4f);
        assertEquals(1, midRecycle.piles().discardSize());
        assertEquals(DRAW_TWO, midRecycle.piles().kind());
        assertEquals(BLUE, midRecycle.piles().faceColor());
        assertEquals(0, midRecycle.piles().stockSize());

        var secondDraw = playback.scene(1_500);
        assertTrue(secondDraw.recycleStack().isEmpty());
        assertEquals(6, secondDraw.drawNotice().orElseThrow().count());
        assertFalse(secondDraw.flights().isEmpty());
        assertEquals(1, secondDraw.piles().discardSize());
        assertEquals(after.piles(), playback.scene(1_800).piles());
    }

    @Test
    public void recyclePreservesActiveLightningOnFieldAndHandlesExpiredBoltRecycle() {
        // 场景 A：场上闪电仍在激活持有中，洗牌回收弃牌堆其余牌时，雷球稳悬于持有席不被洗走。
        var activeBolt = Optional.of(new PublicTurn.Bolt(4, GREEN, false));
        var beforeActive = playing(20, 0, 6, GREEN, NUMBER, 5, activeBolt);
        var afterActive = playing(30, 4, 1, GREEN, NUMBER, 5, activeBolt);

        var pActive = new TabletopPlayback();
        pActive.receive(beforeActive, List.of(), 0);
        pActive.receive(afterActive, List.of(new PublicAction(List.of(
                new Recycled(5),
                new Drew(20, 1)))), 0);

        var duringRecycle = pActive.scene(200);
        assertEquals(5, duringRecycle.recycleStack().orElseThrow().count());
        assertEquals(1, duringRecycle.piles().discardSize());
        var boltState = duringRecycle.lightning().orElseThrow();
        assertEquals(LightningPhase.HELD, boltState.phase());
        assertEquals(0, boltState.chair());
        assertEquals(4, boltState.power());

        // 场景 B：刚失效的闪电作为唯一可回收牌（Recycled(1)），保留桌面可见顶牌且无残留雷球。
        var hitBolt = Optional.of(new PublicTurn.Bolt(5, RED, true));
        var beforeExpired = playing(20, 0, 1, RED, NUMBER, 9, hitBolt);
        var afterExpired = playing(30, 0, 1, RED, NUMBER, 9, Optional.empty());

        var pExpired = new TabletopPlayback();
        pExpired.receive(beforeExpired, List.of(), 0);
        pExpired.receive(afterExpired, List.of(new PublicAction(List.of(
                new Accepted(20, 5),
                new Recycled(1),
                new Drew(20, 1)))), 0);

        // 0..400 Accepted, 400..800 Recycled(1), 800..1050 Drew(1)。
        var boltRecycle = pExpired.scene(600);
        assertEquals(1, boltRecycle.recycleStack().orElseThrow().count());
        assertEquals(1, boltRecycle.piles().discardSize());
        assertEquals(NUMBER, boltRecycle.piles().kind());
        assertEquals(9, boltRecycle.piles().number());
        assertTrue(boltRecycle.lightning().isEmpty());
    }

    @Test
    public void noRecyclableCardsAndPauseInterruptEmitNoStack() {
        // 无牌可回收（摸牌堆 0，弃牌堆仅 1 张顶牌）：服务端不发 Recycled，无洗牌动画。
        var emptyStock = playing(20, 0, 1, YELLOW, NUMBER, 2, Optional.empty());
        var afterNoDraw = playing(30, 0, 1, YELLOW, NUMBER, 2, Optional.empty());
        var pEmpty = new TabletopPlayback();
        pEmpty.receive(emptyStock, List.of(), 0);
        pEmpty.receive(afterNoDraw, List.of(new PublicAction(List.of(new PenaltyAccepted(20, 4)))), 0);
        assertTrue(pEmpty.scene(150).recycleStack().isEmpty());
        assertEquals(1, pEmpty.scene(150).piles().discardSize());
        assertEquals(0, pEmpty.scene(150).piles().stockSize());

        // 洗牌中途暂停、中断与迟加入均不残留成叠翻飞。
        var before = playing(20, 0, 10, RED, NUMBER, 4, Optional.empty());
        var after = playing(30, 8, 1, RED, NUMBER, 4, Optional.empty());
        var lateJoin = new TabletopPlayback();
        lateJoin.receive(after, List.of(), 1_000);
        assertTrue(lateJoin.scene(1_000).recycleStack().isEmpty());
        assertEquals(8, lateJoin.scene(1_000).piles().stockSize());

        var playback = new TabletopPlayback();
        playback.receive(before, List.of(), 0);
        playback.receive(after, List.of(new PublicAction(List.of(new Recycled(9), new Drew(20, 1)))), 0);
        assertTrue(playback.scene(200).recycleStack().isPresent());

        var paused = new ColorCardsTabletop(TABLE_ID, ROUND_ID, Phase.PAUSED,
                after.piles(), after.hands(), after.turn());
        playback.receive(paused, List.of(), 250);
        assertTrue(playback.scene(250).recycleStack().isEmpty());
        assertEquals(8, playback.scene(250).piles().stockSize());

        var interrupting = new TabletopPlayback();
        interrupting.receive(before, List.of(), 0);
        interrupting.receive(after, List.of(new PublicAction(List.of(new Recycled(9), new Drew(20, 1)))), 0);
        assertTrue(interrupting.scene(200).recycleStack().isPresent());
        interrupting.interrupt();
        assertTrue(interrupting.scene(250).recycleStack().isEmpty());
    }

    private static Vector3f samplePoint(CardMotion motion, float progress, float x, float y, float z) {
        var pose = new PoseStack();
        motion.apply(pose, progress);
        return pose.last().pose().transformPosition(new Vector3f(x, y, z));
    }

    private static float sampleNormalY(CardMotion motion, float progress) {
        var pose = new PoseStack();
        motion.apply(pose, progress);
        return pose.last().pose().transformDirection(new Vector3f(0, 0, 1)).y;
    }

    private static ColorCardsTabletop playing(int actingSeat, int stock, int discard,
                                              CardColor faceColor, CardKind kind, int number,
                                              Optional<PublicTurn.Bolt> bolt) {
        return new ColorCardsTabletop(TABLE_ID, ROUND_ID, Phase.PLAYING,
                new PublicPiles(stock, discard, kind, number, faceColor, false),
                List.of(new Hand(20, 0, Optional.of(new UUID(1, 1)), 5),
                        new Hand(30, 1, Optional.of(new UUID(1, 2)), 5)),
                Optional.of(new PublicTurn(actingSeat, false, true, 0, bolt)));
    }
}
