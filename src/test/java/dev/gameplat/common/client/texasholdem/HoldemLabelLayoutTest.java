package dev.gameplat.common.client.texasholdem;

import dev.gameplat.common.game.texasholdem.network.HoldemMotion;
import dev.gameplat.common.game.texasholdem.network.HoldemState;
import dev.gameplat.engine.games.texasholdem.HoldemView;
import dev.gameplat.engine.games.texasholdem.betting.BetDecision;
import dev.gameplat.engine.games.texasholdem.betting.BetOptions;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import org.joml.Matrix4f;
import org.junit.Test;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.junit.Assert.*;

public class HoldemLabelLayoutTest {
    private static HoldemState heads(boolean paused) {
        var seats = List.of(new HoldemView.Seat(0, 1, 990, 10, 10, false),
                new HoldemView.Seat(1, 5, 980, 20, 20, false));
        var view = new HoldemView(1, 4, 0, 0, 1, 30, seats, List.of(), List.of(),
                Map.of(), Optional.empty(), Optional.empty());
        var call = new BetDecision(1, 0, new BetOptions(10, 990, 20, 20, 30, true));
        return new HoldemState(ResourceLocation.tryParse("minecraft:overworld"), BlockPos.ZERO,
                new UUID(1, 2), new UUID(3, 4), view, Map.of(0, "甲", 1, "乙"), 0, 0, 45, paused, paused,
                true, 1, 1, paused ? Optional.empty() : Optional.of(call), false, HoldemMotion.still(0));
    }

    // 用原图中 2 号位的像素锚点模拟朝向相机的字体，验证实际平移后的矩阵。
    private static Matrix4f at(float x, float y, float scale) {
        return new Matrix4f().setOrtho2D(0, 1920, 1080, 0).translate(x, y, 0).scale(scale, scale, 1);
    }

    private static HoldemLabelLayout.Box place(HoldemLabelLayout labels, Matrix4f clip, int width) {
        var offset = labels.place(clip, width);
        assertNotNull(offset);
        return labels.project(clip.translate(offset.x(), offset.y(), 0).scale(offset.scale(), offset.scale(), 1), width);
    }

    @Test
    public void amountsFitBetweenEditorAndGuideWithoutChangingTheAnchors() {
        for (int scale : new int[]{2, 3, 4}) {
            int w = 1920 / scale, h = 1080 / scale;
            var layout = HoldemLayout.screen(w, h, 0, true);
            for (boolean guide : new boolean[]{false, true}) {
                var labels = new HoldemLabelLayout(w, h);
                labels.controls(layout, heads(false), true, guide, true);
                labels.table(layout, heads(false), 4);
                var sixty = place(labels, at(1478, 503, 4.9f), 12);
                var twenty = place(labels, at(1472, 458, 4.3f), 12);
                assertTrue(twenty.bottom() <= sixty.top());
                if (!guide) {
                    assertEquals(49f / scale, sixty.height(), .001);
                    assertEquals(43f / scale, twenty.height(), .001);
                }
                for (var box : List.of(sixty, twenty)) {
                    assertTrue(box.left() >= layout.editorLeft() + layout.editorSpan() + 6);
                    if (guide) assertTrue(box.right() <= HoldemGuide.Bounds.fit(layout, true).x());
                    else assertTrue(box.bottom() <= HoldemFeedback.historyBox(layout).top());
                }
            }
        }
    }

    @Test
    public void dealerMovesOffTheSmallBlindAndTheBlindStaysInPlace() {
        var labels = new HoldemLabelLayout(640, 360);
        labels.table(HoldemLayout.waiting(640, 360, 0), heads(false), 2);
        var original = labels.project(at(269, 513, 5.7f), 12);
        var ten = place(labels, at(269, 513, 5.7f), 12);
        var dealer = place(labels, at(259, 534, 5.7f), 18);
        assertEquals(original, ten);
        assertTrue(ten.right() < dealer.left());
    }

    @Test
    public void resumeAndNewHandUseOnlyTheirOwnButtons() {
        for (int scale : new int[]{2, 3, 4}) {
            int w = 1920 / scale, h = 1080 / scale;
            var paused = new HoldemLabelLayout(w, h);
            paused.controls(HoldemLayout.screen(w, h, 0, false), heads(true), false, false, false);
            var ten = place(paused, at(1134, 574, 4.3f), 12);
            assertFalse(ten.intersects(new HoldemLabelLayout.Box(w / 2 - 58, h / 2, w / 2 + 58, h / 2 + 22)));
            var fresh = new HoldemLabelLayout(w, h);
            var layout = HoldemLayout.screen(w, h, 0, true);
            fresh.controls(layout, heads(false), false, false, false);
            var blind = place(fresh, at(1134, 574, 4.3f), 12);
            var dealer = place(fresh, at(710, 646, 4.5f), 18);
            assertTrue(dealer.bottom() <= layout.actionY() - 37);
            assertTrue(blind.bottom() <= layout.actionY() - 37);
            assertFalse(blind.intersects(dealer));
        }
    }

    @Test
    public void hoverKeepsBothBlindAndDealerAboveTheHintEvenAtLargeGuiScale() {
        for (int scale : new int[]{2, 3, 4}) {
            int w = 1920 / scale, h = 1080 / scale;
            var labels = new HoldemLabelLayout(w, h);
            var layout = HoldemLayout.screen(w, h, 0, true);
            labels.controls(layout, heads(false), false, false, true);
            labels.table(layout, heads(false), 2);
            int top = layout.actionY() - 37 - 25;
            assertTrue(place(labels, at(1134, 574, 4.3f), 12).bottom() <= top);
            assertTrue(place(labels, at(710, 646, 4.5f), 18).bottom() <= top);
        }
    }

    @Test
    public void blockedTextDoesNotMoveAcrossTheTableOrDisplaceOtherLabels() {
        var labels = new HoldemLabelLayout(480, 270);
        labels.controls(HoldemLayout.screen(480, 270, 0, true), heads(false), true, false, false);
        assertNull(labels.place(at(960, 640, 4), 12));
        var unblocked = at(200, 520, 4);
        assertEquals(labels.project(unblocked, 12), place(labels, unblocked, 12));
    }

    @Test
    public void offscreenOrInvalidProjectionCannotPullANameIntoView() {
        var labels = new HoldemLabelLayout(640, 360);
        assertNull(labels.project(at(-1, 100, 4), 12));
        assertNull(labels.project(new Matrix4f().zero(), 12));
        assertNull(labels.project(new Matrix4f().m33(-1), 12));
        assertNull(labels.project(new Matrix4f().m00(Float.NaN), 12));
    }
}
