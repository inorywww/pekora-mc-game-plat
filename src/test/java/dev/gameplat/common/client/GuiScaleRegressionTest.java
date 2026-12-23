package dev.gameplat.common.client;

import dev.gameplat.common.client.colorcards.hand.CardHandLayout;
import dev.gameplat.common.client.colorcards.hand.HandTransform;
import dev.gameplat.common.client.colorcards.screen.ColorCardsUiLayout;
import dev.gameplat.common.client.room.RoomPanelLayout;
import dev.gameplat.engine.games.colorcards.card.StandardDeck;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.junit.runners.Parameterized;

import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.Assert.*;

/** 先将窗口坐标取整再投到 GUI，验证取整误差不会导致错选。 */
@RunWith(Parameterized.class)
public class GuiScaleRegressionTest {
    @Parameterized.Parameters(name = "{0}x{1}, GUI {2}, framebuffer/window {3}")
    public static List<Object[]> sizes() {
        // Windows F2 和 Mac 输出仅提供像素尺寸。以下缩放和密度均为模拟参数。
        return List.of(
                new Object[]{854, 480, 2.0, 1.0},
                new Object[]{854, 480, 1.5, 1.5},
                new Object[]{1944, 1268, 2.0, 1.0},
                new Object[]{1944, 1268, 3.0, 1.5},
                new Object[]{3840, 2054, 2.0, 1.0},
                new Object[]{3840, 2054, 3.0, 1.0},
                new Object[]{3840, 2054, 2.5, 1.5},
                new Object[]{1305, 744, 2.0, 1.0},
                new Object[]{1305, 744, 1.5, 1.0},
                new Object[]{1393, 679, 2.0, 1.0},
                new Object[]{1393, 679, 2.5, 1.0},
                new Object[]{1708, 960, 3.0, 2.0});
    }

    private final int width, height, windowWidth, windowHeight;

    public GuiScaleRegressionTest(int pixelsX, int pixelsY, double guiScale, double density) {
        width = (int) Math.ceil(pixelsX / guiScale);
        height = (int) Math.ceil(pixelsY / guiScale);
        windowWidth = (int) Math.round(pixelsX / density);
        windowHeight = (int) Math.round(pixelsY / density);
    }

    private double x(double guiX) {
        return Math.round(guiX * windowWidth / width) * (double) width / windowWidth;
    }

    private double y(double guiY) {
        return Math.round(guiY * windowHeight / height) * (double) height / windowHeight;
    }

    @Test
    public void roomButtonsUseTheDrawnPanelScaleExactlyOnce() {
        var panel = RoomPanelLayout.fit(width, height, 4);
        int scale = panel.scale();
        int left = (panel.left() + RoomPanelLayout.PADDING) * scale;
        int right = (panel.right() - RoomPanelLayout.PADDING) * scale;
        int top = panel.buttonTop() * scale;
        int bottom = top + RoomPanelLayout.BUTTON_HEIGHT * scale;
        double centerX = x((left + right) / 2.0);
        double centerY = y((top + bottom) / 2.0);
        assertTrue(left > 0 && right <= width && bottom <= height);
        assertTrue(panel.onButton(centerX, centerY));
        assertTrue(panel.onButton(x(left + 1), y(top + 1)));
        assertTrue(panel.onButton(x(right - 1), y(bottom - 1)));
        assertFalse(panel.onButton(x(left - 1), centerY));
        assertFalse(panel.onButton(x(right + 1), centerY));
        assertFalse(panel.onButton(centerX, y(top - 1)));
        assertFalse(panel.onButton(centerX, y(bottom + 1)));
        double leaderboardY = y((panel.top() - 13) * scale);
        assertTrue(panel.onLeaderboard(centerX, leaderboardY));
        assertFalse(panel.onButton(centerX, leaderboardY));
        assertFalse(panel.onLeaderboard(centerX, centerY));
    }

    @Test
    public void everyCardHasAReachableStripOnEveryPage() {
        var cards = StandardDeck.cards();
        var visited = new HashSet<String>();
        for (int page = 0; page < cards.size(); page++) {
            var layout = CardHandLayout.compute(width, height, cards, Map.of(), Set.of(), page);
            for (var slot : layout.slots()) {
                assertTrue(visited.add(slot.card().id()));
                // 重叠时取左侧露出的窄条。等待态只检查坐标，不授予选牌权限。
                for (boolean compact : new boolean[]{false, true}) {
                    var transform = HandTransform.fit(width, height, compact);
                    double px = x(transform.offsetX() + (slot.x() + 2) * transform.scale());
                    double py = y(transform.offsetY() + (slot.y() + 20) * transform.scale());
                    assertTrue(px >= 0 && px < width && py >= 0 && py < height);
                    assertEquals(slot, layout.hitTest(transform.localX(px), transform.localY(py)).orElseThrow());
                }
            }
            if (page + 1 == layout.pages().count()) break;
        }
        assertEquals(cards.size(), visited.size());
    }

    @Test
    public void confirmationAndCancelRemainSeparateAfterResize() {
        var box = ColorCardsUiLayout.confirmBox(width, height);
        for (var button : List.of(box.confirmButton(), box.cancelButton())) {
            double px = x(button.x() + button.width() / 2.0);
            double py = y(button.y() + button.height() / 2.0);
            assertTrue(px >= 0 && px < width && py >= 0 && py < height);
            assertTrue(button.contains(px, py));
            assertNotEquals(box.confirmButton().contains(px, py), box.cancelButton().contains(px, py));
        }
    }

    @Test
    public void lookConvertsEachAxisUsingItsActualWindowSize() {
        // 取整后的宽高比例可能不同。灵敏度 0.5 时应精确还原窗口位移。
        assertEquals(17, TableLook.turnDelta(17.0 * width / windowWidth, windowWidth, width, 0.5), 1e-9);
        assertEquals(-9, TableLook.turnDelta(-9.0 * height / windowHeight, windowHeight, height, 0.5), 1e-9);
    }
}
