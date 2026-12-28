package dev.gameplat.forge.network;

import dev.gameplat.common.game.colorcards.network.update.CardDelivery;
import dev.gameplat.common.game.colorcards.network.update.LeaderboardUpdate;
import dev.gameplat.common.game.colorcards.network.update.TabletopUpdate;
import dev.gameplat.common.game.doudizhu.network.DoudizhuTableUpdate;
import dev.gameplat.common.game.doudizhu.network.DoudizhuUpdate;
import dev.gameplat.common.game.doudizhu.network.PokerLeaderboardUpdate;
import dev.gameplat.common.game.texasholdem.network.HoldemLeaderboardUpdate;
import dev.gameplat.common.game.texasholdem.network.HoldemTableUpdate;
import dev.gameplat.common.game.texasholdem.network.HoldemUpdate;
import dev.gameplat.common.network.RoomUpdate;
import net.minecraft.network.Connection;

import java.util.Objects;
import java.util.function.BiConsumer;
import java.util.function.Consumer;

/** 两端注册同一套消息。只有客户端安装接收逻辑，独立服不解析界面类。 */
public record ClientboundHandlers(Consumer<RoomUpdate> room, BiConsumer<Connection, CardDelivery> cards,
                                  Consumer<LeaderboardUpdate> leaderboard,
                                  Consumer<PokerLeaderboardUpdate> pokerRanking,
                                  Consumer<HoldemLeaderboardUpdate> holdemRanking,
                                  BiConsumer<Connection, TabletopUpdate> tabletop,
                                  BiConsumer<Connection, DoudizhuUpdate> poker,
                                  BiConsumer<Connection, DoudizhuTableUpdate> pokerTable,
                                  BiConsumer<Connection, HoldemUpdate> holdem,
                                  BiConsumer<Connection, HoldemTableUpdate> holdemTable) {
    private static volatile ClientboundHandlers handlers;

    public static void install(ClientboundHandlers client) {
        handlers = Objects.requireNonNull(client);
    }

    static ClientboundHandlers current() {
        return Objects.requireNonNull(handlers, "Client setup has not installed packet handlers");
    }
}
