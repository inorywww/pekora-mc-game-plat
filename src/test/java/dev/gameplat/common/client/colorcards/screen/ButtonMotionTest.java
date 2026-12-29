package dev.gameplat.common.client.colorcards.screen;

import dev.gameplat.common.client.colorcards.screen.ColorCardsUiLayout.Button;
import dev.gameplat.common.client.colorcards.screen.ColorCardsUiLayout.ButtonKind;
import org.junit.Test;

import static org.junit.Assert.*;

public class ButtonMotionTest {
    @Test
    public void buttonEndsAtItsBevelAndDisabledButtonsStayStill() {
        var motion = new ButtonMotion();
        for (var kind : java.util.List.of(ButtonKind.CLEAR_SELECTION, ButtonKind.CONFIRM_PLAY,
                ButtonKind.ACCEPT_PENALTY, ButtonKind.CONFIRM_SKIP, ButtonKind.PASS_EMPTY)) {
            var button = new Button(kind, 120, 80, 78, 20, false);
            assertTrue(button.contains(121, 99));
            assertFalse(button.contains(121, 100));
            assertEquals(new ButtonMotion.Pose(1, 0, 0), motion.sample(button, true, true, 1000));
            assertEquals(new ButtonMotion.Pose(1, 0, 0), motion.sample(button, true, true, 1200));
        }
    }

    @Test
    public void instantReleaseStillShowsPressAndNoStateLeaksToNeighbor() {
        var motion = new ButtonMotion();
        var play = new Button(ButtonKind.CONFIRM_PLAY, 120, 80, 78, 20, true);
        var other = new Button(ButtonKind.CLEAR_SELECTION, 10, 80, 78, 20, true);
        assertEquals(1, motion.sample(play, true, false, 1000).scale(), 0);
        assertTrue(motion.sample(play, true, false, 1100).scale() > 1);
        assertFalse(play.contains(119, 82));
        motion.press(play, 1100);
        motion.release(1100);
        assertTrue(motion.sample(play, true, true, 1150).offset() > 0);
        assertEquals(0, motion.sample(other, false, false, 1150).offset(), 0);
        assertTrue(motion.sample(play, true, true, 1230).offset() < -1);
        assertEquals(-1, motion.sample(play, true, false, 1300).offset(), 0);
        assertTrue(motion.sample(play, true, true, 1500).pulse() > 0);
        assertEquals(0, motion.sample(play, true, false, 1500).pulse());
        motion.press(play, 1600);
        var replaced = new Button(ButtonKind.DRAW, 120, 80, 78, 20, true);
        assertEquals(0, motion.sample(replaced, false, false, 1610).offset(), 0);
        assertEquals(0, motion.sample(play, false, true, 2200).offset(), 0);
    }
}
