package dev.gameplat.forge.client.texasholdem;

import dev.gameplat.common.client.texasholdem.HoldemClient;
import dev.gameplat.forge.GamePlat;
import net.minecraft.client.Minecraft;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderGuiOverlayEvent;
import net.minecraftforge.client.event.RenderHandEvent;
import net.minecraftforge.client.event.RenderHighlightEvent;
import net.minecraftforge.client.gui.overlay.VanillaGuiOverlay;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** 局部取消本帧遮挡，保留原版输入、状态条和玩家的 F1 选项。 */
@Mod.EventBusSubscriber(modid = GamePlat.MOD_ID, value = Dist.CLIENT)
public final class HoldemTableView {
    private HoldemTableView() {}

    @SubscribeEvent
    public static void hand(RenderHandEvent event) {
        if (event.getItemStack().isEmpty() && HoldemClient.lookingAtTable(Minecraft.getInstance())) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void outline(RenderHighlightEvent.Block event) {
        var mc = Minecraft.getInstance();
        if (event.getTarget() == mc.hitResult && HoldemClient.lookingAtTable(mc)) event.setCanceled(true);
    }

    @SubscribeEvent
    public static void overlay(RenderGuiOverlayEvent.Pre event) {
        var id = event.getOverlay().id();
        boolean cross = VanillaGuiOverlay.CROSSHAIR.id().equals(id);
        if (!cross && !VanillaGuiOverlay.HOTBAR.id().equals(id)) return;
        var mc = Minecraft.getInstance();
        if (!cross && HoldemClient.leavingDecision(mc)) {
            event.setCanceled(true);
            return;
        }
        if (!HoldemClient.lookingAtTable(mc)) return;
        if (!cross) {
            for (int i = 0; i < 9; i++) {
                if (!mc.player.getInventory().getItem(i).isEmpty()) return;
            }
        }
        event.setCanceled(true);
    }
}
