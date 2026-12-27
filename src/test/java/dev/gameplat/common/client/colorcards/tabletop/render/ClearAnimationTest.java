package dev.gameplat.common.client.colorcards.tabletop.render;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.gameplat.common.client.colorcards.tabletop.animation.CardFlight.FlightKind;
import dev.gameplat.common.client.colorcards.tabletop.animation.CardMotion;
import dev.gameplat.common.client.colorcards.tabletop.animation.ClearAnimation;
import dev.gameplat.common.client.colorcards.tabletop.layout.TabletopLayout;
import dev.gameplat.common.client.colorcards.tabletop.playback.TabletopPlayback;
import dev.gameplat.common.game.colorcards.view.ColorCardsTabletop;
import dev.gameplat.common.game.colorcards.view.ColorCardsTabletop.Hand;
import dev.gameplat.common.game.colorcards.view.ColorCardsTabletop.Phase;
import dev.gameplat.common.world.table.TableBlockEntity;
import dev.gameplat.engine.games.colorcards.TurnPacing;
import dev.gameplat.engine.games.colorcards.card.CardColor;
import dev.gameplat.engine.games.colorcards.card.CardKind;
import dev.gameplat.engine.games.colorcards.event.PublicAction;
import dev.gameplat.engine.games.colorcards.event.PublicAction.AnnouncedOne;
import dev.gameplat.engine.games.colorcards.event.PublicAction.Cleared;
import dev.gameplat.engine.games.colorcards.event.PublicAction.Drew;
import dev.gameplat.engine.games.colorcards.event.PublicAction.Played;
import dev.gameplat.engine.games.colorcards.view.PublicPiles;
import dev.gameplat.engine.games.colorcards.view.PublicTurn;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import org.joml.Vector3f;
import org.junit.Test;

import java.util.List;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.UUID;

import static dev.gameplat.engine.games.colorcards.card.CardColor.*;
import static dev.gameplat.engine.games.colorcards.card.CardKind.CLEAR_COLOR;
import static dev.gameplat.engine.games.colorcards.card.CardKind.NUMBER;
import static org.junit.Assert.*;

public class ClearAnimationTest {
    private static final UUID TABLE_ID = new UUID(52, 20);
    private static final UUID ROUND_ID = new UUID(52, 200);
    private static final UUID OWNER = new UUID(1, 1);
    private static final UUID OTHER = new UUID(2, 2);

