package dev.gameplat.forge.client;

import dev.gameplat.common.client.ClientColorCards;
import dev.gameplat.common.client.ClientLeaderboard;
import dev.gameplat.common.client.ClientRoom;
import dev.gameplat.common.client.ClientTabletops;
import dev.gameplat.common.client.colorcards.audio.CardAudio;
import dev.gameplat.common.client.colorcards.screen.CollapsedHint;
import dev.gameplat.common.client.colorcards.screen.ColorCardsScreen;
import dev.gameplat.common.client.room.RoomPanel;
import dev.gameplat.common.client.room.RoomPanelScreen;
import dev.gameplat.common.network.RoomUpdate;
import dev.gameplat.common.network.RoomView;
import dev.gameplat.common.world.seat.GameChairBlock;
import dev.gameplat.forge.GamePlat;
import dev.gameplat.forge.network.ColorCardsNetwork;
import dev.gameplat.forge.network.RoomNetwork;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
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
    public static void onLogin(ClientPlayerNetworkEvent.LoggingIn event) {
        ClientTabletops.connect(event.getConnection());
    }

    @SubscribeEvent
    public static void onWorldUnload(net.minecraftforge.event.level.LevelEvent.Unload event) {
        if (event.getLevel().isClientSide()) ClientLeaderboard.clear();
        if (event.getLevel() instanceof ClientLevel level) {
            var dimension = level.dimension().location();
            CardAudio.clear(Minecraft.getInstance().getSoundManager());
            ClientTabletops.unload(dimension);
            ClientColorCards.unload(dimension);
            if (ClientRoom.current().filter(room -> room.dimension().equals(dimension)).isPresent()) {
                ClientRoom.replace(Optional.empty(), RoomUpdate.Panel.CLOSE);
            }
        }
    }

    @SubscribeEvent
    public static void onLogout(ClientPlayerNetworkEvent.LoggingOut event) {
        CardAudio.clear(Minecraft.getInstance().getSoundManager());
        ClientTabletops.disconnect();
        ClientLeaderboard.clear();
        ClientRoom.replace(Optional.empty(), RoomUpdate.Panel.CLOSE);
        ClientColorCards.disconnect();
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
        CardAudio.tick(mc, Util.getMillis());
        // 背包和聊天只接管输入，不中断已有请求的状态核对。
        if (mc.level != null && mc.player != null && mc.getConnection() != null) {
            ClientColorCards.pollRefresh(Util.getMillis()).ifPresent(ColorCardsNetwork::refresh);
        }
        if (mc.screen != null && !(mc.screen instanceof RoomPanelScreen) && !(mc.screen instanceof ColorCardsScreen)) {
            return;
        }
        boolean alive = mc.player != null && mc.level != null && mc.player.isAlive();
        boolean cardsVisible = alive && ClientColorCards.expanded()
                && (ClientColorCards.hasActiveMatch() || ClientColorCards.hasVisibleSettlement())
                && ClientColorCards.current()
                .filter(s -> s.dimension().equals(mc.level.dimension().location())).isPresent();
        if (cardsVisible) {
            if (!(mc.screen instanceof ColorCardsScreen) && mc.getOverlay() == null) {
                mc.setScreen(new ColorCardsScreen(ColorCardsNetwork::sendAction,
                        ColorCardsNetwork::sendManage, RoomNetwork::sendStopWatching));
            }
            return;
        }
        if (mc.screen instanceof ColorCardsScreen) {
            mc.setScreen(null);
        }

        boolean roomVisible = alive && ClientRoom.expanded()
                && ClientRoom.current().filter(v -> v.dimension().equals(mc.level.dimension().location())).isPresent();
        if (!roomVisible && mc.screen instanceof RoomPanelScreen) mc.setScreen(null);
        if (roomVisible && mc.screen == null && mc.getOverlay() == null) {
            mc.setScreen(new RoomPanelScreen(RoomNetwork::sendAction, RoomNetwork::sendStopWatching,
                    () -> ColorCardsNetwork.requestLeaderboard(ClientLeaderboard.begin())));
        }
    }

    @SubscribeEvent
    public static void drawReadyHint(RenderGuiEvent.Post event) {
        var mc = Minecraft.getInstance();
        if (mc.screen != null || mc.getOverlay() != null || mc.options.hideGui
                || mc.player == null || mc.level == null || !mc.player.isAlive()) return;
        if (ClientColorCards.hasActiveMatch() && !ClientColorCards.expanded()) {
            ClientColorCards.current()
                    .filter(s -> s.dimension().equals(mc.level.dimension().location()))
                    .filter(s -> s.personal().isPresent())
                    .ifPresent(s -> CollapsedHint.draw(event.getGuiGraphics(), s));
            return;
        }
        if (ClientRoom.expanded()) return;
        // Esc 立即释放鼠标。收起动效只借用当前房间快照，不在其他界面上方继续绘制。
        float opacity = ClientRoom.closingOpacity(Util.getMillis());
        if (opacity > 0 && ClientColorCards.current().isEmpty()) {
            ClientRoom.current().ifPresent(room -> RoomPanel.draw(event.getGuiGraphics(), room, -1, -1, opacity));
        }
        ClientRoom.current()
                .filter(room -> room.dimension().equals(mc.level.dimension().location()))
                .filter(room -> room.action() == RoomView.Action.CANCEL_READY)
                .ifPresent(room -> RoomPanel.drawReadyHint(event.getGuiGraphics(), room));
    }
}
