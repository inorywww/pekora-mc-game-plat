package dev.gameplat.common.client.ui;

import org.junit.Test;
import javax.imageio.ImageIO;
import java.io.IOException;
import java.util.HashSet;

import static org.junit.Assert.*;

public class UiThemeTest {
    @Test
    public void eachSurfaceHasCutCornersAndItsOwnFallbackPalette() throws IOException {
        var colors = new HashSet<Integer>();
        for (var frame : UiFrame.values()) {
            var id = frame.texture;
            try (var stream = getClass().getResourceAsStream("/assets/" + id.getNamespace() + "/" + id.getPath())) {
                assertNotNull(id.toString(), stream);
                var image = ImageIO.read(stream);
                assertEquals(UiFrame.SIZE, image.getHeight());
                assertEquals(UiFrame.SIZE, image.getWidth());
                assertEquals(0, image.getRGB(0, 0) >>> 24);
                assertEquals(frame.fill, image.getRGB(UiFrame.EDGE, UiFrame.EDGE));
                assertTrue(colors.add(frame.fill));
            }
        }
    }

    @Test
    public void iconsHaveTransparentEdgesAndTheRingLeavesItsCenterClear() throws IOException {
        var paths = new HashSet<String>();
        for (var icon : UiIcon.values()) {
            var id = icon.texture;
            assertTrue(paths.add(id.getPath()));
            try (var stream = getClass().getResourceAsStream("/assets/" + id.getNamespace() + "/" + id.getPath())) {
                assertNotNull(id.toString(), stream);
                var image = ImageIO.read(stream);
                int size = image.getWidth();
                assertEquals(size, image.getHeight());
                assertEquals(0, image.getRGB(0, 0) >>> 24);
                if (icon.name().startsWith("LEAF_")) {
                    // 四种标志均应落在叶面实色区，不能透出下面的深色圆盘。
                    assertEquals(36, size);
                    for (int x = 12; x <= 20; x++) {
                        for (int y = 12; y <= 20; y++) {
                            boolean left = icon == UiIcon.LEAF_RED || icon == UiIcon.LEAF_BLUE;
                            boolean top = icon == UiIcon.LEAF_RED || icon == UiIcon.LEAF_YELLOW;
                            int pixel = image.getRGB(left ? 36 - x : x, top ? 36 - y : y);
                            assertEquals(icon.name(), 255, pixel >>> 24);
                            assertNotEquals(icon.name(), 0xFFFFF0CD, pixel);
                        }
                    }
                }
                if (icon == UiIcon.TURN_TRACK) {
                    assertEquals(0, image.getRGB(size / 2, size / 2) >>> 24);
                    int alpha = image.getRGB(size / 2, 4) >>> 24;
                    assertTrue(alpha > 0 && alpha < 255);
                }
            }
        }
    }

    @Test
    public void missingTextureAndTinyAreasUseFallbackUntilReload() {
        var id = UiFrame.HONEY.texture;
        UiTexture.clearCache();
        try {
            assertFalse(UiFrame.useImage(92, 20, UiTexture.resolve(key -> false, id).isPresent()));
            assertTrue(UiTexture.resolve(key -> true, id).isEmpty());
            UiTexture.clearCache();
            assertTrue(UiFrame.useImage(92, 20, UiTexture.resolve(key -> true, id).isPresent()));
            assertFalse(UiFrame.useImage(10, 80, true));
            assertFalse(UiFrame.useImage(80, 10, true));
        } finally {
            UiTexture.clearCache();
        }
    }

    @Test
    public void disabledAndOutOfBoundsButtonsNeverDepress() {
        for (var button : UiButton.values()) {
            var normal = button.face(true, false, false);
            assertEquals(normal, button.face(true, false, true));
            assertNotEquals(normal.overlay(), button.face(true, true, false).overlay());
            assertEquals(1, button.face(true, true, true).offset());
            assertEquals(UiFrame.DISABLED, button.face(false, true, true).frame());
            assertEquals(button.face(false, false, false), button.face(false, true, true));
        }
    }

    @Test
    public void trimWithoutSplittingUnicodeOrExceedingBudget() {
        assertEquals("牌…", UiText.fit("牌桌🎴甲", 2, String::length));
        assertEquals("🎴…", UiText.fit("🎴玩家", 3, String::length));
        assertEquals("", UiText.fit("abc", 0, String::length));
        assertEquals("abc", UiText.fit("abc", 3, String::length));
    }
}
