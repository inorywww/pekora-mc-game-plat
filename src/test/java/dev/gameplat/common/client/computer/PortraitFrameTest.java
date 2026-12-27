package dev.gameplat.common.client.computer;

import com.mojang.blaze3d.vertex.PoseStack;
import org.joml.Vector3f;
import org.junit.Test;

import static org.junit.Assert.*;

public class PortraitFrameTest {
    @Test
    public void frontOfHeadFitsRingAndPanelPortraitsWhilePanelSlidesAndScales() {
        for (int size : new int[]{12, 16, 20, 24}) {
            for (int scale : new int[]{1, 2, 3}) {
                for (int slide : new int[]{0, 12}) {
                    var pose = new PoseStack();
                    pose.translate(slide, 0, 0);
                    pose.scale(scale, scale, 1);
                    var matrix = pose.last().pose();
                    var clip = PortraitFrame.clip(matrix, 11, 25, size);
                    assertEquals(new PortraitFrame.Clip(slide + 11 * scale, 25 * scale,
                            slide + (11 + size) * scale, (25 + size) * scale), clip);
                    PortraitFrame.position(pose, 11, 25, size);
                    // 8 像素的头部和外扩 0.25 像素的外层。
                    var top = matrix.transformPosition(new Vector3f(-4.25f, -8.25f, -4.25f).div(16));
                    var bottom = matrix.transformPosition(new Vector3f(4.25f, 0.25f, 4.25f).div(16));
                    assertTrue(clip.left() < top.x && top.x < bottom.x && bottom.x < clip.right());
                    assertTrue(clip.top() < top.y && top.y < bottom.y && bottom.y < clip.bottom());
                    assertTrue(top.z > bottom.z && bottom.z > 0);
                    assertEquals(1f, pose.last().normal().transform(new Vector3f(0, 0, -1)).z, 0f);
                }
            }
        }
    }

    @Test
    public void settlingWinnerClipFollowsPanelScaleAndJump() {
        var pose = new PoseStack();
        pose.translate(12, 6, 0);
        pose.scale(.95f, .95f, 1);
        assertEquals(new PortraitFrame.Clip(107, 82, 122, 97),
                PortraitFrame.clip(pose.last().pose(), 100, 84 - 4, 16));
    }
}
