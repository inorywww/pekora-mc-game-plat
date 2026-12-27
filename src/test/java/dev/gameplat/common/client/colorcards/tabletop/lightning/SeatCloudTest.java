package dev.gameplat.common.client.colorcards.tabletop.lightning;

import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexFormat;
import dev.gameplat.common.client.colorcards.tabletop.layout.TabletopLayout;
import dev.gameplat.common.client.colorcards.tabletop.scene.TabletopScene.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.junit.Test;

import static org.junit.Assert.*;

public class SeatCloudTest {
    private static final TabletopLayout TABLE = TabletopLayout.forFacing(Direction.NORTH);
    private static final Vec3 EYE = new Vec3(-1.5, 1.3, .5);

    @Test
    public void sameGeometryAndLightBeforeRevealAndSameFrameAcrossWrap() {
        for (int power = 2; power <= 8; power++) {
            var hit = frame(power, .45f, true, 1821);
            var miss = frame(power, .45f, false, 1821);
            assertEquals(render(hit, EYE), render(miss, EYE));
            var before = render(frame(power, .45f, true, 8599), EYE);
            var after = render(frame(power, .45f, true, 8600), EYE);
            assertEquals(before.left, after.left, .001);
            assertEquals(before.top, after.top, .001);
        }
    }

    @Test
    public void viewCompensatesDistanceAndFovButNeverScalesTheSeatOrTheStrikeTarget() {
        var table = new BlockPos(132, -53, 810);
        var camera = EYE.add(table.getX(), table.getY(), table.getZ());
        var frame = frame(8, 0, false, 0);
        var base = render(frame, EYE);
        double previous = 0;
        for (int fov : new int[]{70, 90, 110}) {
            float projection = (float) (1 / Math.tan(Math.toRadians(fov / 2.0)));
            var view = CloudView.at(camera, table, projection);
            assertEquals(0, EYE.distanceTo(view.eye()), 1e-8);
            double scale = view.scale(frame.cloud());
            assertTrue(scale > previous && scale >= .82 && scale <= 1.14);
            // 五层始终朝向镜头，单层面积只按补偿倍率的平方变化。
            assertEquals(scale * scale, render(frame, view).area / base.area, 1e-5);
            previous = scale;
        }
        var normal = new CloudView(EYE, 1);
        assertEquals(.82, normal.scale(EYE), 1e-6);
        assertEquals(1.14, normal.scale(EYE.add(40, 0, 0)), 1e-6);
        assertTrue(normal.scale(EYE.add(5, 0, 0)) > normal.scale(EYE.add(3, 0, 0)));
        for (float invalid : new float[]{0, -1, Float.NaN, Float.POSITIVE_INFINITY}) {
            assertEquals(1, new CloudView(EYE, invalid).scale(frame.cloud()), 0);
        }
    }

    @Test
    public void passingDirectlyOverTheCameraKeepsTheSameSideFacingUp() {
        Vec3 previous = null;
        for (int i = -400; i <= 400; ++i) {
            double angle = Math.PI + .002 * i;
            var center = StormFrame.ray(angle).scale(2).add(.5, 4.65, .5);
            var direction = EYE.subtract(center).normalize();
            var right = SeatCloud.horizontal(EYE, direction, angle);
            assertEquals(1, right.length(), .00001);
            assertEquals(0, right.dot(direction), .00001);
            if (previous != null) assertTrue(right.dot(previous) > .999);
            previous = right;
        }
    }

    @Test
    public void sparseSeatsAndDirectlyOverheadNeverProduceEdgeOnOrInvalidFaces() {
        for (boolean clockwise : new boolean[]{false, true}) {
            for (int chair = 1; chair <= 7; chair++) {
                for (int i = 0; i <= 80; i++) {
                    var state = new LightningState(LightningPhase.PASSING, 0, chair, clockwise, 8, false, i / 80f, false);
                    var f = StormFrame.sample(TABLE, state, null, null, false, 200);
                    var sample = render(f, new CloudView(EYE, .7f));
                    assertTrue(sample.top < 8 && sample.bottom > 2.7);
                    var above = render(f, f.cloud().add(0, -1.2, 0));
                    assertTrue(above.area > .05);
                }
            }
        }
    }

    private StormFrame frame(int power, float t, boolean hit, long ms) {
        var state = new LightningState(LightningPhase.HELD, 0, -1, true, power, false, 0, false);
        return StormFrame.sample(TABLE, state, new LightningCheck(0, power, hit, t), null, false, ms);
    }

    private record Sample(double left, double top, double bottom, double area, long hash) {}

    private Sample render(StormFrame frame, Vec3 eye) {
        return render(frame, new CloudView(eye, 0));
    }

    private Sample render(StormFrame frame, CloudView view) {
        var buffer = new BufferBuilder(1024);
        buffer.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);
        SeatCloud.draw(buffer, new Matrix4f(), view, frame, 1);
        var mesh = buffer.end();
        try {
            int count = mesh.drawState().vertexCount();
            assertEquals(20, count);
            var data = mesh.vertexBuffer();
            int stride = DefaultVertexFormat.POSITION_TEX_COLOR.getVertexSize();
            var points = new Vec3[4];
            double x = 10, top = -10, bottom = 10, area = 100;
            long hash = 0;
            for (int i = 0; i < count; i++) {
                int o = i * stride;
                for (int p = o; p < o + stride; p++) hash = hash * 31 + data.get(p);
                var point = new Vec3(data.getFloat(o), data.getFloat(o + 4), data.getFloat(o + 8));
                points[i % 4] = point;
                if (i % 4 == 3) {
                    double size = points[1].subtract(points[0]).cross(points[3].subtract(points[0])).length();
                    area = Math.min(area, size);
                    assertTrue(size > .03);
                }
                assertTrue(point.toString(), Math.abs(point.x - .5) < 6 && Math.abs(point.z - .5) < 6);
                x = Math.min(point.x, x);
                top = Math.max(top, point.y);
                bottom = Math.min(bottom, point.y);
            }
            return new Sample(x, top, bottom, area, hash);
        } finally {
            mesh.release();
        }
    }
}
