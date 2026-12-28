package dev.gameplat.devpair.trio;

import com.mojang.logging.LogUtils;
import dev.gameplat.common.game.colorcards.session.ColorCardsSession;
import dev.gameplat.common.game.doudizhu.session.DoudizhuSession;
import dev.gameplat.common.game.doudizhu.stats.DoudizhuAccounting;
import dev.gameplat.common.world.table.TableBlockEntity;
import dev.gameplat.engine.games.doudizhu.Doudizhu;
import dev.gameplat.engine.games.doudizhu.round.Phase;
import dev.gameplat.engine.room.GameRoom;
import net.minecraft.server.level.ServerLevel;

import java.util.Map;
import java.util.UUID;

import static dev.gameplat.devpair.trio.TrioRun.*;

/** 恢复服副桌模拟末手后、战绩落盘前中断。与转盘主桌共用一次停服和重启。 */
final class DoudizhuRecovery {
    private static final UUID A = new UUID(2, 1), B = new UUID(2, 2), C = new UUID(2, 3);
    private static boolean checked;

    private DoudizhuRecovery() {}

    static void check(ServerLevel level, boolean restoring) {
        if (checked) return;
        verify();
        if (!level.players().isEmpty()) throw new IllegalStateException("Expected empty recovery world");
        var center = CENTER.south(5);
        if (!restoring) TrioServer.placeTable(level, center, "doudizhu_table");
        if (!(level.getBlockEntity(center) instanceof TableBlockEntity table) || !Doudizhu.GAME.equals(table.game())) {
            throw new IllegalStateException("Missing recovery side table");
        }
        RecoveryLayout.check(level, center, restoring);
        var accounting = DoudizhuAccounting.forServer(level.getServer());
        if (!restoring) {
            var room = table.room();
            if (room.join(A, 0) != GameRoom.JoinResult.JOINED || room.join(B, 1) != GameRoom.JoinResult.JOINED
                    || room.join(C, 3) != GameRoom.JoinResult.JOINED || !room.setReady(B, true)
                    || !room.setReady(C, true) || !room.requestStart(A, room.startRevision())) {
                throw new IllegalStateException("Cannot prepare three seats");
            }
            table.startMatch(Map.of(A, "PokerA", B, "PokerB", C, "PokerC"), 20, 15, false);
            var session = table.activeSession(DoudizhuSession.class).orElseThrow();
            // 直接推进规则，故意跳过会话的结果通知，验证原地读档能补记。
            var round = session.round();
            for (int i = 0; i < 500 && round.phase() != Phase.FINISH; i++) round.advance(round.remainingMillis());
            if (round.phase() != Phase.FINISH || !accounting.leaderboard().isEmpty()) {
                throw new IllegalStateException("Expected unposted finish");
            }
            mark("poker-round", session.roundId());
            table.load(table.saveWithoutMetadata());
            table.setChanged();
        }
        var loaded = table.activeSession(DoudizhuSession.class).orElseThrow();
        var points = loaded.round().settlement().orElseThrow().points();
        var rows = accounting.leaderboard();
        if (!loaded.seatChairs().equals(Map.of(0, 0, 1, 1, 2, 3))) {
            throw new IllegalStateException("Reassigned physical chairs " + loaded.seatChairs());
        }
        if (!loaded.paused() || !loaded.roundId().toString().equals(read("poker-round"))
                || table.latestSession(ColorCardsSession.class).isPresent() || rows.size() != 3
                || rows.stream().anyMatch(row -> row.games() != 1
                || row.points() != points.get(loaded.seatOf(row.player()).orElseThrow()))) {
            throw new IllegalStateException("Wrong recovery session or duplicate score");
        }
        checked = true;
        LogUtils.getLogger().info("[P1] POKER_FINISH round={} restart={} scoredOnce=3", loaded.roundId(), restoring);
    }
}
