package dev.gameplat.common.client;

import dev.gameplat.common.game.colorcards.network.update.LeaderboardUpdate;
import dev.gameplat.common.game.doudizhu.network.PokerLeaderboardUpdate;
import dev.gameplat.common.game.texasholdem.network.HoldemLeaderboardUpdate;
import dev.gameplat.common.network.LeaderboardRequest;
import dev.gameplat.common.network.RoomView;
import dev.gameplat.engine.GameId;
import dev.gameplat.engine.games.colorcards.rules.ColorCards;
import dev.gameplat.engine.games.doudizhu.Doudizhu;
import dev.gameplat.engine.games.texasholdem.TexasHoldem;
import dev.gameplat.engine.registry.BuiltInGames;

import java.util.Optional;

/** 榜单数据属于玩法。打开榜单的面板只属于发起请求的那张桌，切换世界不重置请求序号。 */
public final class ClientLeaderboard {
    private static long sequence;
    private static boolean loading;
    private static GameId game;
    private static RoomView source;
    private static Optional<PokerLeaderboardUpdate.Board> ranking = Optional.empty();
    private static Optional<HoldemLeaderboardUpdate.Board> holdem = Optional.empty();
    private static Optional<LeaderboardUpdate.Board> current = Optional.empty();

    private ClientLeaderboard() {}

    public static LeaderboardRequest begin(RoomView room) {
        var request = begin(room.game());
        source = room;
        return request;
    }

    /** 独立查榜不打开房间面板。 */
    public static LeaderboardRequest begin(GameId id) {
        if (BuiltInGames.REGISTRY.find(id).isEmpty()) throw new IllegalArgumentException("Unknown game: " + id);
        clear();
        game = id;
        loading = true;
        return new LeaderboardRequest(++sequence);
    }

    public static boolean openIn(RoomView room) {
        return source != null && source.sameTable(room);
    }

    static void roomChanged(Optional<RoomView> room) {
        if (source != null && room.filter(ClientLeaderboard::openIn).isEmpty()) clear();
    }

    public static void receivePoker(PokerLeaderboardUpdate update) {
        if (!Doudizhu.GAME.id().equals(game) || !loading || update.sequence() != sequence) return;
        loading = false;
        ranking = update.board();
    }

    public static Optional<PokerLeaderboardUpdate.Board> ranking() { return ranking; }

    public static void receiveHoldem(HoldemLeaderboardUpdate update) {
        if (!TexasHoldem.GAME.id().equals(game) || !loading || update.sequence() != sequence) return;
        loading = false;
        holdem = update.board();
    }

    public static Optional<HoldemLeaderboardUpdate.Board> holdem() { return holdem; }

    public static void receive(LeaderboardUpdate update) {
        if (!ColorCards.GAME.id().equals(game) || !loading || update.sequence() != sequence) return;
        loading = false;
        current = update.board();
    }

    public static boolean loading() {
        return loading;
    }

    public static Optional<LeaderboardUpdate.Board> current() {
        return current;
    }

    public static void clear() {
        game = null;
        source = null;
        ranking = Optional.empty();
        holdem = Optional.empty();
        loading = false;
        current = Optional.empty();
    }
}
