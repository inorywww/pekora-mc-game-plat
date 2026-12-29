package dev.gameplat.common.client.texasholdem;

import dev.gameplat.common.client.ring.DecisionBar;
import dev.gameplat.common.game.texasholdem.network.HoldemAction;
import dev.gameplat.common.game.texasholdem.network.HoldemMotion;
import dev.gameplat.common.game.texasholdem.network.HoldemState;
import dev.gameplat.common.game.texasholdem.network.HoldemTime;
import dev.gameplat.engine.games.texasholdem.HoldemCard;
import dev.gameplat.engine.games.texasholdem.HoldemView;
import dev.gameplat.engine.games.texasholdem.betting.BetDecision;
import dev.gameplat.engine.games.texasholdem.betting.BetOptions;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import org.junit.Test;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.IntStream;

import static dev.gameplat.common.game.texasholdem.network.HoldemAction.Kind.*;
import static dev.gameplat.common.game.texasholdem.network.HoldemAction.Source.*;
import static org.junit.Assert.*;

/** 5-A 组合检查。八席布局取公开快照，不在此处驱动八人整场。 */
public class HoldemExperienceLayoutTest {
    private static final BetDecision DECISION = new BetDecision(1, 0, new BetOptions(0, 980, 60, 40, 240, true));

    private static HoldemState river(int seconds) {
        var seats = IntStream.range(0, 8).mapToObj(i -> {
            int paid = i == 7 ? 60 : i == 6 ? 20 : 0;
            return new HoldemView.Seat(i, i, 980 - paid, 20 + paid, paid, false);
        }).toList();
        var cards = HoldemCard.deck();
        var view = new HoldemView(1, 16, 4, 5, 6, 240, seats, cards.subList(0, 5),
                cards.subList(13, 15), Map.of(), Optional.empty(), Optional.empty());
        var motion = HoldemMotion.still(5).withEvents(8, false, List.of(
                new HoldemAction(10, -5000, -1, RIVER, 0, 0, SYSTEM),
                new HoldemAction(11, -3200, 5, CHECK, 0, 0, PLAYER),
                new HoldemAction(12, -1200, 6, BET, 20, 20, PLAYER),
                new HoldemAction(13, 0, 7, RAISE, 60, 60, PLAYER)));
        return new HoldemState(ResourceLocation.tryParse("minecraft:overworld"), BlockPos.ZERO,
                new UUID(1, 2), new UUID(3, 4), view, Map.of(0, "甲", 1, "乙", 2, "丙", 3, "丁",
                4, "戊", 5, "己", 6, "庚", 7, "辛"), 0, 0, seconds, false, false, true, 1, 1,
                Optional.of(DECISION), false, motion);
    }

    @Test
    public void twoNoticesClearTheOpenGuideAmountHintAndTimer() {
        var s = river(45);
        var frame = new HoldemFrame.Sample(new HoldemTime(0, 45_000), 0).at(s, 200);
        var feed = HoldemFeed.at(frame);
        assertEquals(4, feed.rows().size());
        assertEquals(1, feed.opacity(feed.notice(1)), 0);
        assertEquals(1, feed.rise(feed.notice(0)), 0);
        var amounts = DECISION.amounts();
        for (int w : List.of(320, 391, 400, 427, 455, 456, 480, 484, 640, 960, 1920)) {
            for (int h : List.of(240, 254, 270, 360, 420, 540, 1080)) {
                for (int hud : List.of(0, 24, 46, 90)) {
                    var layout = HoldemLayout.screen(w, h, hud, true);
                    var guide = HoldemGuide.Bounds.fit(layout, true);
                    var ring = HoldemRing.layout(s.view(), s.self(), w, layout.ringLimit());
                    int size = layout.boardCard();
                    int last = w / 2 + (int) Math.round(frame.boardX(4) * (size + 2) / .32);
                    assertTrue(last + size / 2 + 1 <= guide.x());
                    if (guide.compact()) assertTrue(guide.y() + 39 <= layout.editorTop());
                    else assertTrue(guide.x() >= layout.editorLeft() + layout.editorSpan());

                    var help = new HoldemHelp();
                    var preview = amounts.previewRaiseTo(amounts.minRaiseTo());
                    var half = amounts.shortcuts().get(1);
                    help.amountText(layout, false, amounts, preview, half, 0);
                    var hint = help.amountText(layout, false, amounts, preview, half, 600);
                    int below = layout.editorTop() - (hint.above() == null ? 0 : 25);
                    int above = layout.boardBottom() + HoldemLayout.CAPTION_HEIGHT + 3;
                    var notice = HoldemFeedback.place(layout, above, below);
                    // 两排高 24，间隔 4。最宽通知的右边含 2 单位阴影。
                    float top = notice.bottom() - 52 * notice.scale();
                    float right = notice.center() + 82 * notice.scale();
                    if (notice.center() == w / 2) {
                        assertTrue(top >= above);
                        assertTrue(notice.bottom() + 2 * notice.scale() < below);
                        assertTrue(notice.center() - 79 * notice.scale() > ring.right());
                        assertTrue(right <= guide.x());
                    } else {
                        assertTrue(top >= layout.handY());
                        assertTrue(right < w / 2 - layout.cardWidth(true) - 2);
                        int timer = new DecisionBar(false, 44_800, 1).top(layout.bottom(), layout.handY());
                        assertTrue(notice.bottom() + 2 * notice.scale() < timer);
                    }
                }
            }
        }
    }

