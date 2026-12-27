package dev.gameplat.forge.client;

import com.mojang.blaze3d.platform.InputConstants;
import dev.gameplat.common.client.ClientColorCards;
import dev.gameplat.common.client.effect.EffectFrame;
import dev.gameplat.common.client.colorcards.input.CardInputMode.Surface;
import dev.gameplat.common.client.colorcards.input.CardPressGuard;
import dev.gameplat.common.client.colorcards.input.DiscardAim;
import dev.gameplat.common.client.colorcards.screen.ColorCardsScreen;
import dev.gameplat.common.client.colorcards.screen.OutsideManagementScreen;
import dev.gameplat.common.client.doudizhu.DoudizhuClient;
import dev.gameplat.common.client.doudizhu.DoudizhuScreen;
import dev.gameplat.common.client.input.CardShortcut;
import dev.gameplat.common.client.input.TableRecenter;
import dev.gameplat.common.client.room.RoomPanelScreen;
import dev.gameplat.forge.GamePlat;
import net.minecraft.Util;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.event.InputEvent;
import net.minecraftforge.client.event.ScreenEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.lwjgl.glfw.GLFW;

import java.util.HashSet;
import java.util.Set;

/** 世界等待时只监听桌游快捷键。其他按键和滚轮沿用原版及整合包处理。 */
@Mod.EventBusSubscriber(modid = GamePlat.MOD_ID, value = Dist.CLIENT)
public final class CardWorldInput {
    private static final TableRecenter AIM = new TableRecenter();
    private static final Handoff HANDOFF = new Handoff();

    private CardWorldInput() {}

    private static boolean waiting(Minecraft mc) {
        return mc.screen == null && RoomClientEvents.cardSurface(mc) == Surface.HUD;
    }

    @SubscribeEvent
    public static void key(InputEvent.Key event) {
        var mc = Minecraft.getInstance();
        if (event.getAction() == GLFW.GLFW_RELEASE) DoudizhuClient.releaseInspect(event.getKey());
        if (event.getAction() != GLFW.GLFW_REPEAT) HANDOFF.keys.remove(event.getKey());
        if (mc.screen != null) return;
        if (event.getAction() == GLFW.GLFW_REPEAT) suppressHeld(mc);
        if (event.getAction() == GLFW.GLFW_PRESS && (waiting(mc) || DoudizhuClient.canRecenter(mc))) {
            shortcut(mc, CardShortcut.keyboard(event.getKey(), event.getScanCode()), event.getKey());
        }
    }

    @SubscribeEvent
    public static void mouse(InputEvent.MouseButton.Pre event) {
        if (event.getAction() == GLFW.GLFW_RELEASE) DoudizhuClient.releaseInspect(~event.getButton());
        if (event.getAction() != GLFW.GLFW_PRESS) return;
        var mc = Minecraft.getInstance();
        if (mc.screen != null || mc.getOverlay() != null) return;
        int button = event.getButton();
        if (HANDOFF.repeated(button, Util.getMillis())
                || (waiting(mc) || DoudizhuClient.canRecenter(mc)) && shortcut(mc, CardShortcut.mouse(button), ~button)) {
            event.setCanceled(true);
        }
    }

    private static boolean shortcut(Minecraft mc, CardShortcut shortcut, int code) {
        if (DoudizhuClient.canRecenter(mc)) {
            if (shortcut == CardShortcut.RECENTER) return DoudizhuClient.recenter(mc);
            return shortcut == CardShortcut.INSPECT && DoudizhuClient.startInspect(mc, code);
        }
        switch (shortcut) {
            case NONE -> { return false; }
            case INSPECT -> {
                // 收起时仍有本人决策，不能借用等待查看入口重新抓取鼠标。
                if (ClientColorCards.folded()) return false;
                RoomClientEvents.openCards(mc, code);
            }
            case RECENTER -> {
                var view = ClientColorCards.current().orElseThrow();
                if (view.personal().isEmpty()) return false;
                AIM.start(mc, view.tableId(), view.roundId(),
                        () -> DiscardAim.target(mc, view));
            }
        }
        return true;
    }

    @SubscribeEvent
    public static void closing(ScreenEvent.Closing event) {
        if (event.getScreen() instanceof ColorCardsScreen screen) HANDOFF.lastClick = screen.lastLeftClick();
        else if (event.getScreen() instanceof OutsideManagementScreen outside) HANDOFF.lastClick = outside.lastLeftClick();
        else if (event.getScreen() instanceof DoudizhuScreen poker) HANDOFF.lastClick = poker.lastLeftClick();
        else if (!(event.getScreen() instanceof RoomPanelScreen)) return;
        // 原版重新抓取鼠标时可能按物理键恢复键盘绑定的攻击/使用，持续拦至松开。
        var mc = Minecraft.getInstance();
        remember(mc, mc.options.keyAttack);
        remember(mc, mc.options.keyUse);
    }

    static void consumeFurnitureUse(Minecraft mc) {
        remember(mc, mc.options.keyUse);
        mc.options.keyUse.setDown(false);
    }

    private static void remember(Minecraft mc, KeyMapping binding) {
        var key = binding.getKey();
        if (!binding.isUnbound() && key.getType() == InputConstants.Type.KEYSYM
                && InputConstants.isKeyDown(mc.getWindow().getWindow(), key.getValue())) {
            HANDOFF.keys.add(key.getValue());
        }
    }

    @SubscribeEvent
    public static void tick(TickEvent.ClientTickEvent event) {
        var mc = Minecraft.getInstance();
        if (event.phase == TickEvent.Phase.START && mc.screen == null) suppressHeld(mc);
        if (!waiting(mc)) AIM.cancel();
    }

    private static void suppressHeld(Minecraft mc) {
        if (HANDOFF.keys.isEmpty()) return;
        HANDOFF.keys.removeIf(code -> !InputConstants.isKeyDown(mc.getWindow().getWindow(), code));
        HANDOFF.suppress(mc.options.keyAttack);
        HANDOFF.suppress(mc.options.keyUse);
    }

    @SubscribeEvent
    public static void render(TickEvent.RenderTickEvent event) {
        if (event.phase == TickEvent.Phase.END) {
            EffectFrame.end();
            return;
        }
        EffectFrame.begin(Util.getMillis());
        var mc = Minecraft.getInstance();
        DoudizhuClient.updateAim(mc);
        if (waiting(mc)) ClientColorCards.current().ifPresent(s -> AIM.update(mc, s.tableId(), s.roundId(),
                    () -> DiscardAim.target(mc, s)));
        else AIM.cancel();
    }

    @SubscribeEvent
    public static void logout(ClientPlayerNetworkEvent.LoggingOut event) {
        AIM.cancel();
        HANDOFF.keys.clear();
        HANDOFF.lastClick = Long.MIN_VALUE;
    }

    static final class Handoff {
        final Set<Integer> keys = new HashSet<>();
        long lastClick = Long.MIN_VALUE;

        boolean repeated(int button, long now) {
            return button == GLFW.GLFW_MOUSE_BUTTON_LEFT && now < lastClick + CardPressGuard.DOUBLE_CLICK_MS;
        }

        void suppress(KeyMapping binding) {
            var key = binding.getKey();
            if (key.getType() != InputConstants.Type.KEYSYM || !keys.contains(key.getValue())) return;
            binding.setDown(false);
            while (binding.consumeClick()) { /* 丢弃本次长按产生的重复事件。 */ }
        }
    }
}
