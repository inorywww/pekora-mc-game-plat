package dev.gameplat.common.client.computer;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.gameplat.common.world.table.TableSeats;
import dev.gameplat.engine.control.ComputerAppearance;
import dev.gameplat.engine.games.colorcards.rules.ColorCards;
import net.minecraft.client.model.CreeperModel;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.OcelotModel;
import net.minecraft.client.model.PiglinModel;
import net.minecraft.client.model.SkeletonModel;
import net.minecraft.client.model.VillagerModel;
import net.minecraft.client.model.WolfModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import org.joml.Vector3f;
import org.junit.Test;

import java.util.Locale;
import java.util.Map;

import static org.junit.Assert.*;

public class ComputerModelTest {
    private static final BlockPos CENTER = new BlockPos(812, 77, -1200);

    // 只加载本次用到的七种模型层，无需启动游戏、世界或图形设备。
    private static ComputerModel model(ComputerAppearance appearance) {
        var layers = Map.of(
                ModelLayers.VILLAGER, LayerDefinition.create(VillagerModel.createBodyModel(), 64, 64),
                ModelLayers.PIGLIN, LayerDefinition.create(PiglinModel.createMesh(CubeDeformation.NONE), 64, 64),
                ModelLayers.ZOMBIE, LayerDefinition.create(HumanoidModel.createMesh(CubeDeformation.NONE, 0), 64, 64),
                ModelLayers.SKELETON, SkeletonModel.createBodyLayer(),
                ModelLayers.CAT, LayerDefinition.create(OcelotModel.createBodyMesh(CubeDeformation.NONE), 64, 32),
                ModelLayers.WOLF, WolfModel.createBodyLayer(),
                ModelLayers.CREEPER, CreeperModel.createBodyLayer(CubeDeformation.NONE));
        return ComputerModel.bake(appearance, layer -> layers.get(layer).bakeRoot());
    }

    @Test
    public void ringRecognizesOnlyExactComputerLabelsAndSharesTheTableTexture() {
        for (var appearance : ComputerAppearance.values()) {
            var face = ComputerPortrait.of(appearance);
            assertEquals(appearance, face.appearance());
            assertEquals(model(appearance).textures(), face.textures());
            assertTrue(face.offset() + face.height() <= face.sheetHeight());
            assertTrue(face.offset() + face.width() <= 64);
            assertTrue(appearance.publicName().length() <= 16);
        }
        for (var name : java.util.List.of("", "CPU", "CPU_CAT", "cat", "CPU future", "CPU CAT extra")) {
            assertEquals(name, ComputerPortrait.label(name));
            assertEquals(name, ComputerPortrait.settlementLabel(name));
            assertFalse(ComputerPortrait.draw(null, name, 0, 0, 16));
        }
    }

    @Test
    public void onlySettlementDropsThePrefixOnAllSevenSpecies() {
        for (var appearance : ComputerAppearance.values()) {
            var key = "entity.minecraft." + appearance.name().toLowerCase(Locale.ROOT);
            var species = Component.translatable(key).getString();
            assertEquals(species, ComputerPortrait.settlementLabel(appearance.publicName()));
            assertEquals("CPU " + species, ComputerPortrait.label(appearance.publicName()));
        }
    }

    @Test
    public void everyBodyFacesTheCenterAndStaysOnTheChairDuringIdleMotion() {
        for (var appearance : ComputerAppearance.values()) {
            var model = model(appearance);
            for (Direction side : Direction.Plane.HORIZONTAL) {
                var seat = new TableSeats.Seat(2, CENTER.relative(side, 2), side.getOpposite(), false);
                var bounds = new ChairBounds(side);
                for (int tick = 0; tick < 160; tick += 5) {
                    var pose = new PoseStack();
                    model.place(pose, CENTER, seat, tick, 0.5f);
                    var forward = pose.last().pose().transformDirection(new Vector3f(0, 0, -1)).normalize();
                    assertEquals(-side.getStepX(), forward.x, 0.0001);
                    assertEquals(-side.getStepZ(), forward.z, 0.0001);
                    model.root().render(pose, bounds, 0, 0);
                }
                // 最低点触及坐垫。仅允许腿部稍微穿过坐垫或伸到桌板下方。
                assertTrue(appearance.name(), bounds.low >= 0.48 && bounds.low <= 0.64);
                assertTrue(appearance.name(), bounds.high >= 1.5 && bounds.high <= 2.25);
                assertTrue(appearance.name(), bounds.frontAboveTable >= 22 / 16.0);
                assertTrue(appearance.name(), bounds.back <= 2.75);
            }
        }
    }

    @Test
    public void everyCornerComputerFacesTheCenterWithoutDependingOnTheTableFront() {
        for (var appearance : ComputerAppearance.values()) {
            var model = model(appearance);
            for (var seat : TableSeats.positions(CENTER, Direction.EAST, ColorCards.GAME)) {
                if (!seat.diagonal()) continue;
                var pose = new PoseStack();
                model.place(pose, CENTER, seat, 0, 0);
                var forward = pose.last().pose().transformDirection(new Vector3f(0, 0, -1)).normalize();
                var offset = CENTER.subtract(seat.chair());
                var expected = new Vector3f(offset.getX(), 0, offset.getZ()).normalize();
                assertEquals(1, expected.dot(forward), 0.0001);
            }
        }
    }

    @Test
    public void changingSeatsAndReturningDoesNotAccumulateHeadMotion() {
        for (var appearance : ComputerAppearance.values()) {
            var model = model(appearance);
            var north = new TableSeats.Seat(0, CENTER.north(2), Direction.SOUTH, false);
            var west = new TableSeats.Seat(3, CENTER.west(2), Direction.EAST, false);
            var head = model.root().getChild("head");
            model.place(new PoseStack(), CENTER, north, 0, 0);
            var first = head.storePose();
            model.place(new PoseStack(), CENTER, west, 0, 0);
            assertNotEquals(first.yRot, head.yRot, 0.001);
            model.place(new PoseStack(), CENTER, north, 160, 0);
            assertEquals(first.xRot, head.xRot, 0);
            assertEquals(first.yRot, head.yRot, 0);
            assertTrue(model.textures().stream().allMatch(path -> path.getNamespace().equals("minecraft")));
        }
    }

    /** 直接测量模型实际输出的顶点，包含父子部件、缩放和装饰层。 */
    private static final class ChairBounds implements VertexConsumer {
        private final Direction side;
        private double low = Double.POSITIVE_INFINITY;
        private double high;
        private double frontAboveTable = Double.POSITIVE_INFINITY;
        private double back;

        ChairBounds(Direction side) { this.side = side; }

        @Override
        public VertexConsumer vertex(double x, double y, double z) {
            low = Math.min(low, y);
            high = Math.max(high, y);
            double distance = (x - 0.5) * side.getStepX() + (z - 0.5) * side.getStepZ();
            if (y >= 13 / 16.0) frontAboveTable = Math.min(frontAboveTable, distance);
            back = Math.max(back, distance);
            return this;
        }

        @Override public VertexConsumer color(int r, int g, int b, int a) { return this; }
        @Override public VertexConsumer uv(float u, float v) { return this; }
        @Override public VertexConsumer overlayCoords(int u, int v) { return this; }
        @Override public VertexConsumer uv2(int u, int v) { return this; }
        @Override public VertexConsumer normal(float x, float y, float z) { return this; }
        @Override public void endVertex() {}
        @Override public void defaultColor(int r, int g, int b, int a) {}
        @Override public void unsetDefaultColor() {}
    }
}