    @Test
    public void hiddenNumberCardsSweepFaceDownBeforeClearCardCoversTop() {
        var playback = new TabletopPlayback();
        var before = view(10, 7, 100, 1, RED, NUMBER, 9);
        var after = view(4, 7, 100, 7, RED, CLEAR_COLOR, -1);
        var clearAction = new PublicAction(List.of(
                new Played(20, RED, CLEAR_COLOR, -1),
                new Cleared(20, 6)));

        playback.receive(before, List.of(), 0);
        playback.receive(after, List.of(clearAction), 0);

        int duration = ClearAnimation.duration(6);
        assertEquals(800, duration);
        assertEquals(duration, playback.sample(0).orElseThrow().durationMillis());

        var layout = TabletopLayout.forFacing(Direction.NORTH);
        var bounds = TableBlockEntity.tabletopBounds(BlockPos.ZERO);
        boolean sawBackFlight = false;
        boolean sawClearFlight = false;

        for (int t = 0; t < duration; t += 10) {
            var scene = playback.scene(t);
            // 全程牌数守恒：手牌 + 在空飞牌 + 弃牌堆 = 10 + 1 = 11。
            assertEquals(11, scene.hands().get(0).count() + scene.flights().size() + scene.piles().discardSize());
            // 只要清空牌还没落地，旧顶牌红 9 不得提前被替换或暴露数字。
            assertEquals(NUMBER, scene.piles().kind());
            assertEquals(9, scene.piles().number());

            var ribbon = scene.clearRibbon().orElseThrow();
            assertEquals(0, ribbon.chair());
            assertEquals(RED, ribbon.color());
            assertEquals(5, ribbon.extra());
            assertEquals(t / (float) duration, ribbon.progress(), 1e-4f);

            for (var flight : scene.flights()) {
                if (flight.kind() == FlightKind.CLEAR_BACK) {
                    sawBackFlight = true;
                    assertTrue("附带清空的数字牌不得携带公开牌面", flight.face().isEmpty());
                    assertEquals(5, flight.total());
                    assertEquals(flight.pileSize() - 2, flight.index());
                } else {
                    sawClearFlight = true;
                    assertEquals(FlightKind.PLAY, flight.kind());
                    assertEquals(CLEAR_COLOR, flight.face().orElseThrow().kind());
                    assertEquals(-1, flight.face().orElseThrow().number());
                }
                var pose = new PoseStack();
                flight.motion(layout).apply(pose, flight.progress());
                var center = pose.last().pose().transformPosition(new Vector3f());
                assertTrue(bounds.contains(center.x, center.y, center.z));
            }
        }
        assertTrue(sawBackFlight);
        assertTrue(sawClearFlight);

        // t=720ms：全部 5 张牌背已收拢进弃牌堆（discardSize=6），此时仅剩清空牌仍在空中、旧顶牌尚未更换。
        var beforeFinalLand = playback.scene(720);
        assertEquals(6, beforeFinalLand.piles().discardSize());
        assertEquals(NUMBER, beforeFinalLand.piles().kind());
        assertEquals(1, beforeFinalLand.flights().size());
        assertEquals(CLEAR_COLOR, beforeFinalLand.flights().get(0).face().orElseThrow().kind());

        // t=800ms：清空牌最后落地盖顶，弃牌堆达 7 张，光带结束，总减牌数提示继续停留至 1500ms。
        var landed = playback.scene(duration);
        assertTrue(landed.flights().isEmpty());
        assertTrue(landed.clearRibbon().isEmpty());
        assertEquals(7, landed.piles().discardSize());
        assertEquals(CLEAR_COLOR, landed.piles().kind());
        assertEquals(RED, landed.piles().faceColor());

        var notice = landed.clearNotice().orElseThrow();
        assertEquals(RED, notice.color());
        assertEquals(6, notice.totalRemoved());
        assertEquals(1.0f, notice.alpha(), 1e-4f);
        assertTrue(landed.comboNotice().isEmpty());

        var label = (TranslatableContents) NoticeRenderer.clearLabel(notice).getContents();
        assertEquals("gui.pekora_game_plat.color_cards.clear_color_notice", label.getKey());
        assertEquals(6, label.getArgs()[1]);
        assertEquals("gui.pekora_game_plat.color_cards.color_red",
                ((TranslatableContents) ((Component) label.getArgs()[0]).getContents()).getKey());

        assertEquals(1.0f, playback.scene(1_200).clearNotice().orElseThrow().alpha(), 1e-4f);
        assertEquals(0.5f, playback.scene(1_350).clearNotice().orElseThrow().alpha(), 1e-4f);
        assertTrue(playback.scene(1_500).clearNotice().isEmpty());
    }

    @Test
    public void zeroExtraNumbersAndExtremeCappedFanStayConservedWithoutErrors() {
        // 情况 A：手中无同色数字牌，totalRemoved = 1（只含清空牌本身）。
        var p1 = new TabletopPlayback();
        var s0 = view(5, 7, 100, 1, BLUE, NUMBER, 4);
        var s1 = view(4, 7, 100, 2, BLUE, CLEAR_COLOR, -1);
        p1.receive(s0, List.of(), 0);
        p1.receive(s1, List.of(new PublicAction(List.of(
                new Played(20, BLUE, CLEAR_COLOR, -1), new Cleared(20, 1)))), 0);
        assertEquals(300, p1.sample(0).orElseThrow().durationMillis());
        var mid = p1.scene(150);
        assertEquals(1, mid.flights().size());
        assertTrue(mid.clearRibbon().isEmpty());
        assertEquals(FlightKind.PLAY, mid.flights().get(0).kind());
        assertEquals(1, mid.clearNotice().orElseThrow().totalRemoved());
        assertEquals(CLEAR_COLOR, p1.scene(300).piles().kind());

        // 情况 B：超过 12 张扇面上限的大规模清空（16 张手牌清空 15 张），槽位与留存牌背均不越界且不泄牌。
        var p2 = new TabletopPlayback();
        var big0 = view(16, 7, 80, 1, GREEN, NUMBER, 2);
        var big1 = view(1, 7, 80, 16, GREEN, CLEAR_COLOR, -1);
        p2.receive(big0, List.of(), 0);
        p2.receive(big1, List.of(new PublicAction(List.of(
                new Played(20, GREEN, CLEAR_COLOR, -1), new Cleared(20, 15)))), 0);
        int dur = ClearAnimation.duration(15);
        for (int t = 0; t <= dur; t += 20) {
            var scene = p2.scene(t);
            assertEquals(17, scene.hands().get(0).count() + scene.flights().size() + scene.piles().discardSize());
            assertTrue(scene.stationary(scene.hands().get(0), OTHER).size() <= 12);
            assertEquals(0, scene.stationary(scene.hands().get(0), OWNER).size());
        }
        assertEquals(15, p2.scene(dur).clearNotice().orElseThrow().totalRemoved());
        assertEquals(CLEAR_COLOR, p2.scene(dur).piles().kind());
    }

