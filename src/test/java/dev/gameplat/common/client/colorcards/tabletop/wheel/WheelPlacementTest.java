package dev.gameplat.common.client.colorcards.tabletop.wheel;

import dev.gameplat.common.client.colorcards.tabletop.layout.PileProfile;
import dev.gameplat.common.client.colorcards.tabletop.layout.TabletopLayout;
import dev.gameplat.common.world.seat.SeatEntity;
import net.minecraft.core.Direction;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.junit.Test;

import java.util.UUID;

import static org.junit.Assert.*;

public class WheelPlacementTest {
    private static final UUID ROUND = new UUID(1, 2);
    private static final double FLOOR = TabletopLayout.forFacing(Direction.NORTH).discard().anchor().base().y
            + PileProfile.of(124).height() + .005;

    @Test
    public void raisedSeatViewAndCornerSeatKeepWheelAboveTheTable() {
        assertEquals(5f, SeatEntity.TABLE_PITCH, 0f);
        for (double distance : new double[]{2, Math.hypot(2, 2)}) {
            for (float pitch : new float[]{5, 7, 10, 15}) {
                double radians = Math.toRadians(pitch);
                double cot = 1 / Math.tan(Math.toRadians(35));
                var disk = new WheelPlacement.Anchor().seated(ROUND, 1, distance, 1.595, pitch, (float) cot, FLOOR);
                double dy = disk.centerY() - 1.595;
                double depth = distance * Math.cos(radians) - dy * Math.sin(radians);
                double up = distance * Math.sin(radians) + dy * Math.cos(radians);
                assertEquals(.27, (1 - up * cot / depth) / 2, 1e-6);
                // 角座仍可手动低头到旧角度，此时盘沿要让出满牌堆的高度。
                if (distance > 2 && pitch == 15) {
                    assertEquals(FLOOR, disk.centerY() - 48 * disk.unit(), 1e-6);
                } else {
                    assertEquals(.36, 48 * disk.unit() * cot / depth, 1e-6);
                }
            }
        }
    }

    @Test
    public void seatedViewKeepsScreenProportionsAndPointerMarginAcrossResolutions() {
        var anchor = new WheelPlacement.Anchor();
        for (var size : new int[][]{{854,480}, {1280,720}, {1024,768}, {1920,1080}, {1680,720}, {3840,2160}}) {
            for (int fov : new int[]{50, 60, 70, 80, 90, 110}) {
                int w = size[0], h = size[1];
                var projection = new Matrix4f().setPerspective((float) Math.toRadians(fov), (float) w / h, .05f, 256);
                var disk = anchor.seated(ROUND, 11, 2, 1.595, 15, projection.m11(), FLOOR);
                // 用原版相同的透视矩阵投影圆心、最右点、指针顶端，直接断言屏幕像素。
                var center = new Vector3f(0, disk.centerY() - 1.595f, -2).rotateX((float) Math.toRadians(15));
                var edge = new Vector3f(center).add(48 * disk.unit(), 0, 0);
                var pointer = new Vector3f(center).add(0, 55 * disk.unit(), disk.unit());
                projection.transformProject(center);
                projection.transformProject(edge);
                projection.transformProject(pointer);
                assertEquals(.27 * h, (1 - center.y) * h / 2, .01);
                assertEquals(.36 * h, edge.x * w, .01);
                assertTrue((1 - pointer.y) / 2 >= .05);
            }
        }
    }

    @Test
    public void lookingAroundCannotMoveTheWheelButANewTurnCanReanchor() {
        var anchor = new WheelPlacement.Anchor();
        var start = anchor.seated(ROUND, 7, 2, 1.595, 10, 1.42f, FLOOR);
        assertEquals(start, anchor.seated(ROUND, 7, 2, 1.595, 76, 1.42f, FLOOR));
        var normal = anchor.seated(ROUND, 8, 2, 1.595, SeatEntity.TABLE_PITCH, 1.42f, FLOOR);
        assertNotEquals(start, normal);
        assertEquals(normal, anchor.seated(ROUND, 9, 2, 1.595, -80, 1.42f, FLOOR));
        assertEquals(start, anchor.seated(new UUID(4, 5), 9, 2, 1.595, 10, 1.42f, FLOOR));
    }

    @Test
    public void fullPileAndRenderBoundsSurviveNarrowFovAndRecenter() {
        for (float pitch : new float[]{5, 9, 9.79f, 15, 17.9f, 18.5f}) {
            var anchor = new WheelPlacement.Anchor();
            for (int fov = 30; fov <= 110; fov++) {
                var cot = (float) (1 / Math.tan(Math.toRadians(fov * .5)));
                var disk = anchor.seated(ROUND, 7, 2, 1.595, pitch, cot, FLOOR);
                assertTrue(disk.centerY() - disk.unit() * 48 >= FLOOR - 1e-6);
                assertTrue(disk.centerY() + disk.unit() * 56 < 3.75);
            }
        }
    }
}
