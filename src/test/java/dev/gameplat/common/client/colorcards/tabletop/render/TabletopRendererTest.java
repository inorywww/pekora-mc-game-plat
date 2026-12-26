package dev.gameplat.common.client.colorcards.tabletop.render;

import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexFormat;
import dev.gameplat.common.client.colorcards.card.CardFaceRenderer;
import dev.gameplat.common.client.colorcards.card.CardTextures;
import dev.gameplat.common.client.colorcards.tabletop.layout.PileProfile;
import dev.gameplat.common.client.colorcards.tabletop.layout.TabletopLayout;
import dev.gameplat.engine.games.colorcards.card.CardColor;
import dev.gameplat.engine.games.colorcards.card.CardKind;
import dev.gameplat.engine.games.colorcards.card.StandardDeck;
import dev.gameplat.engine.games.colorcards.view.PublicPiles;
import net.minecraft.resources.ResourceLocation;
import org.junit.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;

import static org.junit.Assert.*;

public class TabletopRendererTest {
    @Test
    public void worldAndHandUseSameTextureForEveryCopy() {
        for (var card : Arrays.stream(StandardDeck.values()).flatMap(d -> d.contents().stream()).toList()) {
            var piles = new PublicPiles(100, 1, card.kind(), card.number(), card.color(), false);
            assertEquals(CardTextures.faceLocation(card),
                    CardTextures.tabletopLocation(PileRenderer.textureCard(piles), piles.faceColor()));
            assertEquals(CardFaceRenderer.fillColor(card.color()), PileRenderer.fillColor(piles));
        }
    }

    @Test
    public void confirmedColorChangesOnlyWorldBackgroundAndTextureVariant() {
        for (var kind : new CardKind[]{CardKind.WILD, CardKind.WILD_DRAW_FOUR, CardKind.SHIELD}) {
            var neutral = new PublicPiles(100, 1, kind, -1, CardColor.NONE, kind != CardKind.SHIELD);
            var original = PileRenderer.textureCard(neutral);
            var path = CardTextures.faceLocation(original).getPath();
            assertEquals(CardFaceRenderer.fillColor(CardColor.NONE), PileRenderer.fillColor(neutral));
            for (var color : CardColor.values()) {
                var piles = new PublicPiles(100, 1, kind, -1, color, false);
                var symbol = PileRenderer.textureCard(piles);
                assertEquals(original, symbol);
                assertEquals(CardFaceRenderer.fillColor(color), PileRenderer.fillColor(piles));
                var expected = path.replace("/none/", "/" + color.name().toLowerCase(java.util.Locale.ROOT) + "/");
                assertEquals(expected, CardTextures.tabletopLocation(symbol, color).getPath());
            }
            assertEquals(path, CardTextures.faceLocation(original).getPath());
        }
    }

    @Test
    public void fallbackAndCustomTextureUseSameClosedThinBody() {
        for (int count : new int[]{1, 2, 4, 10, 107, 124}) {
            verifyMesh(count, false);
            verifyMesh(count, true);
        }
    }

    @Test
    public void flyingCardUsesSeparateFrontAndBackWithoutDuplicateSurfaces() {
        var back = CardTextures.backLocation();
        var face = CardTextures.faceLocation(StandardDeck.cards().get(0));
        for (boolean customFace : List.of(false, true)) {
            for (boolean customBack : List.of(false, true)) {
                var textures = new ArrayList<ResourceLocation>();
                var builder = new BufferBuilder(4096);
                builder.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.NEW_ENTITY);
                ThinCardModel.drawFlying(new PoseStack(), image -> {
                    textures.add(image);
                    return builder;
                }, 0, 0, 0xFFFFFFFF, customFace ? Optional.of(face) : Optional.empty(),
                        customBack ? Optional.of(back) : Optional.empty());
                var mesh = builder.end();
                try {
                    var white = textures.get(0);
                    var expected = new ArrayList<>(List.of(white));
                    if (customBack) expected.add(back);
                    if (customFace || customBack) expected.add(customFace ? face : white);
                    assertEquals(expected, textures);
                    int backQuads = customBack ? 1 : 5;
                    int faceQuads = customFace ? 1 : 5;
                    assertEquals((4 + backQuads + faceQuads) * 4, mesh.drawState().vertexCount());
                    int stride = DefaultVertexFormat.NEW_ENTITY.getVertexSize();
                    for (int i = 4; i < 4 + backQuads + faceQuads; i++) {
                        float z = vertex(mesh.vertexBuffer(), 4 * i * stride).z;
                        assertEquals(i < 4 + backQuads ? 0 : PileProfile.of(1).height(), z, 1e-6);
                    }
                } finally {
                    mesh.release();
                }
            }
        }
    }

    private void verifyMesh(int cards, boolean custom) {
        var profile = PileProfile.of(cards);
        var builder = new BufferBuilder(2048);
        builder.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.NEW_ENTITY);
        ThinCardModel.draw(new PoseStack(), type -> builder, 0, 0, profile, 0xFFFFFFFF,
                custom ? Optional.of(CardTextures.backLocation()) : Optional.empty());
        var mesh = builder.end();
        try {
            var vertices = mesh.vertexBuffer();
            int stride = DefaultVertexFormat.NEW_ENTITY.getVertexSize();
            int count = mesh.drawState().vertexCount();
            assertEquals((4 * profile.bands() + (custom ? 2 : 6)) * 4, count);
            double area = 0;
            for (int i = 0; i < count; i += 4) {
                var a = vertex(vertices, i * stride);
                var b = vertex(vertices, (i + 1) * stride);
                var c = vertex(vertices, (i + 2) * stride);
                var normal = b.sub(a).cross(c.sub(a));
                // 各面绕序朝外，正面边框与内层合计恰好覆盖一张牌。
                assertTrue(normal.dot(a.x, a.y, a.z - profile.height() / 2) > 0);
                if (normal.z > 0) {
                    assertEquals(profile.height(), a.z, 1e-6);
                    area += normal.z;
                }
            }
            assertEquals(TabletopLayout.CARD_WIDTH * TabletopLayout.CARD_HEIGHT, area, 1e-6);
        } finally {
            mesh.release();
        }
    }

    @Test
    public void emptyPileEmitsNothingAndFullDeckHasBoundedGeometry() {
        var empty = PileProfile.of(0);
        assertEquals(0, empty.height(), 0);
        ThinCardModel.draw(new PoseStack(), type -> { throw new AssertionError("Empty pile"); },
                0, 0, empty, 0, Optional.empty());
        assertEquals(0.012, PileProfile.of(1).height(), 1e-6);
        for (int n = 1; n <= 124; n++) {
            var profile = PileProfile.of(n);
            assertTrue(profile.height() > PileProfile.of(n - 1).height());
            assertTrue(profile.height() <= 0.20f);
            assertEquals(Math.min(n, 10), profile.bands());
        }
        assertEquals(0.20f, PileProfile.of(Integer.MAX_VALUE).height(), 0);
    }

    private static org.joml.Vector3f vertex(java.nio.ByteBuffer bytes, int offset) {
        return new org.joml.Vector3f(bytes.getFloat(offset), bytes.getFloat(offset + 4), bytes.getFloat(offset + 8));
    }
}
