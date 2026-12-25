package dev.gameplat.common.client.doudizhu;

import dev.gameplat.engine.games.doudizhu.cards.PokerCard;
import dev.gameplat.engine.games.doudizhu.cards.Rank;
import org.junit.Test;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.util.Arrays;
import java.util.HashSet;

import static dev.gameplat.forge.GamePlat.MOD_ID;
import static org.junit.Assert.*;

public class DoudizhuCardResourcesTest {
    private static final String GUI = "/assets/" + MOD_ID + "/textures/gui/doudizhu/";

    @Test
    public void everyCardCanBeIdentifiedFromEitherOverlappingCorner() throws IOException {
        var corners = new HashSet<String>();
        for (var card : PokerCard.deck()) {
            var image = png("cards/" + card.id(), 64, 96);
            int ink = ink(card);
            // 最密集时只看得到左侧 20 像素。两个角标应互相旋转 180°。
            var shape = new StringBuilder();
            for (int y = 4; y < 44; y++) {
                for (int x = 4; x < 20; x++) {
                    boolean mark = image.getRGB(x, y) == ink;
                    assertEquals(card.id(), mark, image.getRGB(63 - x, 95 - y) == ink);
                    shape.append(mark ? '1' : '0');
                }
            }
            assertTrue(card.id(), shape.indexOf("1") >= 0);
            assertTrue(card.id(), corners.add(shape.toString()));
        }
        assertEquals(54, corners.size());
    }

    @Test
    public void oneCenteredPipMatchesTheCornerShapeAndInk() throws IOException {
        int checked = 0;
        for (var card : PokerCard.deck()) {
            if (hasPortrait(card.rank())) continue;
            var image = png("cards/" + card.id(), 64, 96);
            int ink = ink(card);
            int size = card.rank() == Rank.ACE ? 24 : 20;
            int left = (image.getWidth() - size) / 2;
            int top = (image.getHeight() - size) / 2;
            // 以角标的 8×8 花色为基准，逐行检查中央单个图案及四周留白。
            int marks = 0;
            for (int y = 4; y < 92; y++) {
                int paper = image.getRGB(y < 48 ? 50 : 13, y);
                for (int x = 20; x < 44; x++) {
                    boolean inside = x >= left && x < left + size && y >= top && y < top + size;
                    boolean marked = inside && image.getRGB(4 + 2 * cell(x - left, size),
                            28 + 2 * cell(y - top, size)) == ink;
                    if (marked) marks++;
                    assertEquals(card.id(), marked ? ink : paper, image.getRGB(x, y));
                }
            }
            assertTrue(card.id(), marks > 0);
            checked++;
        }
        assertEquals(40, checked);
    }

    private static int cell(int pixel, int size) {
        // 半像素边界取最近偶数，与素材脚本的 round 一致。
        for (int i = 1; i < 8; i++) {
            if (pixel < Math.rint(i * size / 8.0)) return i - 1;
        }
        return 7;
    }

    private static boolean hasPortrait(Rank rank) {
        return switch (rank) {
            case JACK, QUEEN, KING, SMALL_JOKER, BIG_JOKER -> true;
            default -> false;
        };
    }

    @Test
    public void distinguishTheThreeCourtFiguresAndBothJokers() throws IOException {
        var people = new HashSet<String>();
        for (var card : PokerCard.deck()) {
            if (!hasPortrait(card.rank())) continue;
            var image = png("cards/" + card.id(), 64, 96);
            var center = image.getRGB(20, 4, 24, 88, null, 0, 24);
            assertTrue(card.id(), Arrays.stream(center).distinct().count() > 12);
            people.add(Arrays.toString(center));
        }
        assertEquals(8, people.size()); // 三种人物各红黑两套，加双王。
    }

    @Test
    public void sharedBackHiddenFaceAndRoleIconsAreDistinct() throws IOException {
        var back = png("cards/back", 64, 96);
        var hidden = png("cards/hidden", 64, 96);
        assertFalse(Arrays.equals(back.getRGB(0, 0, 64, 96, null, 0, 64),
                hidden.getRGB(0, 0, 64, 96, null, 0, 64)));
        var crown = png("crown", 16, 16);
        var wheat = png("wheat", 16, 16);
        assertFalse(Arrays.equals(crown.getRGB(0, 0, 16, 16, null, 0, 16),
                wheat.getRGB(0, 0, 16, 16, null, 0, 16)));
    }

    private static int ink(PokerCard card) {
        return switch (card.suit()) {
            case HEARTS, DIAMONDS -> 0xFFB32922;
            case CLUBS, SPADES -> 0xFF26252B;
            case NONE -> card.rank() == Rank.BIG_JOKER ? 0xFFB32922 : 0xFF26252B;
        };
    }

    private static BufferedImage png(String name, int width, int height) throws IOException {
        try (var stream = DoudizhuCardResourcesTest.class.getResourceAsStream(GUI + name + ".png")) {
            assertNotNull(name, stream);
            var image = ImageIO.read(stream);
            assertEquals(name, width, image.getWidth());
            assertEquals(name, height, image.getHeight());
            assertEquals(name, 0, image.getRGB(0, 0) >>> 24);
            assertEquals(name, 255, image.getRGB(width / 2, height / 2) >>> 24);
            return image;
        }
    }
}
