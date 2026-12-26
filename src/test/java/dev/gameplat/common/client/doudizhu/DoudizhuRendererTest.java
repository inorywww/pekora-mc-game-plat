package dev.gameplat.common.client.doudizhu;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.gameplat.common.client.doudizhu.DoudizhuRenderer.Bottom;
import dev.gameplat.common.client.doudizhu.animation.TableAnimation;
import dev.gameplat.common.game.doudizhu.network.DoudizhuBoard;
import dev.gameplat.common.game.doudizhu.network.DoudizhuView;
import dev.gameplat.engine.games.doudizhu.cards.PokerCard;
import dev.gameplat.engine.games.doudizhu.round.Settlement.Spring;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import org.joml.Vector3f;
import org.junit.Test;

import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static dev.gameplat.common.client.doudizhu.PokerSurfaces.WIDTH;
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

    private static DoudizhuBoard board(String phase, int chair, boolean paused) {
        var lord = new DoudizhuBoard.Seat(1, chair, "B", 20, false, false, -1,
                "", List.of(), false, "SEATED");
        return new DoudizhuBoard(ResourceLocation.tryParse("minecraft:overworld"), BlockPos.ZERO,
                new UUID(0, 1), new UUID(0, 2), phase, paused, 0, 1, -1, 1, 0,
                "LANDLORD".equals(phase) ? List.of() : PokerCard.deck().subList(0, 3), List.of(), List.of(lord));
    }

    private static Bottom bottom(PokerTabletop scene, long now) {
        return DoudizhuRenderer.bottomState(scene, TableAnimation.sample(scene.motion(), now));
    }

    @Test
    public void bottomLeavesTheTableOnceAndReconnectOnlyShowsTheCurrentPhase() {
        var hidden = new PokerTabletop(null, board("LANDLORD", 3, false), 0);
        assertEquals(Bottom.BACKS, bottom(hidden, 0));
        var reveal = new PokerTabletop(hidden, board("REVEAL", 3, false), 0);
        assertEquals(Bottom.FACES, bottom(reveal, 2699));
        assertEquals(Bottom.NONE, bottom(reveal, 2700));
        assertEquals(Bottom.NONE, bottom(reveal, 3000));
        var paused = new PokerTabletop(reveal, board("REVEAL", 3, true), 1800);
        var resumed = new PokerTabletop(paused, reveal.board(), 2000);
        var joined = new PokerTabletop(null, reveal.board(), 2000);
        for (var scene : List.of(paused, resumed, joined)) {
            assertTrue(scene.motion().isEmpty());
            assertEquals(Bottom.FACES, bottom(scene, 2000));
        }
        for (String phase : List.of("DOUBLE", "SHOW_DOUBLES", "LEAD", "FOLLOW", "FINISH", "SETTLED")) {
            var next = board(phase, 3, false);
            assertEquals(Bottom.NONE, bottom(new PokerTabletop(resumed, next, 2200), 2200));
            assertEquals(Bottom.NONE, bottom(new PokerTabletop(null, next, 2200), 2200));
        }
    }

    @Test
    public void revealedCardsConvergeOnThePhysicalLandlordChairForEveryFacing() {
        for (int chair = 0; chair < 4; chair++) {
            var before = new PokerTabletop(null, board("LANDLORD", chair, false), 0);
            var scene = new PokerTabletop(before, board("REVEAL", chair, false), 0);
            int target = DoudizhuRenderer.landlordChair(scene.board());
            assertEquals(chair, target);
            for (Direction front : Direction.Plane.HORIZONTAL) {
                var outward = DoudizhuRenderer.outward(front, target);
                float lastHeight = 0;
                for (int i = 0; i < 3; i++) {
                    var pose = new PoseStack();
                    DoudizhuRenderer.orient(pose, front);
                    pose.mulPose(Axis.XP.rotationDegrees(-90));
                    TableAnimation.sample(scene.motion(), 2699).bottom(pose, i, target);
                    var landed = pose.last().pose().transformPosition(new Vector3f());
                    assertEquals(1.08 * outward.getStepX(), landed.x, .001);
                    assertEquals(1.08 * outward.getStepZ(), landed.z, .001);
                    assertTrue(landed.y > lastHeight);
                    lastHeight = landed.y;
                }
            }
        }
    }

    private static DoudizhuBoard event(String phase, String bid, int doubled) {
        var a = new DoudizhuBoard.Seat(1, 3, "TableB", 16, false, true, doubled,
                bid, List.of(), false, "SEATED");
        var b = new DoudizhuBoard.Seat(2, 2, "TableC", 7, false, false, doubled,
                "", List.of(), false, "AWAY");
        var c = new DoudizhuBoard.Seat(3, 1, "TableA", 17, false, false, doubled,
                "", List.of(), false, "SEATED");
        boolean bidding = phase.equals("CALL") || phase.equals("SHOW_BID");
        return new DoudizhuBoard(ResourceLocation.tryParse("minecraft:overworld"), BlockPos.ZERO,
                new UUID(0, 1), new UUID(0, 2), phase, false, 0, bidding ? -1 : 1, 1, 4, 0,
                List.of(), List.of(), List.of(a, b, c));
    }

    private static Optional<DoudizhuRenderer.Bubble> cue(PokerTabletop scene, int index, long now) {
        return DoudizhuRenderer.feedback(scene, scene.board().seats().get(index),
                TableAnimation.sample(scene.motion(), now), now);
    }

    @Test
    public void onlyTheBiddingSeatGetsBriefTextWithoutItsNameCountOrMultiplier() {
        var call = new PokerTabletop(null, event("CALL", "", -1), 0);
        var show = new PokerTabletop(call, event("SHOW_BID", "CALL", -1), 100);
        assertEquals(MatchHud.text("CALL"), cue(show, 0, 1099).orElseThrow().label());
        assertTrue(cue(show, 1, 1099).isEmpty());
        assertTrue(cue(show, 0, 1100).isEmpty());
        var lord = new PokerTabletop(show, event("LANDLORD", "CALL", -1), 1100);
        assertEquals(MatchHud.text("landlord"), cue(lord, 0, 1101).orElseThrow().label());
        assertTrue(cue(lord, 0, 2100).isEmpty());
    }

    @Test
    public void secretChoicesStaySilentAndPublicMultipliersExpireEvenOnRefreshOrReconnect() {
        var choosing = new PokerTabletop(null, event("DOUBLE", "CALL", -1), 0);
        var show = new PokerTabletop(choosing, event("SHOW_DOUBLES", "CALL", 2), 500);
        var refreshed = new PokerTabletop(show, show.board(), 1500);
        var joined = new PokerTabletop(null, show.board(), 1500);
        var lead = new PokerTabletop(show, event("LEAD", "CALL", 2), 2500);
        for (int i = 0; i < 3; i++) {
            assertTrue(cue(choosing, i, 200).isEmpty());
            assertEquals("×2", cue(refreshed, i, 2499).orElseThrow().label().getString());
            assertTrue(cue(refreshed, i, 2500).isEmpty());
            assertTrue(cue(joined, i, 1600).isEmpty());
            assertTrue(cue(lead, i, 2501).isEmpty());
        }
    }

    @Test
    public void longestCombinationsLeaveAllCornerLabelsVisibleAcrossTheCenter() {
        var still = TableAnimation.sample(Optional.empty(), 0);
        for (int n = 1; n <= 20; n++) {
            Vector3f previous = null;
            for (int i = 0; i < n; i++) {
                var pose = new PoseStack();
                still.card(pose, 1, PokerCard.deck().get(i), i, n, 0);
                var matrix = pose.last().pose();
                float w = matrix.transformDirection(new Vector3f(WIDTH, 0, 0)).length();
                var pos = matrix.transformPosition(new Vector3f());
                assertEquals(0, pos.y, 0);
                assertEquals((i - (n - 1) * .5f) * TableAnimation.spacing(n), pos.x, 1e-6);
                assertTrue(Math.abs(pos.x) + w / 2 < .95);
                if (previous != null) {
                    assertTrue(pos.z > previous.z);
                    assertTrue(pos.x - previous.x >= w * 20 / 64);
                }
                previous = pos;
            }
        }
    }

    @Test
    public void cardsTravelFromThePhysicalSeatButReadUprightForEveryViewer() {
        var board = event("FOLLOW", "", 1);
        var card = PokerCard.deck().get(0);
        for (Direction front : Direction.Plane.HORIZONTAL) {
            assertEquals(3, DoudizhuRenderer.viewerChair(board, 1, front, 0, 0));
            for (int viewer = 0; viewer < 4; viewer++) {
                var side = DoudizhuRenderer.outward(front, viewer);
                assertEquals(viewer, DoudizhuRenderer.viewerChair(board, -1, front, side.getStepX(), side.getStepZ()));
                for (int actor = 0; actor < 4; actor++) {
                    var source = DoudizhuRenderer.outward(front, actor);
                    var motion = new PokerMotion(PokerMotion.Kind.PLAY, 7, List.of(card),
                            Spring.NONE, 0, 1000);
                    for (int t : List.of(0, 200)) {
                        var pose = new PoseStack();
                        DoudizhuRenderer.orient(pose, side);
                        pose.mulPose(Axis.XP.rotationDegrees(-90));
                        TableAnimation.sample(Optional.of(motion), t).card(pose, 7, card, 0, 1,
                                Math.floorMod(actor - viewer, 4));
                        var matrix = pose.last().pose();
                        var pos = matrix.transformPosition(new Vector3f());
                        var bottom = matrix.transformDirection(new Vector3f(0, -1, 0)).normalize();
                        assertEquals(side.getStepX(), bottom.x, 1e-6);
                        assertEquals(side.getStepZ(), bottom.z, 1e-6);
                        assertEquals(t == 0 ? source.getStepX() * .86 : 0, pos.x, 1e-6);
                        assertEquals(t == 0 ? source.getStepZ() * .86 : 0, pos.z, 1e-6);
                    }
                }
            }
        }
    }

    @Test
    public void tenBacksRepresentUpToTwentyCardsWithoutChangingPublicCountOrShowingOwnHand() {
        for (int count = 0; count <= 20; count++) {
            var seat = new DoudizhuBoard.Seat(1, 3, "B", count, false, false, -1,
                    "", List.of(), false, "SEATED");
            assertTrue(DoudizhuRenderer.fan(seat, 1).isEmpty());
            assertEquals(Math.min(count, 10), DoudizhuRenderer.fan(seat, -1).size());
            assertEquals(Math.min(count, 10), DoudizhuRenderer.fan(seat, 2).size());
            assertEquals(count, seat.count());
        }
    }

    @Test
    public void selfOnlyAppliesAtMatchingLocationTableAndRound() {
        var world = ResourceLocation.tryParse("minecraft:overworld");
        var end = ResourceLocation.tryParse("minecraft:the_end");
        UUID table = new UUID(0, 1), round = new UUID(0, 2), other = new UUID(0, 3);
        var board = board(world, BlockPos.ZERO, table, round);
        var view = Optional.of(new DoudizhuView(board, 1, List.of(), Set.of(), 1, 1,
                false, false, false, List.of(), Optional.empty()));
        assertEquals(1, DoudizhuRenderer.viewerSeat(board, view));
        assertEquals(-1, DoudizhuRenderer.viewerSeat(board, Optional.empty()));
        for (var mismatch : List.of(board(end, BlockPos.ZERO, table, round),
                board(world, BlockPos.ZERO.above(), table, round), board(world, BlockPos.ZERO, other, round),
                board(world, BlockPos.ZERO, table, other))) {
            assertEquals(-1, DoudizhuRenderer.viewerSeat(mismatch, view));
        }
    }

    private static DoudizhuBoard board(ResourceLocation world, BlockPos center, UUID table, UUID round) {
        return new DoudizhuBoard(world, center, table, round, "FOLLOW", false,
                1, 0, -1, 1, 0, List.of(), List.of(), List.of());
    }
}
