package dev.gameplat.forge.client;

import com.mojang.blaze3d.platform.InputConstants;
import dev.gameplat.common.client.ClientColorCards;
import dev.gameplat.common.client.colorcards.input.CardInputMode.Surface;
import dev.gameplat.common.client.colorcards.screen.ColorCardsScreen;
import dev.gameplat.common.client.doudizhu.DoudizhuClient;
import dev.gameplat.common.client.input.CardShortcut;
import dev.gameplat.forge.GamePlat;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RegisterKeyMappingsEvent;
import net.minecraftforge.client.settings.IKeyConflictContext;
import net.minecraftforge.client.settings.KeyConflictContext;
import net.minecraftforge.client.settings.KeyModifier;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.lwjgl.glfw.GLFW;

import java.util.function.Predicate;

@Mod.EventBusSubscriber(modid = GamePlat.MOD_ID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class CardKeyRegistration {
    private CardKeyRegistration() {}

    private static final IKeyConflictContext MATCH = new IKeyConflictContext() {
        @Override
        public boolean isActive() {
            var mc = Minecraft.getInstance();
            if (DoudizhuClient.canRecenter(mc)) return true;
            boolean waiting = mc.screen == null && RoomClientEvents.cardSurface(mc) == Surface.HUD;
            return (waiting || mc.screen instanceof ColorCardsScreen) && mc.isWindowActive() && mc.getOverlay() == null
                    && ClientColorCards.expanded() && ClientColorCards.hasActiveMatch();
        }

        @Override
        public boolean conflicts(IKeyConflictContext other) {
            return other == this || other == KeyConflictContext.GUI
                    || other == KeyConflictContext.IN_GAME || other == KeyConflictContext.UNIVERSAL;
        }
    };

    @SubscribeEvent
    public static void register(RegisterKeyMappingsEvent event) {
        var inspect = bind(event, "inspect", GLFW.GLFW_KEY_LEFT_ALT);
        DoudizhuClient.inspectBinding(inspect::getTranslatedKeyMessage);
        var recenter = bind(event, "recenter", GLFW.GLFW_KEY_R);
        Predicate<KeyModifier> held = modifier -> modifier.isActive(MATCH);
        CardShortcut.install(key -> CardShortcut.resolve(
                matches(inspect, key, held), matches(recenter, key, held)));
    }

    static boolean matches(KeyMapping binding, InputConstants.Key key, Predicate<KeyModifier> held) {
        if (binding.isUnbound() || !key.equals(binding.getKey()) || !binding.getKeyConflictContext().isActive()) {
            return false;
        }
        var required = binding.getKeyModifier();
        if (required != KeyModifier.NONE) return held.test(required);

        // Forge 在 GUI 中会把单按 Alt 也视为组合键。仅排除主键自身，其他修饰键仍阻止匹配。
        for (var modifier : KeyModifier.getValues(false)) {
            if (held.test(modifier) && (key.getType() != InputConstants.Type.KEYSYM || !modifier.matches(key))) {
                return false;
            }
        }
        return true;
    }

    private static KeyMapping bind(RegisterKeyMappingsEvent event, String action, int code) {
        var key = new KeyMapping("key." + GamePlat.MOD_ID + "." + action, MATCH,
                InputConstants.Type.KEYSYM, code, "key.categories." + GamePlat.MOD_ID);
        event.register(key);
        return key;
    }
}
