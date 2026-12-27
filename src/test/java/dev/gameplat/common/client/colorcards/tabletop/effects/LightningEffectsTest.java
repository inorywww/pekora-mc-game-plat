package dev.gameplat.common.client.colorcards.tabletop.effects;

import dev.gameplat.common.client.colorcards.tabletop.layout.TabletopLayout;
import dev.gameplat.common.client.colorcards.tabletop.scene.TabletopScene;
import dev.gameplat.common.client.colorcards.tabletop.scene.TabletopScene.StrikeOutcome;
import net.minecraft.core.Direction;
import org.junit.Test;

import static org.junit.Assert.*;

public class LightningEffectsTest {
    @Test
    public void loweredGazeKeepsTheBoltTipJustAboveTheActualTrayWithoutMovingUncoveredTargets() {
        for (float fov : new float[]{60, 70, 80, 90}) {
            float projection = (float) (1 / Math.tan(Math.toRadians(fov / 2)));
            for (float pitch : new float[]{9.8f, 15, 18.5f, 32}) {
                double lift = LightningEffects.lift(1.2225, .616, pitch, projection, .60f);
                double angle = Math.atan((.616 - lift) / 1.2225) - Math.toRadians(pitch);
                assertTrue(.5 + .5 * projection * Math.tan(angle) <= .58001);
                if (pitch == 32) assertEquals(0, lift, 0);
            }
        }
        assertEquals(0, LightningEffects.lift(-1, .6, 15, 1, .55f), 0);
        assertEquals(0, LightningEffects.lift(1.2, .6, 15, 1, 1), 0);
    }

    @Test
    public void shieldAndHandStrikeTargetsStaySeparatedOnAllSides() {
        for (var facing : Direction.Plane.HORIZONTAL) {
            var layout = TabletopLayout.forFacing(facing);
            for (int chair = 0; chair < 4; chair++) {
                var shield = LightningEffects.strikeTarget(layout,
                        new TabletopScene.LightningStrike(chair, StrikeOutcome.SHIELD_BLOCKED, 4, 0, 0.5f, false));
                var hand = LightningEffects.strikeTarget(layout,
                        new TabletopScene.LightningStrike(chair, StrikeOutcome.HAND_STRIKE, 4, 4, 0.5f, false));
                assertEquals(layout.hand(chair).offset(0, .16, .04), hand);
                assertEquals(layout.hand(chair).offset(0, .24, .40), shield);
                assertTrue("旧盾在桌面上方截住闪电", shield.y - hand.y > .25);
                assertTrue(shield.y < 1.70);
                assertEquals(hand, LightningEffects.strikeTarget(layout,
                        new TabletopScene.LightningStrike(chair, StrikeOutcome.HAND_STRIKE, 8, 5, 0, true)));
            }
        }
    }
}
