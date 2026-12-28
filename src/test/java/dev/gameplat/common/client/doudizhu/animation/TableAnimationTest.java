package dev.gameplat.common.client.doudizhu.animation;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.gameplat.common.client.doudizhu.PokerMotion;
import dev.gameplat.common.client.doudizhu.PokerMotion.Kind;
import dev.gameplat.engine.games.doudizhu.cards.PokerCard;
import dev.gameplat.engine.games.doudizhu.round.RoundTiming;
import dev.gameplat.engine.games.doudizhu.round.Settlement.Spring;
import org.joml.Vector3f;
import org.junit.Test;

import java.util.List;
import java.util.Optional;

import static dev.gameplat.engine.games.doudizhu.cards.PokerCard.fromId;
import static org.junit.Assert.*;

public class TableAnimationTest {
    private static final PokerCard HIGH = fromId("spades_k");
    private static final PokerCard LOW = fromId("clubs_3");

    private static TableAnimation frame(Kind kind, int elapsed, int duration, List<PokerCard> cards) {
        return TableAnimation.sample(Optional.of(new PokerMotion(kind, 1, cards, Spring.NONE, 1000, duration)),
                1000 + elapsed);
    }

    private static Vector3f center(PoseStack pose) {
        return pose.last().pose().transformPosition(new Vector3f());
    }

    @Test
    public void shuffleSeparatesTwoStacksAndFourPacketsGrowHandsBeforeTheDecision() {
        var shuffle = frame(Kind.DEAL, 200, RoundTiming.DEAL_MS, List.of());
        var left = new PoseStack();
        var right = new PoseStack();
        shuffle.shuffle(left, 0);
        shuffle.shuffle(right, 1);
        assertTrue(center(left).x < -.1 && center(right).x > .1);
        assertEquals(0, shuffle.arrived(10));
        int[] visible = {3, 5, 8, 10};
        for (int i = 0; i < TableAnimation.DEAL.batches(); i++) {
            int start = 400 + 360 * i;
            var flying = frame(Kind.DEAL, start + 150, RoundTiming.DEAL_MS, List.of());
            assertEquals(.5f, flying.batch(i), 1e-5f);
            assertEquals(i == 0 ? 0 : visible[i - 1], flying.arrived(10));
            assertEquals(0, flying.arrived(0));
            var landing = frame(Kind.DEAL, start + 299, RoundTiming.DEAL_MS, List.of());
            assertEquals(flying.arrived(10), landing.arrived(10));
            var arrived = frame(Kind.DEAL, start + 300, RoundTiming.DEAL_MS, List.of());
            assertEquals(visible[i], arrived.arrived(10));
        }
        float previous = 0;
        for (int chair = 0; chair < 4; chair++) {
            for (int layer = 0; layer < 3; layer++) {
                var pose = new PoseStack();
                shuffle.deal(pose, .1f, chair, layer);
                var p = center(pose);
                assertTrue(p.z > previous);
                previous = p.z;
            }
        }
        assertNull(frame(Kind.DEAL, RoundTiming.DEAL_MS, RoundTiming.DEAL_MS, List.of()).kind());
    }

    @Test
    public void allBottomCardsFlipInSequenceWithoutDippingThroughTheCloth() {
        for (int i = 0; i < 3; i++) {
            int firstFace = -1;
            for (int elapsed = 0; elapsed < 2700; elapsed += 10) {
                var pose = new PoseStack();
                frame(Kind.REVEAL, elapsed, 3000, List.of()).bottom(pose, i, 0);
                var matrix = pose.last().pose();
                if (firstFace < 0 && matrix.transformDirection(new Vector3f(0, 0, 1)).z > 0) firstFace = elapsed;
                for (float side : new float[]{-.085f, .085f}) {
                    assertTrue(matrix.transformPosition(new Vector3f(side, 0, 0)).z >= -1e-6);
                }
                if (elapsed <= 2100) {
                    assertEquals((i - 1) * .216, center(pose).x, 1e-6);
                    assertEquals(0, center(pose).y, 1e-6);
                }
                if (elapsed >= 1050 && elapsed <= 2100) {
                    assertEquals(0, center(pose).z, 1e-6);
                    assertEquals(1, matrix.transformDirection(new Vector3f(0, 0, 1)).z, 1e-6);
                }
            }
            assertEquals(230 + i * 300, firstFace);
        }
    }

