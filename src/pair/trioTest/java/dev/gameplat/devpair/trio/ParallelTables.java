package dev.gameplat.devpair.trio;

import com.mojang.logging.LogUtils;
import dev.gameplat.common.game.colorcards.session.ColorCardsSession;
import dev.gameplat.common.game.colorcards.stats.ColorCardsStatsData;
import dev.gameplat.common.game.doudizhu.session.DoudizhuSession;
import dev.gameplat.common.game.doudizhu.stats.DoudizhuAccounting;
import dev.gameplat.common.world.table.TableBlockEntity;
import dev.gameplat.engine.games.colorcards.rules.ColorCards;
import dev.gameplat.engine.room.GameRoom;
import net.minecraft.server.level.ServerLevel;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import static dev.gameplat.devpair.trio.TrioRun.*;

/** 仅在已标记的自动化世界给另一张实体桌补两个逻辑席。三名客户端仍只操作自己的斗地主桌。 */
final class ParallelTables {
    private static final UUID D = new UUID(0, 41);
    private static final UUID E = new UUID(0, 42);
    private static final List<UUID> OPERATORS = List.of(D, E);
    private ColorCardsSession colors;
    private int plays;
    private boolean checked;

    void tick(ServerLevel level, DoudizhuSession poker) {
        if (checked) return;
        if (colors == null) {
            var table = (TableBlockEntity) level.getBlockEntity(COLORS);
            if (table == null || !ColorCards.GAME.equals(table.game()) || table.tableId().equals(poker.tableId())) {
                throw new IllegalStateException("Missing separate color table");
            }
            var room = table.room();
            if (room.join(D, 0) != GameRoom.JoinResult.JOINED || room.join(E, 2) != GameRoom.JoinResult.JOINED
                    || !room.setReady(E, true) || !room.requestStart(D, room.startRevision())) {
                throw new IllegalStateException("Could not start independent color room");
            }
            // 此种子允许两人只用合法普通单牌完成对局。时间和落盘由真实方块实体驱动。
            colors = ColorPairServer.startColors(table, Map.of(D, "ColorD", E, "ColorE"), 683);
            if (colors.roundId().equals(poker.roundId())) throw new IllegalStateException("Shared round");
            LogUtils.getLogger().info("[TRIO] PARALLEL poker={} colors={}", poker.roundId(), colors.roundId());
        }
        for (var actor : OPERATORS) {
            if (poker.hasParticipant(actor)) throw new IllegalStateException("Crossed operator");
            var decision = colors.view(actor).personal().flatMap(p -> p.decision()).orElse(null);
            if (decision == null) continue;
            // 副桌的自动操作也由牌桌计时执行，不能提交请求。
            if (decision.automatic()) break;
            var card = decision.playable().stream().filter(c -> c.number() >= 0).findFirst().orElseThrow();
            if (!colors.play(actor, decision.token(), List.of(card.id())).accepted()) {
                throw new IllegalStateException("Color action denied");
            }
            plays++;
            break;
        }
        for (var id : poker.seatChairs().keySet()) {
            UUID player = poker.operator(id).orElseThrow();
            if (colors.view(player).personal().isPresent()) throw new IllegalStateException("Foreign hand");
        }
        if (poker.round().settlement().isEmpty()) return;
        if (!colors.isSettled() || plays < 1) throw new IllegalStateException("Missing color result");
        var outcome = poker.round().settlement().orElseThrow();
        if (outcome.landlordWon() == FARMERS) throw new IllegalStateException("Unexpected winning side");
        LogUtils.getLogger().info("[TRIO] WINNER {} {}", FARMERS ? "farmers" : "landlord", outcome.spring());
        var accounting = DoudizhuAccounting.forServer(level.getServer());
        // 必须先检查真实牌桌的首笔入账，否则重送本身会补上漏记的结果。
        var rows = accounting.leaderboard();
        if (rows.size() != 3 || rows.stream().anyMatch(r -> r.games() != 1
                || r.points() != outcome.points().get(poker.seatOf(r.player()).orElseThrow())
                || r.wins() != (r.points() > 0 ? 1 : 0))) {
            throw new IllegalStateException("Missing or incorrect initial poker settlement");
        }
        String initial = signature(level);
        LogUtils.getLogger().info("[TRIO] INITIAL_SCORED round={}", poker.roundId());
        accounting.settle(poker);
        if (!initial.equals(signature(level))) {
            throw new IllegalStateException("Leaderboards changed after duplicate settlement");
        }
        mark("rankings", initial);
        checked = true;
        LogUtils.getLogger().info("[TRIO] BOTH_SCORED plays={} {}", plays, read("rankings"));
    }

    static String signature(ServerLevel level) {
        var stats = ColorCardsStatsData.get(level).totals();
        var poker = DoudizhuAccounting.forServer(level.getServer()).leaderboard();
        if (stats.size() != 2 || OPERATORS.stream().anyMatch(id -> !stats.containsKey(id) || stats.get(id).games() != 1)
                || stats.get(D).losses() != 1 || stats.get(E).wins() != 1
                || poker.size() != 3 || poker.stream().anyMatch(r -> OPERATORS.contains(r.player()) || r.games() != 1)) {
            throw new IllegalStateException("Mixed leaderboards");
        }
        return stats.get(D) + "/" + stats.get(E) + "/" + poker;
    }
}
