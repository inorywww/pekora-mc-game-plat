package dev.gameplat.common.client.colorcards.screen;

import dev.gameplat.common.client.colorcards.hand.CardHandLayout;
import org.junit.Test;

import static dev.gameplat.common.client.colorcards.input.CardInputMode.*;
import static org.junit.Assert.*;

public class DecisionPointerTest {
    @Test
    public void onlyLeavingFreeLookForVisibleCursorRequestsPlacement() {
        var pointer = new DecisionPointer();
        assertFalse(pointer.update(POINTER));
        assertFalse(pointer.update(FREE_LOOK));
        assertFalse(pointer.update(FREE_LOOK));
        assertTrue(pointer.update(POINTER));
        // 万能牌到选色、收到新倒计时和调整窗口都仍是 POINTER。
        assertFalse(pointer.update(POINTER));
        assertFalse(pointer.update(POINTER));
        assertFalse(pointer.update(FREE_LOOK));
        assertTrue(pointer.update(POINTER));
    }

    @Test
    public void focusAndInspectionDoNotRecenterVisibleCursor() {
        var pointer = new DecisionPointer();
        assertFalse(pointer.update(FREE_LOOK));
        assertFalse(pointer.update(VANILLA));
        assertFalse(pointer.update(POINTER));
        assertFalse(pointer.update(FREE_LOOK));
        assertTrue(pointer.update(INSPECT));
        assertFalse(pointer.update(INSPECT));
        assertFalse(pointer.update(POINTER));
    }

    @Test
    public void landingClearsButtonsLiftedHandAndModalsAtDifferentScales() {
        for (int scale = 1; scale <= 4; scale++) {
            for (int pixels : new int[]{960, 1081, 1440, 2160}) {
                int height = (pixels + scale - 1) / scale;
                int width = (pixels * 16 / 9 + scale - 1) / scale;
                int base = CardHandLayout.baseY(height);
                int y = DecisionPointer.safeY(width, height, 0, false);
                assertTrue(y >= ColorCardsUiLayout.actionBarY(base) + ColorCardsUiLayout.BUTTON_HEIGHT + 5);
                assertTrue(y <= base - CardHandLayout.SELECTED_LIFT - CardHandLayout.HOVER_LIFT);
                assertTrue(DecisionPointer.safeY(width, height, 0, true)
                        < ColorCardsUiLayout.confirmBox(width, height).top());
                for (int seats = 2; seats <= 4; seats++) {
                    int resultY = DecisionPointer.safeY(width, height, seats, false);
                    assertTrue(resultY >= 0 && resultY < ColorCardsUiLayout.settlementBox(width, height, seats).top());
                }
            }
        }
    }

    @Test
    public void shortWindowAvoidsOverlappingHandAndControls() {
        int y = DecisionPointer.safeY(240, 135, 0, false);
        int base = CardHandLayout.baseY(135);
        assertTrue(y >= 0 && y < ColorCardsUiLayout.actionBarY(base));
        assertTrue(y < base - CardHandLayout.SELECTED_LIFT);
    }
}
