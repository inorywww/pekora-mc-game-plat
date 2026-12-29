package dev.gameplat.forge.network;

import dev.gameplat.common.game.texasholdem.network.HoldemLeaderboardUpdate;
import dev.gameplat.common.game.texasholdem.network.HoldemRequest;
import dev.gameplat.common.game.texasholdem.network.HoldemState;
import dev.gameplat.common.game.texasholdem.network.HoldemTableUpdate;
import dev.gameplat.common.game.texasholdem.network.HoldemUpdate;
import dev.gameplat.common.game.texasholdem.stats.HoldemAccounting;
import dev.gameplat.common.game.texasholdem.sync.HoldemSync;
import dev.gameplat.common.network.LeaderboardRequest;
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
        static final String VERSION = "6";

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
                    if (player != null && !HoldemSync.handle(player, msg) && msg.kind() == HoldemRequest.Kind.BET) {
                        // 拒绝不一定改变公开状态。只向发起者返回本次请求编号与他当前有权看的视图。
                        var live = HoldemSync.current(player);
                        sendTo(player, new HoldemUpdate(live.state(), live.open(), live.time(), msg.sequence()));
                    }
                }).add();
        CHANNEL.messageBuilder(LeaderboardRequest.class, 3, NetworkDirection.PLAY_TO_SERVER)
                .encoder(LeaderboardRequest::encode).decoder(LeaderboardRequest::decode)
                .consumerMainThread((request, ctx) -> {
                    var player = ctx.get().getSender();
                    if (player != null) sendLeaderboard(player, request.sequence());
                }).add();
        CHANNEL.messageBuilder(HoldemLeaderboardUpdate.class, 4, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(HoldemLeaderboardUpdate::encode).decoder(HoldemLeaderboardUpdate::decode)
                .consumerMainThread((msg, ctx) -> ClientboundHandlers.current().holdemRanking().accept(msg)).add();
    }

    public static void requestLeaderboard(LeaderboardRequest request) {
        CHANNEL.sendToServer(request);
    }

    private static void sendLeaderboard(ServerPlayer player, long sequence) {
        HoldemLeaderboardUpdate reply;
        try {
            var ranking = HoldemAccounting.forServer(player.serverLevel().getServer()).leaderboard();
            reply = HoldemLeaderboardUpdate.from(sequence, player.getUUID(), ranking);
        } catch (RuntimeException ex) {
            com.mojang.logging.LogUtils.getLogger().error("Cannot query Holdem leaderboard", ex);
            reply = new HoldemLeaderboardUpdate(sequence, java.util.Optional.empty());
        }
        sendTo(player, reply);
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
