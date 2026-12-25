package dev.gameplat.common.client.doudizhu;

import net.minecraft.core.Direction;
import org.junit.Test;

import static org.junit.Assert.*;

public class DoudizhuRendererTest {
    @Test
    public void facingUsesAllFourPhysicalChairsWithoutCompressingTheGap() {
        for (Direction front : Direction.Plane.HORIZONTAL) {
            var side = front;
            for (int chair = 0; chair < 4; chair++) {
                assertEquals(side, DoudizhuRenderer.outward(front, chair));
                side = side.getClockWise();
            }
        }
    }

    @Test
    public void twentyCardsStayWithinOneSideAwayFromOtherHandsAndBottom() {
        for (int n = 1; n <= 20; n++) {
            for (int i = 0; i < n; i++) {
                var slot = DoudizhuRenderer.slot(n, i);
                assertTrue(Math.abs(slot.x()) + .062 < .7);
                assertTrue(-slot.y() - .096 > .7 && -slot.y() + .096 < 1.35);
                if (i % 10 != 0) {
                    assertTrue(slot.x() - DoudizhuRenderer.slot(n, i - 1).x() > .124);
                }
            }
        }
    }
}
