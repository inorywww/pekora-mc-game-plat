package dev.gameplat.forge.network;

import dev.gameplat.common.client.ClientRoom;
import dev.gameplat.common.network.RoomUpdate;
import dev.gameplat.common.network.RoomView;
import dev.gameplat.common.world.table.RoomViews;
import dev.gameplat.forge.GamePlat;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;

import java.util.Map;
import java.util.WeakHashMap;

@Mod.EventBusSubscriber(modid = GamePlat.MOD_ID)
public final class RoomNetwork {
    private static final String VERSION = "1";
    private static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(
            new ResourceLocation(GamePlat.MOD_ID, "room"), () -> VERSION, VERSION::equals, VERSION::equals);
    private static final Map<ServerPlayer, RoomView> LAST = new WeakHashMap<>();

    private RoomNetwork() {}

    public static void register() {
        CHANNEL.messageBuilder(RoomUpdate.class, 0, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(RoomUpdate::encode)
                .decoder(RoomUpdate::decode)
                .consumerMainThread((message, context) -> ClientRoom.replace(message.view()))
                .add();
    }

    @SubscribeEvent
    public static void sync(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        for (ServerPlayer player : event.getServer().getPlayerList().getPlayers()) {
            var view = RoomViews.current(player);
            // 只发送变化。按连接对应的玩家对象缓存，重连后重新发送完整视图。
            if (view.isEmpty()) {
                if (LAST.remove(player) == null) continue;
            } else {
                if (view.get().equals(LAST.get(player))) continue;
                LAST.put(player, view.get());
            }
            CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), new RoomUpdate(view));
        }
    }
}
