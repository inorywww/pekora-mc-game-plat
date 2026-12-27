package dev.gameplat.common.client.colorcards.hand;

import dev.gameplat.common.client.colorcards.tabletop.animation.CardMotion;
import dev.gameplat.common.client.colorcards.tabletop.layout.TabletopLayout;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.junit.Test;

import java.util.List;

import static org.junit.Assert.*;

public class LocalThrowTest {
    private final PlayLaunch.Origin origin = new PlayLaunch.Origin(80, 132, 28, 40, new HandTransform(1, 0, 0));

    @Test public void cameraForwardMapsToNegativeZAndRightMapsToPositiveXWithoutMovingCamera() {
        for (float yaw : List.of(0f, 1.5f, 3.1f, 4.7f)) {
            var camera = new Quaternionf().rotationYXZ(-yaw, .38f, 0);
            var copy = new Quaternionf(camera);
            var axes = LocalThrow.viewAxes(camera).conjugate();
            assertEquals(copy, camera);
            assertTrue(new Vector3f(0, 0, 1).rotate(camera).rotate(axes).equals(new Vector3f(0, 0, -1), .00001f));
            assertTrue(new Vector3f(-1, 0, 0).rotate(camera).rotate(axes).equals(new Vector3f(1, 0, 0), .00001f));
        }
    }

    @Test public void handoffKeepsProjectedCenterAndWidthAcrossFovAndWindowSizes() {
        for (int width : List.of(320, 480, 856)) {
            for (int fov : List.of(45, 70, 110)) {
                var flight = new LocalThrow(List.of(), null, width, 200, .24f, .15f, false);
                assertEquals(new LocalThrow.Paper(94, 152, 28, 40), flight.paper(origin, -1));
                var handoff = flight.paper(origin, CardMotion.HAND_OFF);
                assertTrue(handoff.y() < 132);
                float py = 1f / (float) Math.tan(Math.toRadians(fov * .5));
                float px = py * 200 / width;
                var eye = new Vector3f(1, 2, -1);
                var rotation = new Quaternionf().rotateY(1.5f).rotateX(-.31f);
                var release = flight.release(origin, eye, rotation, px, py);
                var cameraSpace = release.center().sub(eye, new Vector3f()).rotate(rotation.conjugate());
                assertEquals(handoff.x(), (1 - cameraSpace.x * px / cameraSpace.z) * width / 2, .0005);
                assertEquals(handoff.y(), (1 + cameraSpace.y * py / cameraSpace.z) * 100, .0005);
                assertEquals(handoff.width(), release.scale() * TabletopLayout.CARD_WIDTH * px
                        * width / (-2 * cameraSpace.z), .0005);
            }
        }
    }

    @Test public void offscreenReleaseExitsAtTheSideOfTheTable() {
        for (int side : List.of(-1, 1)) {
            var away = new LocalThrow(List.of(), null, 480, 270, side, .2f, true);
            var end = away.paper(origin, .5f);
            assertTrue(side < 0 ? end.x() + end.width() < 0 : end.x() - end.width() > 480);
        }
    }
}
