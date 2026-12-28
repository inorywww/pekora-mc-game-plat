package dev.gameplat.forge.network;

import dev.gameplat.common.game.texasholdem.network.HoldemRequest;
import dev.gameplat.common.game.texasholdem.network.HoldemState;
import dev.gameplat.common.game.texasholdem.network.HoldemTableUpdate;
import dev.gameplat.common.game.texasholdem.network.HoldemUpdate;
import dev.gameplat.common.game.texasholdem.sync.HoldemSync;
import dev.gameplat.forge.GamePlat;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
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
public final class HoldemNetwork {
    static final class Protocol {
        static final String VERSION = "2";

        static boolean accepts(String remote) {
            return VERSION.equals(remote);
        }
    }

    private static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(
            ResourceLocation.tryBuild(GamePlat.MOD_ID, "texas_holdem"),
            () -> Protocol.VERSION, Protocol::accepts, Protocol::accepts);
    private static final Map<ServerGamePacketListenerImpl, HoldemState> LAST = new WeakHashMap<>();

    private HoldemNetwork() {}

    public static void register() {
        CHANNEL.messageBuilder(HoldemUpdate.class, 0, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(HoldemUpdate::encode).decoder(HoldemUpdate::decode)
                .consumerMainThread((msg, ctx) -> ClientboundHandlers.current().holdem()
                        .accept(ctx.get().getNetworkManager(), msg)).add();
        CHANNEL.messageBuilder(HoldemTableUpdate.class, 1, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(HoldemTableUpdate::encode).decoder(HoldemTableUpdate::decode)
                .consumerMainThread((msg, ctx) -> ClientboundHandlers.current().holdemTable()
                        .accept(ctx.get().getNetworkManager(), msg)).add();
        CHANNEL.messageBuilder(HoldemRequest.class, 2, NetworkDirection.PLAY_TO_SERVER)
                .encoder(HoldemRequest::encode).decoder(HoldemRequest::decode)
                .consumerMainThread((msg, ctx) -> {
                    var player = ctx.get().getSender();
                    if (player != null) HoldemSync.handle(player, msg);
                }).add();
    }

    public static void send(HoldemRequest request) {
        CHANNEL.sendToServer(request);
    }

    @SubscribeEvent
    public static void sync(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        HoldemTableSync.tick(event.getServer(), HoldemNetwork::sendTo);
        for (var player : event.getServer().getPlayerList().getPlayers()) {
            var update = HoldemSync.current(player);
            if (update.state().isEmpty()) {
                if (LAST.remove(player.connection) == null) continue;
            } else {
                var view = update.state().get();
                if (!update.open() && view.equals(LAST.get(player.connection))) continue;
                LAST.put(player.connection, view);
            }
            sendTo(player, update);
        }
    }

    private static void sendTo(ServerPlayer player, Object update) {
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), update);
    }
}
