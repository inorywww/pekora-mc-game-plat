package dev.gameplat.common.world.table;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.gameplat.common.world.table.layout.TableFootprint;
import dev.gameplat.common.world.table.layout.TableLayouts;
import dev.gameplat.engine.games.colorcards.rules.ColorCards;
import dev.gameplat.engine.games.doudizhu.Doudizhu;
import dev.gameplat.engine.games.texasholdem.TexasHoldem;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.BooleanOp;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.junit.Test;

import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashSet;
import java.util.List;

import static dev.gameplat.forge.GamePlat.MOD_ID;
import static org.junit.Assert.*;

public class LongTableShapeTest {
    private static final String ASSETS = "/assets/" + MOD_ID + "/";
    private static final String TABLE = TexasHoldem.GAME.id().value() + "_table";
    private static final BlockPos CENTER = new BlockPos(15, 72, -16);

    @Test
    public void allFifteenCellsLocateTheCenterAndMatchTheRotatedModels() throws IOException {
        var footprint = TableLayouts.forGame(TexasHoldem.GAME).footprint();
        assertEquals(new TableFootprint(2, 1), footprint);
        var states = json(ASSETS + "blockstates/" + TABLE).getAsJsonObject("variants");
        var parts = json(ASSETS + "blockstates/table_space").getAsJsonArray("multipart");
        for (var front : Direction.Plane.HORIZONTAL) {
            var axis = front.getAxis();
            var positions = new HashSet<BlockPos>();
            var centerModel = states.getAsJsonObject("facing=" + front.getName());
            var expected = model(centerModel, TABLE);
            var actual = Shapes.empty();
            int ends = 0;
            for (var pos : footprint.oriented(front).cells(CENTER)) {
                assertTrue(positions.add(pos.immutable()));
                var offset = pos.subtract(CENTER);
                var cell = TableCell.atOffset(footprint, axis, offset.getX(), offset.getZ());
                assertEquals(CENTER, cell.center(pos));
                var shape = cell.shape();
                assertFalse(shape.isEmpty());
                assertFalse(Shapes.joinIsNotEmpty(shape, Shapes.box(0, 0, 0, 1, 17 / 16d, 1), BooleanOp.ONLY_FIRST));
                var above = Vec3.atBottomCenterOf(pos).add(0, 2, 0);
                var hit = shape.clip(above, above.add(0, -2, 0), pos.immutable());
                assertNotNull(pos.toString(), hit);
                assertEquals(pos, hit.getBlockPos());
                assertEquals(Direction.UP, hit.getDirection());
                actual = Shapes.or(actual, shape.move(offset.getX(), 0, offset.getZ()));

                var cap = capAt(parts, axis, cell);
                assertEquals(cell.rendersEnd(), cap != null);
                if (cap != null) {
                    ends++;
                    expected = Shapes.or(expected, model(cap, TABLE + "_end").move(offset.getX(), 0, offset.getZ()));
                }
            }
            assertEquals(15, positions.size());
            assertEquals(2, ends);
            assertFalse(Shapes.joinIsNotEmpty(expected, actual, BooleanOp.NOT_SAME));
            assertEquals(1, TableCell.atOffset(footprint, axis, 0, 0).shape().max(Direction.Axis.Y), 0);
        }
    }

    @Test
    public void squareSavesKeepTheirWorldOffsetsShapesAndInvisibleEdges() throws IOException {
        var parts = json(ASSETS + "blockstates/table_space").getAsJsonArray("multipart");
        for (var game : List.of(ColorCards.GAME, Doudizhu.GAME)) {
            for (var axis : List.of(Direction.Axis.X, Direction.Axis.Z)) {
                var footprint = TableLayouts.forGame(game).footprint();
                assertEquals(TableFootprint.CARD, footprint);
                for (int x = 0; x < 3; x++) {
                    for (int z = 0; z < 3; z++) {
                        var cell = TableCell.atOffset(footprint, axis, x - 1, z - 1);
                        assertEquals(x, cell.x());
                        assertEquals(z, cell.z());
                        assertEquals(CENTER, cell.center(CENTER.offset(x - 1, 0, z - 1)));
                        assertSame(CardTableShape.cell(x, z), cell.shape());
                        assertFalse(cell.rendersEnd());
                        assertNull(capAt(parts, axis, cell));
                    }
                }
            }
        }
        assertTrue(new TableCell(TableFootprint.CARD, 3, 3).shape().isEmpty());
        assertTrue(new TableCell(TableFootprint.LONG, 1, 4).shape().isEmpty());
    }

