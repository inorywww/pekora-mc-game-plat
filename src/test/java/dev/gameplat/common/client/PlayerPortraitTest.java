package dev.gameplat.common.client;

import net.minecraft.client.resources.DefaultPlayerSkin;
import net.minecraft.resources.ResourceLocation;
import org.junit.Test;

import java.util.UUID;

import static org.junit.Assert.*;

public class PlayerPortraitTest {
    @Test
    public void missingSkinFallsBackAndNextLookupUsesCurrentPlayer() {
        var a = new UUID(1, 5);
        var b = new UUID(2, 6);
        var skin = ResourceLocation.tryParse("test:custom");
        assertEquals(DefaultPlayerSkin.getDefaultSkin(a), PlayerPortrait.resolve(a, id -> null));
        assertEquals(skin, PlayerPortrait.resolve(a, id -> skin));
        assertEquals(DefaultPlayerSkin.getDefaultSkin(b), PlayerPortrait.resolve(b, id -> id.equals(a) ? skin : null));
    }
}
