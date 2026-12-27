package dev.gameplat.common.client.effect;

import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexFormat;
import org.junit.Test;

import static org.junit.Assert.*;

public class LastCardMarkerTest {
    @Test
    public void noticeAndStandNeverOverlapAndRestoredSeatsDoNotReplay() {
        assertEquals(0, new LastCardMarker(0).alpha(), 0);
        assertEquals(.5f, new LastCardMarker(75).alpha(), .001f);
        assertEquals(1, new LastCardMarker(150).alpha(), 0);
        assertEquals(1, new LastCardMarker(1300).alpha(), 0);
        assertEquals(.5f, new LastCardMarker(1400).alpha(), .001f);
        assertEquals(0, new LastCardMarker(1499).scale(), 0);
        assertEquals(0, new LastCardMarker(1500).alpha(), 0);
        assertTrue(new LastCardMarker(1500).scale() > 0);
        assertTrue(new LastCardMarker(1610).scale() > 1);
        assertEquals(1, new LastCardMarker(1720).scale(), 0);
        assertEquals(1, new LastCardMarker(LastCardMarker.STEADY).scale(), 0);
        assertFalse(new LastCardMarker(LastCardMarker.STEADY).notifying());
    }

    @Test
    public void standStaysBesideItsCardInEveryFacingIncludingCorners() {
        for (var direction : net.minecraft.core.Direction.Plane.HORIZONTAL) {
            var layout = dev.gameplat.common.client.colorcards.tabletop.layout.TabletopLayout.forFacing(direction);
            for (int i = 0; i < 8; i++) {
                var hand = layout.hand(i);
                for (int j = 0; j < 8; j++) {
                    var p = LastCardMarker.base(hand.base(), hand.outward(), layout.hand(j).outward(), .26);
                    var delta = p.subtract(hand.base());
                    assertEquals(.26, Math.abs(delta.dot(hand.right())), .001);
                    assertEquals(.006, delta.y, .001);
                    assertTrue(p.distanceTo(layout.stock().anchor().base()) > .32);
                    assertTrue(p.distanceTo(hand.offset(0, .34, 0)) > .30);
                }
            }
        }
    }

    @Test
    public void standRendersOpaqueQuads() {
        var buffer = new BufferBuilder(32768);
        buffer.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR_TEX_LIGHTMAP);
        LastCardMarker.paint( new PoseStack().last(), buffer);
        var data = buffer.end();
        try {
            int size = data.drawState().vertexCount();
            var vertices = data.vertexBuffer();
            for (int i = 0; i < size; i++) {
                assertEquals(255, vertices.get(i * DefaultVertexFormat.POSITION_COLOR_TEX_LIGHTMAP.getVertexSize() + 15) & 255);
            }
            assertEquals(0, size % 4);
            assertTrue(size > 0);
        } finally {
            data.release();
        }
    }
}
