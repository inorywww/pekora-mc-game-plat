package dev.gameplat.common.client.colorcards.tabletop.weather;

import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexFormat;
import dev.gameplat.common.client.colorcards.tabletop.layout.TabletopLayout;
import dev.gameplat.common.client.colorcards.tabletop.lightning.LightningModel;
import dev.gameplat.common.client.colorcards.tabletop.lightning.LightningModel.Cloud;
import dev.gameplat.common.client.colorcards.tabletop.scene.TabletopScene.LightningPhase;
import dev.gameplat.common.client.colorcards.tabletop.scene.TabletopScene.LightningState;
import dev.gameplat.common.client.colorcards.tabletop.scene.TabletopScene.LightningStrike;
import dev.gameplat.common.client.colorcards.tabletop.scene.TabletopScene.StrikeOutcome;
import net.minecraft.core.Direction;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.junit.Test;

import static org.junit.Assert.*;

public class StormPassTest {
    @Test
    public void copiesWorldViewIncludingRollAndReleasesItOnFrameOrModeChange() {
        var pass = new StormPass();
        var expected = new Matrix4f().rotateZ(.12f).rotateX(.23f).rotateY(.75f);
        var matrix = new Matrix4f(expected);
        pass.begin(true);
        pass.capture(matrix);
        matrix.identity();
        assertTrue(pass.late());
        assertTrue(expected.equals(pass.viewPose(0, 0).last().pose(), 1e-6f));
        pass.begin(false);
        assertFalse(pass.late());
        pass.begin(true);
        assertTrue(new Matrix4f().equals(pass.viewPose(0, -180).last().pose(), 1e-6f));
    }

    @Test
    public void missingSkyStageStillLooksDownTheCameraAxisWithoutASecondProjection() {
        var pass = new StormPass();
        pass.begin(true);
        for (int yaw = -180; yaw <= 180; yaw += 45) {
            for (int pitch : new int[]{-60, -5, 0, 35}) {
                float y = (float) Math.toRadians(yaw);
                float x = (float) Math.toRadians(pitch);
                var point = new Quaternionf().rotationYXZ(-y, x, 0).transform(0, 0, 4, new org.joml.Vector3f());
                var projected = pass.viewPose(pitch, yaw).last().pose().transformPosition(point);
                assertEquals(0, projected.x, 1e-5);
                assertEquals(0, projected.y, 1e-5);
                assertEquals(-4, projected.z, 1e-5);
            }
        }
    }

    @Test
    public void compatibleBatchKeepsPublicBoltsAndUsesOnlyOneCloudOnTheOwnersTable() {
        for (int chair = 0; chair < 8; chair++) {
            var held = new LightningState(LightningPhase.HELD, chair, -1, true, 8, false, 1, false);
            var strike = new LightningStrike(chair, StrikeOutcome.HAND_STRIKE, 8, 8, .22f, true);
            assertEquals(0, vertices(Cloud.select(false, false), held, null));
            assertEquals(0, vertices(Cloud.select(false, true), held, null));
            int shadow = vertices(Cloud.select(true, true), held, null);
            assertTrue(shadow > 0);
            assertTrue(vertices(Cloud.select(true, false), held, null) > shadow);
            assertTrue(vertices(Cloud.select(false, false), null, strike) > 0);
        }
    }

    // 与合成后绘制相同，主雷、分叉和辉光共用纯色顶点缓冲，不依赖实体材质。
    private static int vertices(Cloud cloud, LightningState held, LightningStrike strike) {
        var buffer = new BufferBuilder(32768);
        buffer.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
        LightningModel.draw(TabletopLayout.forFacing(Direction.NORTH), held, null, strike, 0, false, true, 400,
                cloud, new PoseStack().last(), buffer, () -> buffer, new Quaternionf(), 0);
        var mesh = buffer.end();
        try {
            int count = mesh.drawState().vertexCount();
            assertEquals(0, count % 4);
            assertEquals(count * 16, mesh.vertexBuffer().remaining());
            return count;
        } finally {
            mesh.release();
        }
    }
}
