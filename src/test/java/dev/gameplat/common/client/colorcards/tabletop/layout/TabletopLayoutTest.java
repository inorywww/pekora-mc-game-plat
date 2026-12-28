package dev.gameplat.common.client.colorcards.tabletop.layout;

import com.google.gson.JsonArray;
import com.google.gson.JsonParser;
import com.mojang.blaze3d.vertex.PoseStack;
import dev.gameplat.common.world.table.TableRenderBounds;
import dev.gameplat.engine.games.colorcards.rules.ColorCards;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;
import org.junit.Test;

import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashSet;
import java.util.List;

import static dev.gameplat.common.client.colorcards.tabletop.layout.TabletopLayout.*;
import static net.minecraft.core.Direction.*;
import static org.junit.Assert.*;

public class TabletopLayoutTest {
    private static final List<Direction> SIDES = List.of(NORTH, EAST, SOUTH, WEST);
    private static final double EPS = 1e-9;

    @Test
    public void fullPilesFitRenderBoundsAndClearAllHandStrips() {
        var center = new BlockPos(-17, 71, 32);
        var bounds = TableRenderBounds.tabletop(center);
        for (var side : SIDES) {
            var layout = forFacing(side);
            for (var pile : List.of(layout.stock(), layout.discard())) {
                for (var point : corners(pile, PileProfile.of(124).height())) {
                    assertTrue(bounds.contains(point.add(center.getX(), center.getY(), center.getZ())));
                    // HandFanTest 保证手牌区从距桌心 13/16 格处开始。
                    assertTrue(Math.abs(point.x - 0.5) < 13.0 / 16);
                    assertTrue(Math.abs(point.z - 0.5) < 13.0 / 16);
                    assertEquals(pile.anchor().base().y + PileProfile.of(124).height(), point.y, 1e-6);
                }
            }
        }
    }

    @Test
    public void stockIsUpperLeftAndDiscardIsCenteredForAllFrontSeats() {
        var center = new BlockPos(-17, 71, 32);
        for (var side : SIDES) {
            var layout = forFacing(side);
            var stock = layout.stock().anchor();
            var discard = layout.discard().anchor();
            var middle = new Vec3(0.5, stock.base().y, 0.5);
            assertEquals(middle, discard.base());
            assertEquals(Vec3.atLowerCornerOf(side.getNormal()), discard.outward());
            assertEquals(discard.outward(), stock.outward());
            assertEquals(middle.relative(side.getClockWise(), 9.0 / 16)
                    .relative(side.getOpposite(), 9.0 / 16), stock.base());
            assertEquals(discard.world(center), stock.world(center)
                    .relative(side.getCounterClockWise(), 9.0 / 16).relative(side, 9.0 / 16));
        }
    }

    @Test
    public void transformedFacesKeepAspectAndLeaveAGapBetweenStacks() {
        assertEquals(0.28, CARD_WIDTH, EPS);
        assertEquals(0.40, CARD_HEIGHT, EPS);
        for (var side : SIDES) {
            var layout = forFacing(side);
            var stock = corners(layout.stock(), 0);
            var discard = corners(layout.discard(), 0);
            assertEquals(0.245, stock.get(0).distanceTo(stock.get(1)), 1e-6);
            assertEquals(0.35, stock.get(0).distanceTo(stock.get(2)), 1e-6);
            assertEquals(0.35, discard.get(0).distanceTo(discard.get(1)), 1e-6);
            assertEquals(0.50, discard.get(0).distanceTo(discard.get(2)), 1e-6);
            var edge = stock.get(1).subtract(stock.get(0)).normalize();
            var straight = discard.get(1).subtract(discard.get(0)).normalize();
            assertEquals(Math.cos(Math.toRadians(20)), edge.dot(straight), 1e-6);
            double radii = stock.get(0).distanceTo(stock.get(3)) / 2
                    + discard.get(0).distanceTo(discard.get(3)) / 2;
            assertTrue(layout.stock().anchor().base().distanceTo(layout.discard().anchor().base()) > radii);
        }
    }

    private static List<Vec3> corners(Pile pile, float depth) {
        var pose = new PoseStack();
        pile.apply(pose);
        var result = new java.util.ArrayList<Vec3>();
        for (float y : new float[]{-0.5f, 0.5f}) {
            for (float x : new float[]{-0.5f, 0.5f}) {
                var v = pose.last().pose().transformPosition(new Vector3f(
                        x * (float) CARD_WIDTH, y * (float) CARD_HEIGHT, depth));
                result.add(new Vec3(v.x, v.y, v.z));
            }
        }
        return result;
    }

