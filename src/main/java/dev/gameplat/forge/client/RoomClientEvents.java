package dev.gameplat.forge.client;

import dev.gameplat.common.client.ClientRoom;
import dev.gameplat.common.client.room.RoomPanel;
import dev.gameplat.common.client.room.RoomPanelScreen;
import dev.gameplat.common.network.RoomUpdate;
import dev.gameplat.common.network.RoomView;
import dev.gameplat.common.world.table.GameChairBlock;
import dev.gameplat.forge.GamePlat;
import dev.gameplat.forge.network.RoomNetwork;
import net.minecraft.client.Minecraft;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.event.RenderGuiEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.Optional;

@Mod.EventBusSubscriber(modid = GamePlat.MOD_ID, value = Dist.CLIENT)
public final class RoomClientEvents {
    private RoomClientEvents() {}

    @SubscribeEvent
    public static void onLogout(ClientPlayerNetworkEvent.LoggingOut event) {
        ClientRoom.replace(Optional.empty(), RoomUpdate.Panel.CLOSE);
    }

    @SubscribeEvent
    public static void onChairUse(PlayerInteractEvent.RightClickBlock event) {
        if (!event.getLevel().isClientSide || event.getEntity().isShiftKeyDown()) return;
        // 入座会转向桌子。阻止原版长按连用把同一次点击重复发送到桌面。
        if (event.getLevel().getBlockState(event.getPos()).getBlock() instanceof GameChairBlock) {
            Minecraft.getInstance().options.keyUse.setDown(false);
        }
    }

    @SubscribeEvent
    public static void updatePanel(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        var mc = Minecraft.getInstance();
        if (mc.screen != null && !(mc.screen instanceof RoomPanelScreen)) return;
        boolean visible = mc.player != null && mc.player.isAlive() && ClientRoom.expanded()
                && ClientRoom.current().filter(v -> v.dimension().equals(mc.level.dimension().location())).isPresent();
        if (!visible && mc.screen instanceof RoomPanelScreen) mc.setScreen(null);
        if (visible && mc.screen == null && mc.getOverlay() == null) {
            mc.setScreen(new RoomPanelScreen(RoomNetwork::sendAction));
        }
    }

    @SubscribeEvent
    public static void drawReadyHint(RenderGuiEvent.Post event) {
        var mc = Minecraft.getInstance();
        if (mc.screen != null || mc.getOverlay() != null || mc.options.hideGui || ClientRoom.expanded()
                || mc.player == null || !mc.player.isAlive()) return;
        ClientRoom.current()
                .filter(room -> room.dimension().equals(mc.level.dimension().location()))
                .filter(room -> room.action() == RoomView.Action.CANCEL_READY)
                .ifPresent(room -> RoomPanel.drawReadyHint(event.getGuiGraphics(), room));
    }
}