    @Test
    public void dedicatedItemFitsVanillaAndOnlyCenterHasLoot() throws IOException {
        var item = json(ASSETS + "models/item/" + TABLE);
        assertTrue(item.getAsJsonObject("display").has("gui"));
        assertFalse(geometry(item, 0).isEmpty());
        var path = "/data/" + MOD_ID + "/loot_tables/blocks/";
        var pools = json(path + TABLE).getAsJsonArray("pools");
        assertEquals(1, pools.size());
        var pool = pools.get(0).getAsJsonObject();
        assertEquals(1, pool.get("rolls").getAsInt());
        var entries = pool.getAsJsonArray("entries");
        assertEquals(1, entries.size());
        assertEquals(MOD_ID + ":" + TABLE, entries.get(0).getAsJsonObject().get("name").getAsString());
        assertNull(getClass().getResource(path + "table_space.json"));
    }

    private static JsonObject capAt(JsonArray parts, Direction.Axis axis, TableCell cell) {
        JsonObject cap = null;
        for (var element : parts) {
            var part = element.getAsJsonObject();
            var when = part.getAsJsonObject("when");
            if (when != null && when.get("long_table").getAsBoolean() == !cell.area().equals(TableFootprint.CARD)
                    && when.get("axis").getAsString().equals(axis.getName())
                    && when.get("x").getAsInt() == cell.x() && when.get("z").getAsInt() == cell.z()) {
                assertNull(cap);
                cap = part.getAsJsonObject("apply");
            }
        }
        return cap;
    }

    private static VoxelShape model(JsonObject variant, String name) throws IOException {
        assertEquals(MOD_ID + ":block/" + name, variant.get("model").getAsString());
        return geometry(json(ASSETS + "models/block/" + name), variant.has("y") ? variant.get("y").getAsInt() : 0);
    }

    private static VoxelShape geometry(JsonObject model, int rotation) {
        var result = Shapes.empty();
        var textures = model.getAsJsonObject("textures");
        for (var element : model.getAsJsonArray("elements")) {
            var box = element.getAsJsonObject();
            for (var face : box.getAsJsonObject("faces").entrySet()) {
                var texture = face.getValue().getAsJsonObject().get("texture").getAsString();
                assertTrue(textures.has(texture.substring(1)));
            }
            var from = point(box.getAsJsonArray("from"), rotation);
            var to = point(box.getAsJsonArray("to"), rotation);
            result = Shapes.or(result, Shapes.box(Math.min(from.x, to.x), from.y, Math.min(from.z, to.z),
                    Math.max(from.x, to.x), to.y, Math.max(from.z, to.z)));
        }
        return result;
    }

    private static Vec3 point(JsonArray values, int rotation) {
        for (var value : values) assertTrue(value.getAsDouble() >= -16 && value.getAsDouble() <= 32);
        var p = new Vec3(values.get(0).getAsDouble(), values.get(1).getAsDouble(), values.get(2).getAsDouble()).scale(1 / 16d);
        for (int angle = 0; angle < rotation; angle += 90) p = new Vec3(1 - p.z, p.y, p.x);
        return p;
    }

    private static JsonObject json(String name) throws IOException {
        try (var stream = LongTableShapeTest.class.getResourceAsStream(name + ".json")) {
            assertNotNull(name, stream);
            return JsonParser.parseReader(new InputStreamReader(stream, StandardCharsets.UTF_8)).getAsJsonObject();
        }
    }
}
