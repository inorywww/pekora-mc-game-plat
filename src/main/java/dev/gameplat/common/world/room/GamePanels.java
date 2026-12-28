package dev.gameplat.common.world.room;

import dev.gameplat.common.world.seat.ChairInteraction;
import dev.gameplat.common.world.table.TableBlockEntity;
import dev.gameplat.engine.GameId;
import dev.gameplat.engine.games.colorcards.rules.ColorCards;
import dev.gameplat.engine.games.doudizhu.Doudizhu;
import dev.gameplat.engine.games.texasholdem.TexasHoldem;
import dev.gameplat.engine.registry.BuiltInGames;
import net.minecraft.server.level.ServerPlayer;

import java.util.List;
import java.util.Map;
import java.util.function.BiConsumer;

/** 服务端从准备房间转入对局的通知。局外管理不复用在座者的展开请求。 */
record GamePanels(BiConsumer<TableBlockEntity, List<ServerPlayer>> started,
                  BiConsumer<ServerPlayer, TableBlockEntity> inspect,
                  BiConsumer<ServerPlayer, TableBlockEntity> outside,
                  boolean returnFromOtherChair) {
    private static final Map<GameId, GamePanels> PANELS = BuiltInGames.REGISTRY.bind(Map.of(
            ColorCards.GAME, new GamePanels(MatchPanels::onMatchStarted, MatchPanels::inspect, (player, table) -> {
                PokerPanels.forget(player);
                MatchPanels.requestOutside(player, table);
            }, true),
            // 斗地主新局由首份视图自动展开，显式展开仅用于归位或恢复。
            Doudizhu.GAME, new GamePanels((table, players) -> {}, PokerPanels::inspect, PokerPanels::inspect, false),
            TexasHoldem.GAME, new GamePanels((table, players) -> {}, HoldemPanels::inspect, HoldemPanels::outside, true)));

    static GamePanels forGame(GameId id) {
        var panels = PANELS.get(id);
        if (panels == null) throw new IllegalArgumentException("No panels for " + id.value());
        return panels;
    }

    void restore(ServerPlayer player, TableBlockEntity table, ChairInteraction chairs) {
        // 从独立椅或准备房间返回原局时，仍由椅子逻辑检查缺椅和跨局换座。
        if (returnFromOtherChair && RoomViews.subscribedTable(player).orElse(null) != table) {
            chairs.tryReturnToMatchSeat(player, table);
        } else {
            inspect.accept(player, table);
        }
    }
}
