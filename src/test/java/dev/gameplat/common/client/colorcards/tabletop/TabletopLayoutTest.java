package dev.gameplat.common.client.colorcards.tabletop;

import com.google.gson.JsonArray;
import com.google.gson.JsonParser;
import dev.gameplat.common.world.table.TableBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;
import org.junit.Test;

import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashSet;
import java.util.List;

import static dev.gameplat.common.client.colorcards.tabletop.TabletopLayout.*;
import static net.minecraft.core.Direction.*;
import static org.junit.Assert.*;

public class TabletopLayoutTest {
    private static final List<Direction> SIDES = List.of(NORTH, EAST, SOUTH, WEST);
    private static final double EPS = 1e-9;

    @Test
    public void renderBoundsContainBothTallPilesInEveryOrientation() {
        var center = new BlockPos(-17, 71, 32);
        var bounds = TableBlockEntity.tabletopBounds(center);
        for (var side : SIDES) {
            var layout = forFacing(side);
            for (var anchor : List.of(layout.stock(), layout.discard())) {
                for (int x : new int[]{-1, 1}) {
                    for (int z : new int[]{-1, 1}) {
                        var corner = anchor.offset(x * CARD_WIDTH / 2, z * CARD_HEIGHT / 2,
                                PileProfile.of(122).height());
                        assertTrue(bounds.contains(corner.add(center.getX(), center.getY(), center.getZ())));
                    }
                }
            }
        }
    }

    @Test
    public void pilesStayLeftAndRightFromFrontSeatInWorldCoordinates() {
        var center = new BlockPos(-17, 71, 32);
        double[][] expectedStock = {{0.75, 0.5}, {0.5, 0.75}, {0.25, 0.5}, {0.5, 0.25}};
        for (int i = 0; i < 4; i++) {
            var layout = forFacing(SIDES.get(i));
            var stock = layout.stock().world(center);
            var discard = layout.discard().world(center);
            assertEquals(center.getX() + expectedStock[i][0], stock.x, EPS);
            assertEquals(center.getZ() + expectedStock[i][1], stock.z, EPS);
            assertEquals(2 * center.getX() + 1, stock.x + discard.x, EPS);
            assertEquals(2 * center.getZ() + 1, stock.z + discard.z, EPS);
            assertEquals(center.getY() + layout.stock().base().y, stock.y, EPS);
            assertEquals(stock.y, discard.y, EPS);
            assertEquals(SIDES.get(i), layout.stock().outward());
            assertEquals(SIDES.get(i), layout.discard().outward());
            assertTrue(stock.distanceTo(discard) > CARD_WIDTH);
            assertEquals(layout.discard().base(), layout.stock().offset(0.5, 0, 0));
        }
    }

    @Test
    public void allSeatSubsetsKeepPhysicalIndicesAndDoNotMovePiles() {
        for (int front = 0; front < 4; front++) {
            var layout = forFacing(SIDES.get(front));
            var stock = layout.stock();
            var discard = layout.discard();
            for (int mask = 0; mask < 16; mask++) {
                if (Integer.bitCount(mask) < 2) continue;
                var positions = new HashSet<Vec3>();
                for (int chair = 0; chair < 4; chair++) {
                    if ((mask & (1 << chair)) == 0) continue;
                    var hand = layout.hand(chair);
                    var side = SIDES.get((front + chair) % 4);
                    assertEquals(side, hand.outward());
                    var middle = new Vec3(0.5, stock.base().y, 0.5);
                    assertEquals(middle.relative(side, 15.0 / 16), hand.base());
                    assertEquals(middle, hand.offset(0, 15.0 / 16, 0));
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
                    checkCorners(parts, rotation, pile, CARD_WIDTH / 2, CARD_HEIGHT / 2);
                }
                for (int chair = 0; chair < 4; chair++) {
                    // 立放锚点两侧预留 1.5 格宽、0.25 格深的手牌区。扇形实际包围盒在 5.1.8 验证。
                    checkCorners(parts, rotation, layout.hand(chair), 0.75, 0.125);
                }
            }
        }
    }

    private static void checkCorners(JsonArray parts, int rotation, Anchor anchor, double halfWidth, double halfDepth) {
        for (double x : new double[]{-halfWidth, halfWidth}) {
            for (double z : new double[]{-halfDepth, halfDepth}) {
                var point = anchor.offset(x, z, 0);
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
        }
    }

    @Test
    public void rejectsVerticalFacingAndNonexistentChair() {
        assertThrows(IllegalArgumentException.class, () -> forFacing(UP));
        assertThrows(IllegalArgumentException.class, () -> forFacing(DOWN));
        assertThrows(IndexOutOfBoundsException.class, () -> forFacing(NORTH).hand(-1));
        assertThrows(IndexOutOfBoundsException.class, () -> forFacing(NORTH).hand(4));
    }
}
