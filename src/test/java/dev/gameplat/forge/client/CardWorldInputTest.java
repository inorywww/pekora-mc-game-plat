package dev.gameplat.forge.client;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import org.junit.Test;

import static org.junit.Assert.*;
import static org.lwjgl.glfw.GLFW.*;

public class CardWorldInputTest {
    @Test
    public void suppressOnlyTheSecondLeftClickAcrossScreenRemoval() {
        var guard = new CardWorldInput.Handoff();
        assertFalse(guard.repeated(GLFW_MOUSE_BUTTON_LEFT, 0));
        guard.lastClick = 100;
        assertTrue(guard.repeated(GLFW_MOUSE_BUTTON_LEFT, 349));
        assertFalse(guard.repeated(GLFW_MOUSE_BUTTON_RIGHT, 101));
        assertFalse(guard.repeated(GLFW_MOUSE_BUTTON_LEFT, 350));
    }

    @Test
    public void keyboardUseHeldThroughHandoffRequiresReleaseButOtherBindingsRemainDown() {
        var guard = new CardWorldInput.Handoff();
        var use = new KeyMapping("test.use", InputConstants.Type.KEYSYM, GLFW_KEY_K, "test");
        var other = new KeyMapping("test.other", InputConstants.Type.KEYSYM, GLFW_KEY_L, "test");
        guard.keys.add(GLFW_KEY_K);
        use.setDown(true);
        other.setDown(true);
        guard.suppress(use);
        guard.suppress(other);
        assertFalse(use.isDown());
        assertTrue(other.isDown());
        guard.keys.remove(GLFW_KEY_K);
        use.setDown(true);
        guard.suppress(use);
        assertTrue(use.isDown());
    }
}