    @Test
    public void riverAndShadowStayInsideTheBoardThroughEveryMillisecond() {
        for (int w : new int[]{320, 391, 449, 480, 487, 488, 519, 640, 960, 1920}) {
            for (int h : new int[]{240, 270, 360, 420, 540, 1080}) {
                checkRiver(HoldemLayout.waiting(w, h, 0));
                checkRiver(HoldemLayout.screen(w, h, 59, false));
            }
        }
    }

    private static void checkRiver(HoldemLayout layout) {
        var motion = HoldemMotion.still(4);
        int size = layout.boardCard();
        float previous = 1;
        for (int ms = 0; ms <= motion.flipDuration(); ms++) {
            var frame = new HoldemFrame(motion, 5, motion.flipStart(4) + ms, 0, -1, 0);
            double edge = layout.boardLeft() + 3;
            for (int i = 0; i < 5; i++) {
                var pose = layout.boardPose(frame, i, size);
                double half = size * .5 * pose.scale();
                assertTrue(pose.center() - half >= edge);
                edge = pose.center() + half + pose.scale(); // 牌影与牌面一起缩放
                assertTrue(edge <= layout.boardRight() - 3);
                int cx = layout.width() / 2 + (i - 2) * (size + 2);
                assertEquals(cx, pose.center());
                assertEquals(frame.flip(i), pose.flip(), 0);
                if (i < 4 || ms == 0 || ms == motion.flipDuration()) assertEquals(1, pose.scale(), 0);
                if (i == 4) {
                    assertTrue(pose.scale() > 0);
                    assertTrue(ms <= motion.flipDuration() / 2 ? pose.scale() <= previous : pose.scale() >= previous);
                    previous = pose.scale();
                }
            }
        }
        assertEquals(1, previous, 0);
    }

    @Test
    public void fourCardsMoveTogetherBeforeTheFullSizeRiverArrives() {
        var layout = HoldemLayout.waiting(960, 540, 0);
        var motion = HoldemMotion.still(4);
        int size = layout.boardCard();
        assertEquals(48, size);
        int step = size + 2;
        int start = layout.width() / 2 - 3 * step / 2;
        int previous = start;
        for (int ms = -motion.flipDuration(); ms <= 0; ms++) {
            var frame = new HoldemFrame(motion, 5, motion.flipStart(4) + ms, 0, -1, 0);
            int first = layout.boardPose(frame, 0, size).center();
            if (ms <= -motion.flipDuration() / 2) assertEquals(start, first);
            assertTrue(first <= previous && previous - first <= 1);
            for (int i = 0; i < 4; i++) {
                var pose = layout.boardPose(frame, i, size);
                assertEquals(first + i * step, pose.center());
                assertEquals(1, pose.scale(), 0);
            }
            assertEquals(ms < 0 ? -1 : 0, layout.boardPose(frame, 4, size).flip(), 0);
            assertEquals(4, frame.visibleCards());
            assertEquals(-1.5 * .32, frame.boardX(0), 1e-6);
            previous = first;
        }
        assertEquals(start - step / 2, previous);
    }

    @Test
    public void narrowTallGuideAndHistoryClearTheBoardShadow() {
        for (int w = 320; w <= 540; w++) {
            for (int h : new int[]{240, 270, 305, 320, 360, 420, 540}) {
                var view = HoldemLayout.screen(w, h, 0, false);
                int edge = view.boardRight() + 2;
                assertTrue(HoldemFeedback.historyBox(view).left() >= edge);
                assertTrue(HoldemGuide.Bounds.fit(view, false).x() >= edge);
                assertTrue(HoldemGuide.Bounds.fit(HoldemLayout.screen(w, h, 0, true), true).x() >= edge);
            }
        }
        for (boolean editing : new boolean[]{false, true}) {
            assertTrue(HoldemGuide.Bounds.fit(new HoldemLayout(480, 420), editing).compact());
            for (int w : new int[]{480, 640, 960, 1920}) {
                assertFalse(HoldemGuide.Bounds.fit(new HoldemLayout(w, w * 9 / 16), editing).compact());
            }
        }
    }

    @Test
    public void allInCancellationKeepsTheEditorButLeavingTheScreenClearsIt() {
        var input = new HoldemInput();
        input.sync(river(45));
        input.edit(BetDecision.Action.RAISE);
        input.amount().pick(DECISION.amounts().allInTo());
        input.confirmAllIn();
        input.sync(river(44));
        assertTrue(input.allIn());
        assertTrue(input.back());
        assertFalse(input.allIn());
        assertEquals(new BetOptions.Payment(980, 980, 0), input.amount().preview());
        input.amount().step(-1);
        assertEquals(970, input.target());
        assertTrue(input.back());
        assertNull(input.amount());
        assertFalse(input.back());

        input.edit(BetDecision.Action.RAISE);
        input.amount().pick(DECISION.amounts().allInTo());
        input.confirmAllIn();
        // 背包打断或收起后重新进入同一次决定，不能继承上次的确认。
        input.sync(null);
        input.sync(river(40));
        assertFalse(input.allIn());
        assertNull(input.amount());
        assertNull(input.raise());
    }
}
