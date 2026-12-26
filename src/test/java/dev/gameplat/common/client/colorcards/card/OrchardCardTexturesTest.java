package dev.gameplat.common.client.colorcards.card;

import dev.gameplat.engine.games.colorcards.card.Card;
import dev.gameplat.engine.games.colorcards.card.CardColor;
import dev.gameplat.engine.games.colorcards.card.CardKind;
import dev.gameplat.engine.games.colorcards.card.StandardDeck;
import net.minecraft.resources.ResourceLocation;
import org.junit.After;
import org.junit.Test;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.IntBuffer;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.junit.Assert.*;

public class OrchardCardTexturesTest {
    @After
    public void clearCache() {
        CardTextures.clearCache();
    }

    @Test
    public void standardFacesAndBackHaveDistinctPrintedCentersAndCorrectColors() throws IOException {
        var centers = new HashSet<IntBuffer>();
        centers.add(center(read(CardTextures.backLocation())));
        var faces = Arrays.stream(StandardDeck.values()).flatMap(d -> d.contents().stream()).distinct().toList();
        for (var card : faces) {
            if (card.copy() != 1) continue;
            var image = read(CardTextures.faceLocation(card));
            assertTrue("重复的牌面图案 " + card.id(), centers.add(center(image)));
            checkCorners(image, card.id());
            // 避开角标和中央图案，允许纸纹在基色附近小幅波动。
            int base = switch (card.color()) {
                case RED -> 0xDB3234;
                case YELLOW -> 0xF8B11A;
                case GREEN -> 0x439D35;
                case BLUE -> 0x247BCB;
                case NONE -> 0x403C40;
            };
            int pixel = image.getRGB(36, 12);
            for (int shift = 0; shift <= 16; shift += 8) {
                assertEquals(card.id(), base >> shift & 255, pixel >> shift & 255, 8);
            }
        }
        assertEquals(62, centers.size());
    }

    @Test
    public void allNumbersUseTheSameGlyphAcrossColorsAndOnlySixAndNineHaveUnderlines() throws IOException {
        var digits = new HashSet<String>();
        for (int number = 0; number <= 9; number++) {
            String reference = null;
            for (String color : List.of("red", "yellow", "blue", "green")) {
                String name = color + "/" + number;
                var image = read(CardTextures.faceLocation(card(name)));
                // 只取中央米白笔画，不把不同底色或投影误认成不同数字。
                var mask = new StringBuilder();
                for (int y = 26; y < 74; y++) {
                    for (int x = 20; x < 52; x++) {
                        boolean stroke = image.getRGB(x, y) == 0xFFFFF6E3;
                        mask.append(stroke ? '#' : '.');
                        if (y >= 70) assertEquals(number == 6 || number == 9, stroke);
                    }
                }
                if (reference == null) reference = mask.toString();
                else assertEquals(name, reference, mask.toString());
                if (color.equals("yellow")) {
                    // 每个数字都要留出深色投影，不能只靠米白与蜂蜜黄的亮度差。
                    boolean shadow = false;
                    for (int y = 26; y < 78; y++) {
                        for (int x = 20; x < 54; x++) shadow |= image.getRGB(x, y) == 0xFF8A450C;
                    }
                    assertTrue(name, shadow);
                }
            }
            assertTrue("数字字形重复 " + number, digits.add(reference));
        }
    }

    @Test
    public void publicColorsKeepTheNeutralSymbolAndNeverRecolorTheHand() throws IOException {
        var paths = new HashSet<ResourceLocation>();
        for (String kind : List.of("wild", "wild_draw_four", "shield")) {
            var special = card("none/" + kind);
            var original = CardTextures.faceLocation(special);
            var neutral = read(original);
            assertEquals(original, CardTextures.tabletopLocation(special, CardColor.NONE));
            for (var color : List.of(CardColor.RED, CardColor.YELLOW, CardColor.BLUE, CardColor.GREEN)) {
                var path = CardTextures.tabletopLocation(special, color);
                assertTrue(paths.add(path));
                var printed = read(path);
                var reference = read(CardTextures.faceLocation(new Card(color, CardKind.NUMBER, 0, 1)));
                assertEquals(reference.getRGB(36, 12), printed.getRGB(36, 12));
                assertNotEquals(neutral.getRGB(36, 12), printed.getRGB(36, 12));
                checkCorners(printed, path.toString());
                // 只比较图案的亮色轮廓。投影会随桌面颜色加深，不能逐像素比较整幅图。
                for (int y = 26; y < 78; y++) {
                    for (int x = 10; x < 62; x++) {
                        int pixel = neutral.getRGB(x, y);
                        if (pixel == 0xFFFFF6E3 || pixel == 0xFFFFF0D2 || pixel == 0xFFE7CDA6) {
                            assertEquals(pixel, printed.getRGB(x, y));
                        }
                    }
                }
                assertEquals(original, CardTextures.faceLocation(special));
            }
        }
        assertEquals(12, paths.size());
    }