    @Test
    public void windGradesUseOnlyExtraCardsAndStopAtFinalTouchWithinTwoDurations() {
        var grades = ClearAnimation.Wind.values();
        for (int extra : List.of(0, 1, 2, 3, 4, 5, 6, 20)) {
            assertEquals(grades[extra == 0 ? 0 : extra <= 2 ? 1 : extra <= 4 ? 2 : 3], ClearAnimation.wind(extra));
            int lead = TurnPacing.clearLead(extra + 1);
            int duration = ClearAnimation.duration(extra + 1);
            assertEquals(extra == 0 ? 300 : extra <= 2 ? 600 : 800, duration);
            assertEquals(lead + TurnPacing.PLAY, duration);
            float touch = (lead + TurnPacing.PLAY * CardMotion.TOUCH) / duration;
            if (extra > 0) assertEquals(.5f, ClearAnimation.windProgress(extra, touch * .5f), 1e-5f);
            assertEquals(1, ClearAnimation.windProgress(extra, touch), 0);
            assertEquals(1, ClearAnimation.windProgress(extra, 1), 0);
        }
    }

    @Test
    public void colorWaveBeginsAtTouchAndFadesAfterTheTopChangesWithoutReusingTheBanner() {
        for (int extra : List.of(0, 1, 2, 3, 4, 5, 15)) {
            var playback = new TabletopPlayback();
            playback.receive(view(20, 7, 80, 1, BLUE, NUMBER, 9), List.of(), 0);
            playback.receive(view(19 - extra, 7, 80, 2 + extra, BLUE, CLEAR_COLOR, -1),
                    List.of(new PublicAction(List.of(new Played(20, BLUE, CLEAR_COLOR, -1),
                            new Cleared(20, extra + 1)))), 0);
            int duration = ClearAnimation.duration(extra + 1);
            int contact = duration - 60;
            assertEquals(NONE, playback.impact(contact - 1).clearColor());
            assertEquals(extra > 0 ? BLUE : NONE, playback.impact(contact).clearColor());
            assertEquals(extra > 0 ? BLUE : NONE, playback.impact(duration + 30).clearColor());
            assertEquals(NONE, playback.impact(contact + 165).clearColor());
            assertTrue(playback.scene(contact + 165).clearNotice().isPresent());
        }
    }

    @Test
    public void publicCountClearsEachWindTierAndStaysInsideTableBounds() {
        double base = TabletopLayout.forFacing(Direction.NORTH).discard().anchor().base().y;
        for (int extra = 0; extra <= 19; extra++) {
            double height = NoticeRenderer.clearHeight(extra + 1);
            double windTop = .14 + (extra == 0 ? 0 : extra <= 2 ? .24 : extra <= 4 ? .36 : .49);
            assertTrue(height - .08 > windTop);
            assertTrue(base + height + .08 < 1.75);
        }
    }

