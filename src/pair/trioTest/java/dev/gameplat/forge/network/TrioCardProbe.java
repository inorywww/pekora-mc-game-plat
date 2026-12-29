package dev.gameplat.forge.network;

import dev.gameplat.common.game.colorcards.network.update.CardDelivery;

import java.util.function.Consumer;

/** 仅在三端专用客户端使用。先记录解码后的实包，再原样交给正式处理器，避免缓存过滤掩盖多发。 */
public final class TrioCardProbe {
    private TrioCardProbe() {}

    public static void install(Consumer<CardDelivery> probe) {
        var handlers = ClientboundHandlers.current();
        ClientboundHandlers.install(new ClientboundHandlers(handlers.room(), (source, delivery) -> {
            probe.accept(delivery);
            handlers.cards().accept(source, delivery);
        }, handlers.leaderboard(), handlers.pokerRanking(), handlers.holdemRanking(), handlers.tabletop(),
                handlers.poker(), handlers.pokerTable(), handlers.holdem(), handlers.holdemTable()));
    }
}
