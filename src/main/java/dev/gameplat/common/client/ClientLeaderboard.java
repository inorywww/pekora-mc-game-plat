package dev.gameplat.common.client;

import dev.gameplat.common.game.colorcards.network.request.LeaderboardRequest;
import dev.gameplat.common.game.colorcards.network.update.LeaderboardUpdate;

import java.util.Optional;

/** 仅客户端主线程使用。跨世界不重置序号，避免旧连接的迟到响应覆盖新榜单。 */
public final class ClientLeaderboard {
    private static long sequence;
    private static boolean loading;
    private static Optional<LeaderboardUpdate.Board> current = Optional.empty();

    private ClientLeaderboard() {}

    public static LeaderboardRequest begin() {
        current = Optional.empty();
        loading = true;
        return new LeaderboardRequest(++sequence);
    }

    public static void receive(LeaderboardUpdate update) {
        if (!loading || update.sequence() != sequence) return;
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
        loading = false;
        current = Optional.empty();
    }
}
