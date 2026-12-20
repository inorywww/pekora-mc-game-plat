package dev.gameplat.common.client.colorcards.screen;

import org.junit.Test;

import static org.junit.Assert.*;

public class CollapsedHintTest {
    @Test
    public void centeredAboveVanillaOverlaysAtDifferentGuiScales() {
        for (int width : new int[]{320, 427, 854}) {
            for (int height : new int[]{240, 360, 480}) {
                for (int textWidth : new int[]{88, 151, 400}) {
                    var box = CollapsedHint.bounds(width, height, textWidth, 9);
                    assertEquals(width / 2.0, box.left() + box.width() / 2.0, .5);
                    assertTrue(box.left() >= 4 && box.left() + box.width() <= width - 4);
                    assertTrue(box.bottom() <= height - 72);
                    assertTrue(box.top() > height / 2);
                    assertTrue(box.bottom() - box.top() > 9);
                }
            }
        }
    }
}