    @Test
    public void movingCrownStartsAtPreviousSeatAndDecliningDoesNotMoveIt() {
        var start = frame(Kind.BID, 0, 1000, List.of());
        var pose = new PoseStack();
        start.crown(pose, 0, 1);
        assertEquals(.68, center(pose).x, 1e-6);
        assertEquals(0, center(pose).y, 1e-6);
        for (var step : List.of(start, frame(Kind.BID, 345, 1000, List.of()))) {
            var held = new PoseStack();
            step.crown(held, 1, 1);
            assertEquals(-.68, center(held).y, 1e-6);
            assertEquals(.018, center(held).z, 1e-6);
        }
        var moving = new PoseStack();
        frame(Kind.BID, 345, 1000, List.of()).crown(moving, 0, 1);
        assertTrue(center(moving).z > .23);
        assertTrue(TableAnimation.pop(.25f) > 1);
        assertTrue(TableAnimation.pop(1) < .05);
    }

    private static Vector3f card(TableAnimation frame, int id, PokerCard card) {
        var pose = new PoseStack();
        frame.card(pose, id, card, 0, 1, 0);
        return center(pose);
    }

    @Test
    public void slideAffectsOnlyActorAndFourAttachmentsStayDown() {
        var play = frame(Kind.PLAY, 0, 1000, List.of(HIGH));
        assertTrue(card(play, 1, HIGH).y < -.8);
        assertEquals(0, card(play, 2, HIGH).y, 1e-6);
        assertEquals(0, card(frame(Kind.PLAY, 200, 1000, List.of(HIGH)), 1, HIGH).y, 1e-6);
        for (var extras : List.of(List.of(LOW, fromId("spades_3")),
                List.of(LOW, fromId("spades_3"), fromId("hearts_9"), fromId("clubs_9")))) {
            var cards = new java.util.ArrayList<>(extras);
            cards.addAll(List.of(HIGH, fromId("hearts_k"), fromId("clubs_k"), fromId("diamonds_k")));
            var raised = frame(Kind.PLAY, 620, 1000, cards);
            for (var c : cards) {
                if (extras.contains(c)) assertEquals(0, card(raised, 1, c).z, 1e-6);
                else assertTrue(card(raised, 1, c).z > .06);
            }
        }
    }

    @Test
    public void rocketJumpsAndLandsWithinEitherNormalOrFinalWindow() {
        var rocket = List.of(fromId("big_joker"), fromId("small_joker"));
        for (int duration : List.of(2500, 1500)) {
            var flight = frame(Kind.PLAY, duration / 4, duration, rocket);
            assertTrue(card(flight, 1, rocket.get(0)).z > .30f);
            var landed = frame(Kind.PLAY, duration / 2, duration, rocket);
            assertEquals(0, card(landed, 1, rocket.get(0)).z, 1e-6);
            assertNull(frame(Kind.PLAY, duration, duration, rocket).kind());
        }
    }

    @Test
    public void clearPilesOnlyOldCards() {
        var cards = List.of(LOW, HIGH);
        var clear = frame(Kind.CLEAR, 245, 280, cards);
        assertEquals(List.of(HIGH, LOW), clear.gathered());
        var gather = new PoseStack();
        var idle = new PoseStack();
        clear.card(gather, 1, HIGH, 1, 2, 0);
        clear.card(idle, 0, HIGH, 1, 2, 0);
        assertTrue(center(gather).x < .02);
        assertEquals(TableAnimation.spacing(2) / 2, center(idle).x, 1e-6);
        assertTrue(frame(Kind.CLEAR, 280, 280, cards).gathered().isEmpty());
    }
}
