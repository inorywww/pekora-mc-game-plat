package dev.gameplat.common.client.colorcards.tabletop.lightning;

import dev.gameplat.common.client.colorcards.tabletop.layout.TabletopLayout;
import dev.gameplat.common.client.colorcards.tabletop.scene.TabletopScene;
import dev.gameplat.common.client.colorcards.tabletop.scene.TabletopScene.LightningCheck;
import dev.gameplat.common.client.colorcards.tabletop.scene.TabletopScene.LightningPhase;
import dev.gameplat.common.client.colorcards.tabletop.scene.TabletopScene.LightningState;
import dev.gameplat.common.client.colorcards.tabletop.style.LightningStyle;
import dev.gameplat.engine.games.colorcards.rules.ColorCards;
import net.minecraft.core.Direction;
import org.junit.Test;

import static org.junit.Assert.*;

public class StormFrameTest {
    @Test
    public void everyPowerGrowsFromTheSameTableRelativeBaseAndJoinsTheStrike() {
        var table = TabletopLayout.forFacing(Direction.NORTH);
        for (int chair = 0; chair < ColorCards.CHAIRS.size(); chair++) {
            for (int power = 2; power <= 8; power++) {
                var state = new LightningState(LightningPhase.HELD, chair, -1, true, power, false, 0, false);
                var idle = StormFrame.sample(table, state, null, null, false, 0);
                assertEquals(3.01, idle.cloud().y - table.discard().anchor().base().y, 1e-6);
                var check = new LightningCheck(chair, power, true, 1);
                var charged = StormFrame.sample(table, state, check, null, false, 1800);
                var hit = new TabletopScene.LightningStrike(chair, TabletopScene.StrikeOutcome.HAND_STRIKE,
                        power, power, 0, true);
                var strike = StormFrame.sample(table, null, null, hit, false, 1800);
                assertEquals(charged.cloud(), strike.cloud());
                assertEquals(charged.foot(), strike.foot());
            }
        }
    }

    @Test
    public void releasedCloudGrowsWithoutDroppingBackAtTheCap() {
        var layout = TabletopLayout.forFacing(Direction.NORTH);
        for (int initial = 2; initial <= 8; initial++) {
            int power = Math.min(initial + 1, 8);
            var state = new LightningState(LightningPhase.HELD, 2, -1, true, power, false, 0, false);
            double width = LightningStyle.of(initial).width();
            for (int step = 0; step <= 50; step++) {
                var check = new LightningCheck(2, power, false, .5f + step / 100f, initial);
                var frame = StormFrame.sample(layout, state, check, null, false, 10);
                assertEquals(power, frame.style().power());
                assertEquals(0, frame.trail(), 0);
                assertTrue(frame.style().width() >= width);
                assertTrue(frame.style().width() - width < .06);
                width = frame.style().width();
            }
            assertEquals(state.style().width(), width, .0001);
        }
    }

    @Test
    public void cloudShadowAndTrailingArcFollowTheSameSignedPathForEverySeat() {
        for (var facing : Direction.Plane.HORIZONTAL) {
            var layout = TabletopLayout.forFacing(facing);
            var center = layout.discard().anchor().base();
            for (int source = 0; source < 8; source++) {
                for (int distance = 1; distance < 8; distance++) {
                    for (int direction : new int[]{-1, 1}) {
                        int target = ColorCards.CHAIRS.at(Math.floorMod(ColorCards.CHAIRS.rank(source) + direction * distance, 8));
                        var start = pass(layout, source, target, direction, 0);
                        var mid = pass(layout, source, target, direction, .5f);
                        var end = pass(layout, source, target, direction, 1);
                        assertEquals(0, start.trail(), 0);
                        assertEquals(0, end.trail(), 0);
                        assertEquals(direction * distance * Math.PI / 4, end.angle() - start.angle(), .0001);
                        assertTrue(direction * mid.trail() > 0);
                        assertTrue(direction * (mid.angle() - mid.trail() - start.angle()) > 0);
                        double radius = distance == 1 ? (layout.chairDistance(source) + layout.chairDistance(target)) / 2 : 2;
                        assertEquals(radius, mid.cloud().subtract(center).horizontalDistance(), .0001);
                        var foot = mid.foot().subtract(center);
                        var cloud = mid.cloud().subtract(center);
                        assertEquals(0, foot.cross(cloud).y, .0001);
                        var hand = layout.hand(target);
                        var chair = hand.outward().scale(layout.chairDistance(target));
                        assertEquals(chair.x, end.cloud().x - center.x, .0001);
                        assertEquals(chair.z, end.cloud().z - center.z, .0001);
                        assertEquals(0, hand.offset(0, .16, .009).distanceTo(end.foot()), .0001);
                        var held = new LightningState(LightningPhase.HELD, target, -1, true, 8, false, 0, false);
                        var waiting = StormFrame.sample(layout, held, null, null, false, 0);
                        assertEquals(0, waiting.cloud().distanceTo(end.cloud()), .0001);
                    }
                }
            }
        }
    }

    private static StormFrame pass(TabletopLayout layout, int source, int target, int direction, float time) {
        var state = new LightningState(LightningPhase.PASSING, source, target, direction > 0, 8, false, time, false);
        return StormFrame.sample(layout, state, null, null, false, 0);
    }
}
