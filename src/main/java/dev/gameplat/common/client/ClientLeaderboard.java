package dev.gameplat.common.client;

import dev.gameplat.common.game.doudizhu.network.PokerLeaderboardUpdate;
import dev.gameplat.common.network.LeaderboardRequest;
import dev.gameplat.common.game.colorcards.network.update.LeaderboardUpdate;

import java.util.Optional;

/** 仅客户端主线程使用。跨世界不重置序号，避免旧连接的迟到响应覆盖新榜单。 */
public final class ClientLeaderboard {
    private static long sequence;
    private static boolean loading;
    private static boolean poker;
    private static Optional<PokerLeaderboardUpdate.Board> ranking = Optional.empty();
    private static Optional<LeaderboardUpdate.Board> current = Optional.empty();

    private ClientLeaderboard() {}

    public static LeaderboardRequest begin() {
        clear();
        loading = true;
        return new LeaderboardRequest(++sequence);
    }

    public static LeaderboardRequest beginPoker() {
        var request = begin();
        poker = true;
        return request;
    }

    public static void receivePoker(PokerLeaderboardUpdate update) {
        if (!poker || !loading || update.sequence() != sequence) return;
        loading = false;
        ranking = update.board();
    }

    public static boolean poker() { return poker; }

    public static Optional<PokerLeaderboardUpdate.Board> ranking() { return ranking; }

    public static void receive(LeaderboardUpdate update) {
        if (poker || !loading || update.sequence() != sequence) return;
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
        poker = false;
        ranking = Optional.empty();
        loading = false;
        current = Optional.empty();
    }
}
