package dev.gameplat.common.client.ring;

import org.junit.Test;

import java.util.List;

import static org.junit.Assert.assertTrue;

public class RingFaceTest {
    @Test
    public void managedLabelsLeaveRoomForPauseCountPortraitBadgesAndTimerAtEveryScale() {
        for (int width : List.of(320, 480, 640)) {
            for (var order : RingLayout.Order.values()) {
                for (int count = 2; count <= 8; count++) {
                    var seats = List.of(8, 3, 6, 1, 12, 13, 14, 15).subList(0, count);
                    var layout = RingLayout.arrange(seats, false, order, width, width * 3 / 4);
                    for (var slot : layout.slots()) {
                        for (int textWidth : List.of(18, 24, 60)) {
                            var badge = RingFace.managedBadge(layout, slot, textWidth, 9);
                            int left = badge.center() - badge.halfWidth(), right = badge.center() + badge.halfWidth();
                            int top = badge.top(), bottom = top + 8;
                            assertTrue(left >= 0 && top >= 0 && right <= width && bottom <= layout.bottom());
                            assertTrue(textWidth * badge.scale() <= 2 * badge.halfWidth());
                            int mid = layout.center();
                            assertTrue(right <= mid - 13 || left >= mid + 13 || bottom <= mid - 14 || top >= mid + 14);
                            int pad = layout.faceSize() / 2 + 7;
                            for (var other : layout.slots()) {
                                if (layout.dense() && other == slot) {
                                    assertTrue(top >= slot.y() - layout.faceSize() / 2);
                                    assertTrue(bottom <= slot.y() + layout.faceSize() / 2 - 5);
                                    continue;
                                }
                                assertTrue(right <= other.x() - pad || left >= other.x() + pad
                                        || bottom <= other.y() - pad || top >= other.y() + pad);
                            }
                        }
                    }
                }
            }
        }
    }
}
