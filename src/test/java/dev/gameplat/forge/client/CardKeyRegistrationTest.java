package dev.gameplat.forge.client;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.minecraftforge.client.settings.IKeyConflictContext;
import net.minecraftforge.client.settings.KeyModifier;
import org.junit.Test;

import java.util.Set;

import static net.minecraftforge.client.settings.KeyModifier.*;
import static org.junit.Assert.*;
import static org.lwjgl.glfw.GLFW.*;

public class CardKeyRegistrationTest {
    private boolean foreground = true;
    private final IKeyConflictContext context = new IKeyConflictContext() {
        @Override public boolean isActive() { return foreground; }
        @Override public boolean conflicts(IKeyConflictContext other) { return other == this; }
    };
    private final KeyMapping inspect = new KeyMapping("test.inspect", context,
            InputConstants.Type.KEYSYM, GLFW_KEY_LEFT_ALT, "test");

    private static InputConstants.Key key(int code) {
        return InputConstants.Type.KEYSYM.getOrCreate(code);
    }

    private boolean press(int code, KeyModifier... held) {
        return CardKeyRegistration.matches(inspect, key(code), Set.of(held)::contains);
    }

    @Test
    public void physicalAltAloneMatchesButOtherKeysAndModifiersDoNot() {
        assertTrue(press(GLFW_KEY_LEFT_ALT, ALT));
        assertFalse(press(GLFW_KEY_RIGHT_ALT, ALT));
        assertFalse(press(GLFW_KEY_LEFT_ALT, ALT, SHIFT));
        assertFalse(press(GLFW_KEY_LEFT_ALT, ALT, CONTROL));
        foreground = false;
        assertFalse(press(GLFW_KEY_LEFT_ALT, ALT));
    }

    @Test
    public void rebindingOrUnbindingReplacesTheDefaultImmediately() {
        inspect.setKeyModifierAndCode(NONE, key(GLFW_KEY_RIGHT_SHIFT));
        assertFalse(press(GLFW_KEY_LEFT_ALT, ALT));
        assertTrue(press(GLFW_KEY_RIGHT_SHIFT, SHIFT));
        assertFalse(press(GLFW_KEY_LEFT_SHIFT, SHIFT));
        inspect.setKeyModifierAndCode(NONE, InputConstants.UNKNOWN);
        assertFalse(press(GLFW_KEY_UNKNOWN));
        assertFalse(press(GLFW_KEY_LEFT_ALT, ALT));
    }

    @Test
    public void plainKeyAndExplicitCombinationRemainDistinct() {
        inspect.setKeyModifierAndCode(NONE, key(GLFW_KEY_R));
        assertTrue(press(GLFW_KEY_R));
        assertFalse(press(GLFW_KEY_R, ALT));
        inspect.setKeyModifierAndCode(ALT, key(GLFW_KEY_R));
        assertFalse(press(GLFW_KEY_R));
        assertFalse(press(GLFW_KEY_R, SHIFT));
        assertTrue(press(GLFW_KEY_R, ALT));
        assertTrue(press(GLFW_KEY_R, ALT, SHIFT));
        assertFalse(press(GLFW_KEY_LEFT_ALT, ALT));
    }

    @Test
    public void mouseAndScanCodesNeverStandInForModifierKeys() {
        var mouse = InputConstants.Type.MOUSE.getOrCreate(GLFW_MOUSE_BUTTON_4);
        inspect.setKeyModifierAndCode(NONE, mouse);
        assertTrue(CardKeyRegistration.matches(inspect, mouse, m -> false));
        assertFalse(CardKeyRegistration.matches(inspect, mouse, m -> m == ALT));
        var scan = InputConstants.Type.SCANCODE.getOrCreate(GLFW_KEY_LEFT_ALT);
        inspect.setKeyModifierAndCode(NONE, scan);
        assertFalse(CardKeyRegistration.matches(inspect, scan, m -> m == ALT));
        assertFalse(press(GLFW_KEY_LEFT_ALT, ALT));
    }
}
