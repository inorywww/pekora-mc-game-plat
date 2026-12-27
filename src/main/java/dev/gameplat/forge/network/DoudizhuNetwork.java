package dev.gameplat.forge.network;

import dev.gameplat.common.game.doudizhu.network.DoudizhuRequest;
import dev.gameplat.common.game.doudizhu.network.DoudizhuTableUpdate;
import dev.gameplat.common.game.doudizhu.network.DoudizhuUpdate;
import dev.gameplat.common.game.doudizhu.network.DoudizhuView;
import dev.gameplat.common.game.doudizhu.network.Management;
import dev.gameplat.common.game.doudizhu.network.PokerCodec;
import dev.gameplat.common.game.doudizhu.network.PokerLeaderboardUpdate;
import dev.gameplat.common.game.doudizhu.stats.DoudizhuAccounting;
import dev.gameplat.common.game.doudizhu.sync.DoudizhuSync;
import dev.gameplat.common.network.LeaderboardRequest;
import dev.gameplat.common.world.room.PokerPanels;
import dev.gameplat.engine.games.doudizhu.cards.PokerCard;
import dev.gameplat.engine.games.doudizhu.round.Action;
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

import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

@Mod.EventBusSubscriber(modid = GamePlat.MOD_ID)
public final class DoudizhuNetwork {
    static final class Protocol {
        // v7 在 v6 的女仆身份映射之外，仅给当前决策者追加计时的毫秒偏移。
        static final String VERSION = "7";

        static boolean accepts(String remote) {
            return VERSION.equals(remote);
        }
    }

    private static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(
            ResourceLocation.tryBuild(GamePlat.MOD_ID, "doudizhu"),
            () -> Protocol.VERSION, Protocol::accepts, Protocol::accepts);
    private static final Map<ServerGamePacketListenerImpl, DoudizhuView> LAST = new WeakHashMap<>();

    private DoudizhuNetwork() {}

    public static void register() {
        CHANNEL.messageBuilder(DoudizhuUpdate.class, 0, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(PokerCodec::writeView).decoder(PokerCodec::readView)
                .consumerMainThread((msg, ctx) -> ClientboundHandlers.current().poker()
                        .accept(ctx.get().getNetworkManager(), msg)).add();
        CHANNEL.messageBuilder(DoudizhuTableUpdate.class, 1, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(PokerCodec::writeTable).decoder(PokerCodec::readTable)
                .consumerMainThread((msg, ctx) -> ClientboundHandlers.current().pokerTable()
                        .accept(ctx.get().getNetworkManager(), msg)).add();
        CHANNEL.messageBuilder(DoudizhuRequest.class, 2, NetworkDirection.PLAY_TO_SERVER)
                .encoder(DoudizhuRequest::encode).decoder(DoudizhuRequest::decode)
                .consumerMainThread((msg, ctx) -> {
                    var player = ctx.get().getSender();
                    if (player != null) DoudizhuSync.handle(player, msg);
                }).add();
        CHANNEL.messageBuilder(LeaderboardRequest.class, 3, NetworkDirection.PLAY_TO_SERVER)
                .encoder(LeaderboardRequest::encode).decoder(LeaderboardRequest::decode)
                .consumerMainThread((request, ctx) -> {
                    var player = ctx.get().getSender();
                    if (player != null) sendLeaderboard(player, request.sequence());
                }).add();
        CHANNEL.messageBuilder(PokerLeaderboardUpdate.class, 4, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(PokerLeaderboardUpdate::encode).decoder(PokerLeaderboardUpdate::decode)
                .consumerMainThread((msg, ctx) -> ClientboundHandlers.current().pokerRanking().accept(msg)).add();
    }

    public static void requestLeaderboard(LeaderboardRequest request) {
        CHANNEL.sendToServer(request);
    }

    private static void sendLeaderboard(ServerPlayer player, long sequence) {
        PokerLeaderboardUpdate reply;
        try {
            var ranking = DoudizhuAccounting.forServer(player.serverLevel().getServer()).leaderboard();
            reply = PokerLeaderboardUpdate.from(sequence, player.getUUID(), ranking);
        } catch (RuntimeException ex) {
            com.mojang.logging.LogUtils.getLogger().error("Cannot query Doudizhu leaderboard", ex);
            reply = new PokerLeaderboardUpdate(sequence, java.util.Optional.empty());
        }
        sendTo(player, reply);
    }

    public static void send(DoudizhuView view, Action action, List<PokerCard> cards) {
        CHANNEL.sendToServer(DoudizhuRequest.action(view, action, cards));
    }

    public static void manage(DoudizhuView view, Management action, int seat) {
        CHANNEL.sendToServer(DoudizhuRequest.manage(view, action, seat));
    }

    @SubscribeEvent
    public static void sync(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        PokerTableSync.tick(event.getServer(), DoudizhuNetwork::sendTo);
        for (var player : event.getServer().getPlayerList().getPlayers()) {
            var update = DoudizhuSync.current(player);
            if (update.view().isEmpty()) {
                PokerPanels.forget(player);
                if (LAST.remove(player.connection) == null) continue;
            } else {
                // 仍按原视图变化发包，精确计时不能让完整手牌每刻重发。
                var view = update.view().get();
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