    @Test
    public void allSeatSubsetsKeepPhysicalIndicesAndDoNotMovePiles() {
        for (int front = 0; front < 4; front++) {
            var layout = forFacing(SIDES.get(front));
            var stock = layout.stock();
            var discard = layout.discard();
            for (int mask = 0; mask < 1 << ColorCards.CHAIRS.size(); mask++) {
                if (Integer.bitCount(mask) < 2) continue;
                var positions = new HashSet<Vec3>();
                for (int chair = 0; chair < ColorCards.CHAIRS.size(); chair++) {
                    if ((mask & (1 << chair)) == 0) continue;
                    var hand = layout.hand(chair);
                    var side = SIDES.get((front + chair) % 4);
                    var middle = new Vec3(0.5, stock.anchor().base().y, 0.5);
                    var chairPos = middle.relative(side, 2);
                    if (chair >= 4) {
                        chairPos = chairPos.relative(side.getClockWise(), 2);
                        assertEquals(1.35, hand.radius(), EPS);
                    } else {
                        assertEquals(middle.relative(side, 15.0 / 16), hand.base());
                    }
                    assertEquals(chair >= 4, hand.diagonal());
                    assertEquals(0, middle.add(hand.outward().scale(layout.chairDistance(chair))).distanceTo(chairPos), EPS);
                    assertEquals(0, middle.distanceTo(hand.offset(0, hand.radius(), 0)), EPS);
                    assertEquals(1, hand.right().length(), EPS);
                    assertEquals(0, hand.right().dot(hand.outward()), EPS);
                    assertEquals(stock, layout.stock());
                    assertEquals(discard, layout.discard());
                    assertTrue(positions.add(hand.base()));
                }
            }
        }
    }

    @Test
    public void cardFootprintsFitTheActualSteppedTableModel() throws IOException {
        String path = "/assets/pekora_game_plat/models/block/color_cards_table.json";
        try (var stream = getClass().getResourceAsStream(path)) {
            assertNotNull(stream);
            var model = JsonParser.parseReader(new InputStreamReader(stream, StandardCharsets.UTF_8));
            var parts = model.getAsJsonObject().getAsJsonArray("elements");
            for (int rotation = 0; rotation < 4; rotation++) {
                var layout = forFacing(SIDES.get(rotation));
                for (var pile : List.of(layout.stock(), layout.discard())) {
                    for (var point : corners(pile, 0)) checkSurface(parts, rotation, point);
                }
                for (int chair = 0; chair < ColorCards.CHAIRS.size(); chair++) {
                    // 角位沿对角线收窄到 0.86 格宽。HandFanTest 验证实际扇面落在预留区内。
                    var hand = layout.hand(chair);
                    checkCorners(parts, rotation, hand, hand.diagonal() ? .43 : .75, .125);
                    checkCorners(parts, rotation, hand, 0, .125);
                }
            }
        }
    }

    private static void checkCorners(JsonArray parts, int rotation, Anchor anchor, double halfWidth, double halfDepth) {
        for (double x : new double[]{-halfWidth, halfWidth}) {
            for (double z : new double[]{-halfDepth, halfDepth}) {
                checkSurface(parts, rotation, anchor.offset(x, z, 0));
            }
        }
    }

    private static void checkSurface(JsonArray parts, int rotation, Vec3 point) {
        // 将方块局部坐标逆转回朝北的原始模型像素坐标。
        double u = point.x * 16;
        double v = point.z * 16;
        for (int i = 0; i < rotation; i++) {
            double oldU = u;
            u = v;
            v = 16 - oldU;
        }
        double top = Double.NEGATIVE_INFINITY;
        for (var element : parts) {
            var from = element.getAsJsonObject().getAsJsonArray("from");
            var to = element.getAsJsonObject().getAsJsonArray("to");
            if (u >= from.get(0).getAsDouble() && u <= to.get(0).getAsDouble()
                    && v >= from.get(2).getAsDouble() && v <= to.get(2).getAsDouble()) {
                top = Math.max(top, to.get(1).getAsDouble());
            }
        }
        double gap = point.y * 16 - top;
        assertTrue("Outside or clipping tabletop at " + point, gap > 0 && gap < 0.1);
    }

    @Test
    public void rejectsVerticalFacingAndNonexistentChair() {
        assertThrows(IllegalArgumentException.class, () -> forFacing(UP));
        assertThrows(IllegalArgumentException.class, () -> forFacing(DOWN));
        assertThrows(IndexOutOfBoundsException.class, () -> forFacing(NORTH).hand(-1));
        assertThrows(IndexOutOfBoundsException.class, () -> forFacing(NORTH).hand(8));
    }
}
