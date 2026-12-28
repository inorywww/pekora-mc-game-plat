package dev.gameplat.forge.client;

import dev.gameplat.forge.GamePlat;
import net.minecraft.client.Minecraft;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderGuiOverlayEvent;
import net.minecraftforge.client.gui.overlay.ForgeGui;
import net.minecraftforge.client.gui.overlay.VanillaGuiOverlay;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** RenderGuiEvent.Post 才能读到本帧生命、护甲、饥饿和氧气条实际占用的高度。 */
@Mod.EventBusSubscriber(modid = GamePlat.MOD_ID, value = Dist.CLIENT)
public final class CardHud {
    private CardHud() {}

    // 操作界面占用屏幕底边时，避免快捷栏从读条下方露出。收起、聊天和背包不干预原版 HUD。
    @SubscribeEvent
    public static void beforeOverlay(RenderGuiOverlayEvent.Pre event) {
        if (!VanillaGuiOverlay.HOTBAR.id().equals(event.getOverlay().id())) return;
        var mc = Minecraft.getInstance();
        var display = CardScreens.current(mc);
        if (display.hideHotbar() && CardScreens.activeScreen(mc, display)) event.setCanceled(true);
    }

    static int height(Minecraft mc) {
        if (mc.gameMode == null || !mc.gameMode.canHurtPlayer()) return 0;
        return mc.gui instanceof ForgeGui gui ? Math.max(gui.leftHeight, gui.rightHeight) : 52;
    }
}
