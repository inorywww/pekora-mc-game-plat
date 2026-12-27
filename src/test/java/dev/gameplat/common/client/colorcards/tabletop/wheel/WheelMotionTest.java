package dev.gameplat.common.client.colorcards.tabletop.wheel;

import dev.gameplat.engine.games.colorcards.card.CardColor;
import dev.gameplat.engine.games.colorcards.rules.Wheel;
import dev.gameplat.engine.games.colorcards.view.PublicWheel;
import dev.gameplat.engine.games.colorcards.view.PublicWheel.Stage;
import org.junit.Test;

import static org.junit.Assert.*;

public class WheelMotionTest {
    @Test
    public void everySectorBrakesContinuouslyWithoutShowingAPrizeOrLosingTheFace() {
        assertEquals(0, WheelMotion.sample(spin(300)).scale(), 0);
        assertEquals(1, WheelMotion.sample(spin(520)).scale(), 0);
        var last = WheelMotion.sample(spin(2000));
        assertEquals(1080, last.rotation(), 0);
        for (int sector = 0; sector < Wheel.SECTORS; sector++) {
            assertEquals(last, WheelMotion.sample(brake(sector, 0)));
            float previous = last.rotation();
            float speed = previous - WheelMotion.sample(spin(1980)).rotation();
            for (int ms = 20; ms <= 1000; ms += 20) {
                var frame = WheelMotion.sample(brake(sector, ms));
                float distance = frame.rotation() - previous;
                assertTrue(distance >= 0 && distance <= speed + .001f);
                assertFalse(frame.revealed());
                assertEquals(1, frame.scale(), 0);
                previous = frame.rotation();
                speed = distance;
            }
            assertTrue(speed < .7f);
            assertEquals(0, WheelMotion.sample(brake(sector, 1000)).angle(sector), 0);
        }
    }

    @Test
    public void allEightStopsUseTheActualSectorEvenForRepeatedAmounts() {
        for (int sector = 0; sector < Wheel.SECTORS; sector++) {
            var lastSpin = WheelMotion.sample(brake(sector, 1000));
            var first = WheelMotion.sample(deal(sector, 0));
            assertTrue(first.revealed());
            assertEquals(sector, first.sector());
            for (int i = 0; i < Wheel.SECTORS; i++) {
                // 每格数字、底色、铆钉和辐条在揭晓前后保持同一个角度。
                assertEquals(lastSpin.angle(i), first.angle(i), 0);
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
            int count = WheelMotion.crossed(spin(ms));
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

    private static PublicWheel brake(int sector, int ms) {
        return new PublicWheel(7, 0, 2, Stage.BRAKE, ms, sector, 0, CardColor.NONE);
    }

    private static PublicWheel deal(int sector, int ms) {
        return new PublicWheel(7, 0, 2, Stage.DEAL, ms, sector, 0, CardColor.NONE);
    }
}
