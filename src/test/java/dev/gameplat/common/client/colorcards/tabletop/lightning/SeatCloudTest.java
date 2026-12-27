package dev.gameplat.common.client.colorcards.tabletop.lightning;

import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexFormat;
import dev.gameplat.common.client.colorcards.tabletop.layout.TabletopLayout;
import dev.gameplat.common.client.colorcards.tabletop.scene.TabletopScene.*;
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
    public void passingDirectlyOverTheCameraKeepsTheSameSideFacingUp() {
        Vec3 previous = null;
        for (int i = -400; i <= 400; ++i) {
            double angle = Math.PI + .002 * i;
            var center = StormFrame.ray(angle).scale(2).add(.5, 2.85, .5);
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
                    var sample = render(f, EYE);
                    assertTrue(sample.top < 5 && sample.bottom > 1.8);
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
        var buffer = new BufferBuilder(1024);
        buffer.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);
        SeatCloud.draw(buffer, new Matrix4f(), eye, frame, 1);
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
                assertTrue(point.toString(), Math.abs(point.x - .5) < 4 && Math.abs(point.z - .5) < 4);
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