    @Test
    public void partialSkinFallsBackIndependentlyForTableColorAndBack() {
        // 模拟仅能解析两张基础正面，不能复用错误的无色牌面。
        var wild = card("none/wild");
        var red = card("red/6");
        var available = Set.of(CardTextures.faceLocation(wild), CardTextures.faceLocation(red));
        assertTrue(CardTextures.resolve(available::contains, CardTextures.tabletopLocation(red, red.color())).isPresent());
        assertTrue(CardTextures.resolve(available::contains, CardTextures.faceLocation(wild)).isPresent());
        assertTrue(CardTextures.resolve(available::contains, CardTextures.tabletopLocation(wild, CardColor.RED)).isEmpty());
        assertTrue(CardTextures.resolve(available::contains, CardTextures.backLocation()).isEmpty());
    }

    @Test
    public void artworkCheckReportsMissingOrWrongSizedPngByName() throws IOException {
        var missing = assertThrows(AssertionError.class, () -> decode("missing.png", null));
        assertTrue(missing.getMessage().contains("missing.png"));
        for (String axis : List.of("width", "height")) {
            var wrong = new BufferedImage(axis.equals("width") ? 71 : 72,
                    axis.equals("height") ? 103 : 104, BufferedImage.TYPE_INT_RGB);
            var bytes = new ByteArrayOutputStream();
            assertTrue(ImageIO.write(wrong, "png", bytes));
            var error = assertThrows(AssertionError.class,
                    () -> decode("wrong.png", new ByteArrayInputStream(bytes.toByteArray())));
            assertTrue(error.getMessage(), error.getMessage().contains("wrong.png " + axis));
        }
    }

    private static Card card(String face) {
        return Arrays.stream(StandardDeck.values()).flatMap(d -> d.contents().stream())
                .filter(c -> c.id().equals(face + "/1")).findFirst().orElseThrow();
    }

    private static BufferedImage read(ResourceLocation location) throws IOException {
        String path = "/assets/" + location.getNamespace() + "/" + location.getPath();
        try (var stream = OrchardCardTexturesTest.class.getResourceAsStream(path)) {
            return decode(path, stream);
        }
    }

    private static BufferedImage decode(String path, InputStream stream) throws IOException {
        assertNotNull(path, stream);
        byte[] bytes = stream.readAllBytes();
        assertTrue(path, bytes.length >= 8);
        assertEquals(path, 0x89504E470D0A1A0AL, ByteBuffer.wrap(bytes).getLong());
        var image = ImageIO.read(new ByteArrayInputStream(bytes));
        assertNotNull(path, image);
        assertEquals(path + " width", 72, image.getWidth());
        assertEquals(path + " height", 104, image.getHeight());
        return image;
    }

    private static IntBuffer center(BufferedImage image) {
        return IntBuffer.wrap(image.getRGB(16, 24, 40, 56, null, 0, 40));
    }

    private static void checkCorners(BufferedImage image, String face) {
        boolean hasInk = false;
        boolean hasPaper = false;
        // 只比较三角形底纸上的印刷区域，外侧渐变色不要求对称。
        for (int y = 4; y < 20; y++) {
            for (int x = 4; x < 20 && x + y < 35; x++) {
                int pixel = image.getRGB(x, y);
                assertEquals(face + " 角标 " + x + "," + y, pixel, image.getRGB(71 - x, 103 - y));
                if ((pixel >>> 24) < 128) continue;
                int brightness = (pixel >> 16 & 255) + (pixel >> 8 & 255) + (pixel & 255);
                if (brightness < 560) hasInk = true;
                else hasPaper = true;
            }
        }
        assertTrue("缺少可辨识角标 " + face, hasInk && hasPaper);
    }
}
