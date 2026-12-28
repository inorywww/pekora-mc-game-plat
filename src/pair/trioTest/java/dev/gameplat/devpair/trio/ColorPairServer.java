package dev.gameplat.devpair.trio;

import com.mojang.logging.LogUtils;
import dev.gameplat.common.game.colorcards.session.ColorCardsSession;
import dev.gameplat.common.game.colorcards.stats.ColorCardsStatsData;
import dev.gameplat.common.world.room.RoomViews;
import dev.gameplat.common.world.seat.SeatEntity;
import dev.gameplat.common.world.table.TableBlockEntity;
import dev.gameplat.engine.games.colorcards.rules.ColorCards;
import dev.gameplat.engine.games.colorcards.view.ColorCardsView.Action;
import dev.gameplat.engine.room.GameRoom;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import org.slf4j.Logger;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

import static dev.gameplat.devpair.trio.TrioRun.*;

/** 特定牌序的首局由两名已入座、已准备的真实玩家开局。重开仍走房主的正常网络请求。 */
final class ColorPairServer {
    private static final Logger LOG = LogUtils.getLogger();
    // 第 3、4 个窗口连续无法出牌，A 等满 3 秒，B 通过实际界面提前摸牌。
    private static final long SEED = 136910;
    private static Waiting active;
    private static long firstDraw, secondDraw;

    private record Waiting(long window, long start, int seat, int handSize, int stock, long elapsed) {}

    private ColorPairServer() {}

    /** 固定牌序的真人联调也走正式开局路径。 */
    static ColorCardsSession startColors(TableBlockEntity table, Map<UUID, String> names, long seed) {
        if (!ColorCards.GAME.equals(table.game())) throw new IllegalStateException("Expected color cards table");
        int mask = 0;
        for (var member : table.room().members()) mask |= 1 << member.chairIndex();
        table.startMatch(names, seed, mask, false);
        return table.activeSession(ColorCardsSession.class).orElseThrow();
    }

    static boolean tick(ServerLevel level, TableBlockEntity table) {
        var session = table.latestSession(ColorCardsSession.class).orElse(null);
        if (session == null) {
            start(level, table);
            return false;
        }
        String id = session.roundId().toString();
        if (!id.equals(read("first"))) {
            if (!has("verified")) throw new IllegalStateException("Rematch before settlement");
            if (!has("second")) {
                mark("second", id);
                LOG.info("[TRIO-COLOR] REMATCH {}", id);
            }
            if (!has("second-a") || !has("second-b")) return false;
            if (!id.equals(read("second-a")) || !id.equals(read("second-b"))) {
                throw new IllegalStateException("Clients disagree on rematch");
            }
            mark("complete", id);
            LOG.info("[TRIO-COLOR] PASS two clients verified timing, settlement and rematch {}", id);
            return true;
        }
        if (!session.isSettled()) {
            observe(session);
        } else if (!has("verified")) {
            var scores = ColorCardsStatsData.get(level).totals();
            if (firstDraw != 3 || secondDraw != 4 || active != null || scores.size() != 2
                    || scores.values().stream().anyMatch(s -> s.games() != 1)) {
                throw new IllegalStateException("Missing auto waits or settlement");
            }
            // 对局结束后才指定待比对的公开窗口，不向对手提前暴露任何自动操作。
            mark("verified", firstDraw + "," + secondDraw);
            LOG.info("[TRIO-COLOR] SETTLED {} windows={},{} games=1+1", id, firstDraw, secondDraw);
        }
        return false;
    }

    private static void start(ServerLevel level, TableBlockEntity table) {
        var room = table.room();
        if (room.members().size() != 2) return;
        var host = room.host().orElseThrow();
        if (room.checkStart(host) != GameRoom.StartCheck.ALLOWED) return;
        var names = new HashMap<UUID, String>();
        var players = new ArrayList<ServerPlayer>();
        for (var member : room.members()) {
            var player = level.getServer().getPlayerList().getPlayer(member.playerId());
            if (player == null || !(player.getVehicle() instanceof SeatEntity seat) || !seat.belongsTo(table)) return;
            players.add(player);
            names.put(member.playerId(), player.getGameProfile().getName());
        }
        if (!"TableA".equals(names.get(host)) || !names.containsValue("TableB") || has("first")
                || !room.requestStart(host, room.startRevision())) throw new IllegalStateException("Unexpected room");
        var session = startColors(table, names, SEED);
        for (var player : players) RoomViews.returnedToMatch(player, table);
        mark("first", session.roundId());
        LOG.info("[TRIO-COLOR] FIRST_ROUND {} seed={}", session.roundId(), SEED);
    }

    private static void observe(ColorCardsSession session) {
        var view = session.view(null);
        var table = view.table().orElseThrow();
        long window = table.timer().windowId();
        if (active != null) {
            int count = view.seats().stream().filter(s -> s.seat() == active.seat()).findFirst().orElseThrow().remaining();
            int delta = window == active.window() ? 0 : 1;
            if (count != active.handSize() + delta || table.stockSize() != active.stock() - delta) {
                throw new IllegalStateException("Premature or duplicated automatic draw");
            }
            if (delta == 0) return;
            long elapsed = active.elapsed() + TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - active.start());
            // 允许采样与服务端刻之间的误差。精确毫秒边界由可控时钟测试覆盖。
            boolean clicked = active.window() == 4;
            if (clicked ? elapsed >= 2900 : elapsed < 2900 || elapsed > 3800) {
                throw new IllegalStateException("Unexpected draw time " + elapsed);
            }
            if (firstDraw == 0) firstDraw = active.window();
            else if (secondDraw == 0) secondDraw = active.window();
            LOG.info("[TRIO-COLOR] {} window={} elapsedMs={}", clicked ? "CLICK_DRAW" : "WAIT_3S", active.window(), elapsed);
            active = null;
        }
        if (!table.timer().hasDecision()) return;
        var seat = view.seats().stream().filter(s -> s.seat() == table.actingSeat()).findFirst().orElseThrow();
        var decision = session.view(seat.player()).personal().orElseThrow().decision().orElse(null);
        if (decision == null || !decision.automatic()) return;
        if (!decision.actions().equals(Set.of(Action.DRAW)) || table.timer().durationMillis() != 30000
                || table.remainingMillis() < 27000) throw new IllegalStateException("Unexpected automatic window");
        active = new Waiting(window, System.nanoTime(), seat.seat(), seat.remaining(), table.stockSize(),
                30000 - table.remainingMillis());
        LOG.info("[TRIO-COLOR] WAIT_START window={} seat={} publicMs={}", window, seat.seat(), table.remainingMillis());
    }
}