    @Test
    public void winningClearHandsOverOnlyAfterTheCoverCardLands() {
        var playback = new TabletopPlayback();
        var before = view(6, 7, 100, 1, GREEN, NUMBER, 9);
        var settled = new ColorCardsTabletop(TABLE_ID, ROUND_ID, Phase.SETTLED,
                new PublicPiles(100, 7, CLEAR_COLOR, -1, GREEN, false),
                List.of(new Hand(20, 0, Optional.of(OWNER), 0), new Hand(10, 2, Optional.of(OTHER), 7)),
                Optional.empty());
        playback.receive(before, List.of(), 0);
        playback.receive(settled, List.of(new PublicAction(List.of(new Played(20, GREEN, CLEAR_COLOR, -1),
                new Cleared(20, 6), new PublicAction.RoundEnded(OptionalInt.of(20))))), 0);
        int duration = ClearAnimation.duration(6);
        var sweeping = playback.scene(duration / 2);
        assertEquals(5, sweeping.clearRibbon().orElseThrow().extra());
        assertTrue(sweeping.roundEndEffect().isEmpty());
        var lastFrame = playback.scene(duration - 1);
        assertEquals(1, lastFrame.flights().size());
        assertEquals(CLEAR_COLOR, lastFrame.flights().get(0).face().orElseThrow().kind());
        var victory = playback.scene(duration);
        assertEquals(CLEAR_COLOR, victory.piles().kind());
        assertEquals(7, victory.piles().discardSize());
        assertTrue(victory.flights().isEmpty());
        assertTrue(victory.clearRibbon().isEmpty());
        assertEquals(OptionalInt.of(0), victory.roundEndEffect().orElseThrow().winnerChair());
    }

    @Test
    public void clearNoticePreservesSameActionAnnouncedOneAndInterruptsOnNextActionOrPause() {
        var playback = new TabletopPlayback();
        var s0 = view(6, 7, 100, 1, YELLOW, NUMBER, 3);
        var s1 = view(1, 7, 100, 6, YELLOW, CLEAR_COLOR, -1);
        var s2 = view(1, 8, 99, 6, YELLOW, CLEAR_COLOR, -1);

        playback.receive(s0, List.of(), 0);
        playback.receive(s1, List.of(new PublicAction(List.of(
                new Played(20, YELLOW, CLEAR_COLOR, -1),
                new Cleared(20, 5),
                new AnnouncedOne(20)))), 0);

        // 清空牌落地后进入同动作报单阶段，清空总减牌数提示保持显示。
        int clearDur = ClearAnimation.duration(5);
        var duringAnnounce = playback.scene(clearDur + 50);
        assertEquals(CLEAR_COLOR, duringAnnounce.piles().kind());
        assertEquals(5, duringAnnounce.clearNotice().orElseThrow().totalRemoved());

        // 下一独立动作到来，立即打断清空提示。
        playback.receive(s2, List.of(new PublicAction(List.of(new Drew(10, 1)))), 1_000);
        assertTrue(playback.scene(1_000).clearNotice().isEmpty());
        assertTrue(playback.sample(1_000).orElseThrow().events().get(0) instanceof Drew);

        // 暂停与中断立即清理光带和提示并直接展示权威顶牌。
        playback.receive(s0, List.of(), 2_000);
        playback.receive(s1, List.of(new PublicAction(List.of(
                new Played(20, YELLOW, CLEAR_COLOR, -1), new Cleared(20, 5)))), 2_000);
        assertTrue(playback.scene(2_100).clearRibbon().isPresent());
        playback.receive(new ColorCardsTabletop(TABLE_ID, ROUND_ID, Phase.PAUSED, s1.piles(), s1.hands(), s1.turn()),
                List.of(), 2_150);
        var paused = playback.scene(2_150);
        assertTrue(paused.clearRibbon().isEmpty());
        assertTrue(paused.clearNotice().isEmpty());
        assertEquals(CLEAR_COLOR, paused.piles().kind());
    }

    private static ColorCardsTabletop view(int countA, int countB, int stock, int discard,
                                           CardColor color, CardKind kind, int number) {
        return new ColorCardsTabletop(TABLE_ID, ROUND_ID, Phase.PLAYING,
                new PublicPiles(stock, discard, kind, number, color, false),
                List.of(new Hand(20, 0, Optional.of(OWNER), countA),
                        new Hand(10, 2, Optional.of(OTHER), countB)),
                Optional.of(new PublicTurn(20, false, true, 0, Optional.empty())));
    }
}
