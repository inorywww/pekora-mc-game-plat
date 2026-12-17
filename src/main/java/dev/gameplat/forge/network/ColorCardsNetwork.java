package dev.gameplat.forge.network;

import dev.gameplat.common.client.ClientColorCards;
import dev.gameplat.common.game.colorcards.ColorCardsSync;
import dev.gameplat.common.game.colorcards.network.ColorCardsActionRequest;
import dev.gameplat.common.game.colorcards.network.ColorCardsManageRequest;
import dev.gameplat.common.game.colorcards.network.ColorCardsSnapshot;
import dev.gameplat.common.game.colorcards.network.ColorCardsUpdate;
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
public final class ColorCardsNetwork {
    private static final String VERSION = "3";
    private static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(
            ResourceLocation.tryBuild(GamePlat.MOD_ID, "color_cards"),
            () -> VERSION, VERSION::equals, VERSION::equals);
    private static final Map<ServerPlayer, ColorCardsSnapshot> LAST = new WeakHashMap<>();

    private ColorCardsNetwork() {}

    public static void register() {
        CHANNEL.messageBuilder(ColorCardsUpdate.class, 0, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(ColorCardsUpdate::encode)
                .decoder(ColorCardsUpdate::decode)
                .consumerMainThread((msg, ctx) -> ClientColorCards.replace(msg.snapshot(), msg.panel()))
                .add();
        CHANNEL.messageBuilder(ColorCardsActionRequest.class, 1, NetworkDirection.PLAY_TO_SERVER)
                .encoder(ColorCardsActionRequest::encode)
                .decoder(ColorCardsActionRequest::decode)
                .consumerMainThread((request, ctx) -> {
                    var player = ctx.get().getSender();
                    if (player != null) ColorCardsSync.handleAction(player, request);
                }).add();
        CHANNEL.messageBuilder(ColorCardsManageRequest.class, 2, NetworkDirection.PLAY_TO_SERVER)
                .encoder(ColorCardsManageRequest::encode)
                .decoder(ColorCardsManageRequest::decode)
                .consumerMainThread((request, ctx) -> {
                    var player = ctx.get().getSender();
                    if (player != null) ColorCardsSync.handleManage(player, request);
                }).add();
    }

    public static void sendAction(ColorCardsActionRequest request) {
        CHANNEL.sendToServer(request);
    }

    public static void sendManage(ColorCardsManageRequest request) {
        CHANNEL.sendToServer(request);
    }

    @SubscribeEvent
    public static void sync(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        for (ServerPlayer player : event.getServer().getPlayerList().getPlayers()) {
            var snapshot = ColorCardsSync.current(player);
            var panel = ColorCardsSync.consumePanel(player, snapshot);
            if (snapshot.isEmpty()) {
                if (LAST.remove(player) == null) continue;
            } else {
                var next = snapshot.get();
                var prev = LAST.get(player);
                if (panel == ColorCardsUpdate.Panel.KEEP && next.sameSyncState(prev)) continue;
                LAST.put(player, next);
            }
            CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), new ColorCardsUpdate(snapshot, panel));
        }
    }
}
