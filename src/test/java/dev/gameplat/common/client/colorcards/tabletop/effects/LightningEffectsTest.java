package dev.gameplat.common.client.colorcards.tabletop.effects;

import dev.gameplat.common.client.colorcards.tabletop.layout.TabletopLayout;
import dev.gameplat.common.client.colorcards.tabletop.scene.TabletopScene;
import dev.gameplat.common.client.colorcards.tabletop.scene.TabletopScene.StrikeOutcome;
import net.minecraft.core.Direction;
import org.junit.Test;

import static org.junit.Assert.*;

public class LightningEffectsTest {
    @Test
    public void shieldAndHandStrikeTargetsStaySeparatedOnAllSides() {
        for (var facing : Direction.Plane.HORIZONTAL) {
            var layout = TabletopLayout.forFacing(facing);
            for (int chair = 0; chair < 4; chair++) {
                var shield = LightningEffects.strikeTarget(layout,
                        new TabletopScene.LightningStrike(chair, StrikeOutcome.SHIELD_BLOCKED, 4, 0, 0.5f));
                var hand = LightningEffects.strikeTarget(layout,
                        new TabletopScene.LightningStrike(chair, StrikeOutcome.HAND_STRIKE, 4, 4, 0.5f));
                assertTrue("击盾点应高于手牌前方的落雷点", shield.y - hand.y > 0.25);
                assertTrue(shield.y < 1.70);
            }
        }
    }
}
