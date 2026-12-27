package dev.gameplat.common.client.colorcards.tabletop.wheel;

import dev.gameplat.engine.games.colorcards.card.CardColor;
import dev.gameplat.engine.games.colorcards.rules.Wheel;
import dev.gameplat.engine.games.colorcards.view.PublicWheel;
import dev.gameplat.engine.games.colorcards.view.PublicWheel.Stage;
import org.junit.Test;

import static org.junit.Assert.*;

public class WheelMotionTest {
    @Test
    public void cardLandsBeforeSpinAndTheLastSecondSlowsWithoutGuessingAResult() {
        assertEquals(0, WheelMotion.sample(spin(300)).scale(), 0);
        assertEquals(1, WheelMotion.sample(spin(520)).scale(), 0);
        assertEquals(630, WheelMotion.rotationDegrees(1000), 0);
        assertEquals(1080, WheelMotion.rotationDegrees(2000), 0);
        float last = 0;
        float speed = 45;
        for (int time = 350; time <= 2000; time += 50) {
            var frame = WheelMotion.sample(spin(time));
            assertFalse(frame.revealed());
            float next = frame.rotation() - last;
            assertTrue(next > 0);
            if (time <= 1000) assertEquals(45, next, .001);
            else assertTrue(next < speed);
            speed = next;
            last = frame.rotation();
        }
        assertEquals(1, WheelMotion.sample(spin(1500)).clarity(), 0);
        assertEquals(0, WheelMotion.sample(spin(2000)).clarity(), 0);
    }

    @Test
    public void allEightStopsUseTheActualSectorEvenForRepeatedAmounts() {
        var lastSpin = WheelMotion.sample(spin(2000));
        for (int sector = 0; sector < Wheel.SECTORS; sector++) {
            var first = WheelMotion.sample(deal(sector, 0));
            assertTrue(first.revealed());
            assertEquals(sector, first.sector());
            for (int i = 0; i < Wheel.SECTORS; i++) {
                // 揭晓时允许改变数字，所有辐条和铆钉都应原地停稳。
                assertEquals(lastSpin.angle(i), first.angle((sector + i) % Wheel.SECTORS), 0);
            }
            var result = deal(sector, 25);
            var frame = WheelMotion.sample(result);
            assertEquals(Wheel.amount(sector) == 8, frame.shake() != 0);
            assertEquals(0, WheelMotion.sample(result.withElapsed(320)).shake(), 0);
            assertEquals(frame, WheelMotion.sample(result));
            assertEquals(1, WheelMotion.sample(result.withElapsed(850)).scale(), 0);
            var held = WheelMotion.sample(result.withElapsed(1350));
            assertEquals(1, held.scale(), 0);
            assertEquals(sector, held.sector());
            assertEquals(held, WheelMotion.sample(result.withElapsed(1000)));
            assertEquals(.5, WheelMotion.sample(result.withElapsed(1425)).scale(), .001);
            assertEquals(0, WheelMotion.sample(result.withElapsed(1500)).scale(), 0);
        }
        assertEquals(0xFFB6FF9A, WheelFace.accent(0));
        assertEquals(0xFFFFF6DE, WheelFace.accent(2));
        assertEquals(0xFFFFDD3E, WheelFace.accent(4));
        assertEquals(0xFFFF5B48, WheelFace.accent(8));
    }

    @Test
    public void pointerKicksOncePerRivetThenLocksAndOnlyEightCompressesTheRim() {
        int before = 0;
        for (int ms = 0; ms <= 2000; ms++) {
            var frame = WheelMotion.sample(spin(ms));
            int count = WheelMotion.crossed(ms);
            if (count > before) {
                assertEquals(before + 1, count);
                assertTrue(frame.kick() > .98f);
            }
            before = count;
            assertFalse(frame.jackpot());
            assertEquals(1, frame.squash(), 0);
        }
        assertEquals(24, before);
        assertEquals(0, WheelMotion.sample(spin(2000)).kick(), 0);
        assertTrue(WheelMotion.sample(spin(340)).tilt() > 0);
        assertTrue(WheelMotion.sample(spin(485)).tilt() < 0);
        for (int i = 0; i < Wheel.SECTORS; i++) {
            var locked = WheelMotion.sample(deal(i, 125));
            assertEquals(0, locked.kick(), 0);
            assertEquals(Wheel.amount(i) == 8, locked.squash() < 1);
            assertEquals(1, WheelMotion.sample(deal(i, 620)).scatter(), 0);
        }
    }

    @Test
    public void transferAndLightningPhasesLeaveTheTableClear() {
        var pass = new PublicWheel(7, 0, 2, Stage.PASS, 0, 3, 2, CardColor.NONE);
        var storm = new PublicWheel(7, 0, 2, Stage.SODA, 500, 3, 2, CardColor.RED);
        assertTrue(WheelMotion.replacesLabels(spin(900)));
        assertTrue(WheelMotion.replacesLabels(deal(0, 400)));
        assertFalse(WheelMotion.replacesLabels(pass));
        assertFalse(WheelMotion.replacesLabels(storm));
        assertEquals(WheelMotion.Frame.HIDDEN, WheelMotion.sample(pass));
        assertEquals(WheelMotion.Frame.HIDDEN, WheelMotion.sample(storm));
    }

    private static PublicWheel spin(int ms) {
        return new PublicWheel(7, 0, 2, Stage.SPIN, ms, -1, 0, CardColor.NONE);
    }

    private static PublicWheel deal(int sector, int ms) {
        return new PublicWheel(7, 0, 2, Stage.DEAL, ms, sector, 0, CardColor.NONE);
    }
}
