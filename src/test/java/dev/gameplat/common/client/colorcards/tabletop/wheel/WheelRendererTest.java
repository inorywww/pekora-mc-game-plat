package dev.gameplat.common.client.colorcards.tabletop.wheel;

import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexFormat;
import dev.gameplat.common.client.colorcards.tabletop.layout.PileProfile;
import dev.gameplat.common.client.colorcards.tabletop.layout.TabletopLayout;
import dev.gameplat.engine.games.colorcards.card.CardColor;
import dev.gameplat.engine.games.colorcards.rules.Wheel;
import dev.gameplat.engine.games.colorcards.view.PublicWheel;
import net.minecraft.core.Direction;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.junit.Test;

import java.util.UUID;

import static org.junit.Assert.*;

public class WheelRendererTest {
    @Test
    public void seatsAndSpectatorSeeAnUprightPointerAndResultAboveTheTallestStack() {
        for (Direction side : Direction.Plane.HORIZONTAL) {
            check(side, side.toYRot(), 5, placement(5, 70));
            check(side, side.toYRot(), 15, placement(15, 70));
        }
        check(Direction.SOUTH, 37, 55, WheelPlacement.SPECTATOR);
        check(Direction.WEST, -83, 90, WheelPlacement.SPECTATOR);
        check(Direction.NORTH, 0, 9, placement(9, 110));
        check(Direction.EAST, 90, 18, placement(18, 30));
    }

    private static WheelPlacement placement(float pitch, float fov) {
        var layout = TabletopLayout.forFacing(Direction.NORTH);
        return new WheelPlacement.Anchor().seated(new UUID(1, 1), 7, 2, 1.595, pitch,
                (float) (1 / Math.tan(Math.toRadians(fov / 2))),
                layout.discard().anchor().base().y + PileProfile.of(124).height() + .005);
    }

    private static void check(Direction side, float yaw, float pitch, WheelPlacement placement) {
        var camera = new Quaternionf().rotationYXZ((float) Math.toRadians(-yaw), (float) Math.toRadians(pitch), 0);
        var inverse = new Quaternionf(camera).conjugate();
        var layout = TabletopLayout.forFacing(side);
        var center = layout.discard().anchor().base();
        double floor = center.y + PileProfile.of(124).height();
        var pose = new PoseStack();
        var original = pose.last();
        var builder = new BufferBuilder(80_000);
        for (int sector = 0; sector < Wheel.SECTORS; sector++) {
            for (int ms : new int[]{0, 25, 125, 300, 750, 1350}) {
                var state = new PublicWheel(7, 0, 2, PublicWheel.Stage.DEAL, ms, sector, 0, CardColor.NONE);
                var frame = WheelMotion.sample(state);
                builder.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.NEW_ENTITY);
                WheelRenderer.draw(frame, layout, 124, placement, camera, pose, builder, 0);
                assertSame(original, pose.last());
                var mesh = builder.end();
                try {
                    var bytes = mesh.vertexBuffer();
                    int stride = DefaultVertexFormat.NEW_ENTITY.getVertexSize();
                    int pointer = 0;
                    int digits = 0;
                    for (int i = 0; i < mesh.drawState().vertexCount(); i++) {
                        int p = i * stride;
                        var v = new Vector3f(bytes.getFloat(p), bytes.getFloat(p + 4), bytes.getFloat(p + 8));
                        assertTrue(v.y > floor && v.y < 3.75f);
                        assertTrue(Math.abs(v.x - center.x) < 1.5 && Math.abs(v.z - center.z) < 1.5);
                        // 还原观察者的屏幕坐标。局部深度越负越靠近镜头，笔画必须盖在底面上。
                        v.sub((float) center.x, placement.centerY(), (float) center.z).rotate(inverse)
                                .div(-placement.unit(), -placement.unit(), placement.unit());
                        int rgb = (bytes.get(p + 12) & 255) << 16 | (bytes.get(p + 13) & 255) << 8
                                | (bytes.get(p + 14) & 255);
                        if (rgb == 0xDB3C36) {
                            assertEquals(2.5, Math.abs(v.x), .001);
                            assertEquals(1.5, Math.abs(v.y + 51), .001);
                            assertTrue(v.z < -1);
                            pointer++;
                        }
                        if (rgb == (WheelFace.accent(Wheel.amount(sector)) & 0xFFFFFF) && v.z < -.9) {
                            // 动画位移也计入盘心的 13 单位半径，数字和加号都不能压住结果环。
                            assertTrue(Math.hypot(v.x - frame.shake(), v.y / frame.squash()) < 13);
                            if (v.x < frame.shake()) assertTrue(Math.abs(v.y) < 7);
                            digits++;
                        }
                    }
                    assertEquals(4, pointer);
                    assertTrue(digits > 32);
                } finally {
                    mesh.release();
                }
            }
        }
    }
}
