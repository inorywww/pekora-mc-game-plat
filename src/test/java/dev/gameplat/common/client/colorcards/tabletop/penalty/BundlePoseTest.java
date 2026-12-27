package dev.gameplat.common.client.colorcards.tabletop.penalty;

import dev.gameplat.common.client.colorcards.tabletop.layout.TabletopLayout;
import dev.gameplat.common.client.colorcards.tabletop.scene.TabletopScene.PenaltyEffect;
import dev.gameplat.common.client.colorcards.tabletop.scene.TabletopScene.PenaltyMotion;
import dev.gameplat.common.client.colorcards.tabletop.scene.TabletopScene.PenaltyPhase;
import net.minecraft.core.Direction;
import org.junit.Test;

import static dev.gameplat.common.client.colorcards.tabletop.scene.TabletopScene.PenaltyMotion.*;
import static dev.gameplat.engine.games.colorcards.card.CardColor.*;
import static org.junit.Assert.*;

public class BundlePoseTest {
    private final TabletopLayout layout = TabletopLayout.forFacing(Direction.NORTH);

    static PenaltyEffect effect(PenaltyMotion motion, float t, int from, int to, int amount, boolean showpiece) {
        int old = motion == LAUNCH ? 0 : motion == STACK ? amount - 2 : amount;
        var phase = motion == SNAP ? PenaltyPhase.ACCEPT : motion == PRESS ? PenaltyPhase.PRESS : PenaltyPhase.SEND;
        return new PenaltyEffect(phase, from, motion == SNAP ? from : to, old, amount,
                motion == SNAP ? amount : 0, motion == STACK, t, motion, BLUE, motion == STACK ? RED : BLUE, showpiece);
    }

    @Test
    public void initialBacksSpringFromCenterAndBindBeforeArrivingAtTheActualChair() {
        var action = effect(LAUNCH, 0, 1, 3, 4, false);
        var start = BundlePose.sample(layout, action, 0);
        var discard = layout.discard().anchor().base();
        assertEquals(discard.x, start.center().x, 0);
        assertEquals(discard.z, start.center().z, 0);
        assertEquals(0, start.size(), 0);
        assertEquals(0, start.bind(), 0);
        assertTrue(BundlePose.sample(layout, action, .25f).spread() > .9);
        assertEquals(1, BundlePose.sample(layout, action, .5f).bind(), 0);
        var arrived = BundlePose.sample(layout, action, 1);
        assertEquals(0, arrived.center().distanceTo(BundlePose.seat(layout, 3)), .00001);
        assertEquals(0, arrived.spread(), 0);
        assertEquals(1, arrived.size(), 0);
    }

    @Test
    public void impactFlipsTheCounterAsTheNewColorHitsAndDoesNotKeepShaking() {
        var before = effect(STACK, PenaltyEffect.IMPACT - .001f, 1, 3, 12, false);
        var after = effect(STACK, PenaltyEffect.IMPACT, 1, 3, 12, false);
        assertEquals(10, before.shownAmount());
        assertEquals(RED, before.shownColor());
        assertEquals(12, after.shownAmount());
        assertEquals(BLUE, after.shownColor());
        assertTrue(BundlePose.sample(layout, after, PenaltyEffect.IMPACT).flip() < .25f);
        assertEquals(0, BundlePose.sample(layout, effect(STACK, .36f, 1, 3, 6, false), .36f).tremor(), 0);
        assertTrue(BundlePose.sample(layout, after, .36f).tremor() > .3f);
        assertEquals(0, BundlePose.sample(layout, before, .29f).spread(), 0);
        var loose = BundlePose.sample(layout, after, .46f);
        assertTrue(loose.spread() > .3f);
        assertTrue(loose.bind() < .8f);
        var bound = BundlePose.sample(layout, after, .7f);
        assertEquals(0, bound.spread(), 0);
        assertEquals(1, bound.bind(), 0);
        var finalPose = BundlePose.sample(layout, after, 1);
        assertEquals(0, finalPose.tremor(), 0);
        assertEquals(1, finalPose.flip(), 0);
    }

    @Test
    public void squashHoldsAcrossTheEventBoundaryAndPassLeavesFromASpringboard() {
        for (int dst = 1; dst < 4; dst++) {
            var press = effect(PRESS, 1, 0, dst, 8, true);
            var reflect = effect(REFLECT, 0, 0, dst, 8, true);
            var pass = effect(PASS, .3f, 0, dst, 8, false);
            var wound = BundlePose.sample(layout, press, 1);
            assertEquals(wound, BundlePose.sample(layout, reflect, 0));
            assertEquals(1, wound.squash(), 0);
            var released = BundlePose.sample(layout, reflect, .5f);
            assertEquals(0, released.squash(), 0);
            var jump = BundlePose.sample(layout, pass, .65f);
            var midpoint = BundlePose.seat(layout, 0).lerp(BundlePose.seat(layout, dst), .5);
            assertTrue(jump.center().y > midpoint.y + .09);
            assertTrue(jump.center().distanceTo(midpoint) > .23);
            for (var action : new PenaltyEffect[]{pass, reflect}) {
                assertEquals(0, BundlePose.sample(layout, action, 1).center()
                        .distanceTo(BundlePose.seat(layout, dst)), .00001);
            }
        }
    }

    @Test
    public void acceptingBreaksTheBandAtTheHolderAndDisappearsWithoutReachingIntoStock() {
        var snap = effect(SNAP, 0, 1, 1, 12, true);
        assertEquals(0, BundlePose.sample(layout, snap, PenaltyEffect.BREAK - .001f).split(), 0);
        assertTrue(BundlePose.sample(layout, snap, PenaltyEffect.BREAK).split() > 0);
        assertTrue(BundlePose.sample(layout, snap, .32f).split() > 0);
        var end = BundlePose.sample(layout, snap, 1);
        assertEquals(0, end.alpha(), 0);
        assertEquals(BundlePose.seat(layout, 1).x, end.center().x, 0);
        assertEquals(BundlePose.seat(layout, 1).z, end.center().z, 0);
    }
}
