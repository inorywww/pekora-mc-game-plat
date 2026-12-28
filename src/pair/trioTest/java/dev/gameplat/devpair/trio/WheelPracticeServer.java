package dev.gameplat.devpair.trio;

import com.mojang.logging.LogUtils;
import dev.gameplat.common.world.room.RoomViews;
import dev.gameplat.common.world.seat.SeatEntity;
import dev.gameplat.common.world.table.TableBlockEntity;
import dev.gameplat.engine.games.colorcards.card.CardKind;
import dev.gameplat.engine.room.GameRoom;
import net.minecraft.server.level.ServerLevel;
import org.slf4j.Logger;

import java.util.Map;

/** 仅在隔离练习桌替 TableB 开局，TableA 每局都需亲自准备。 */
final class WheelPracticeServer {
    private static final Logger LOG = LogUtils.getLogger();
    // 引擎按椅位而非加入顺序确定先手。两组牌序均为 A 先手、四张转盘、首翻数字牌。
    // 首局的四次旋转可覆盖全部摸牌量，重开后轮换种子，仍由引擎正常抽取落点。
    private static final long[] A_BEFORE_B = {20138438, 5039422, 11888521, 9313200, 11347691, 11961038, 29836111, 42359474};
    private static final long[] B_BEFORE_A = {585721, 640789, 787381, 2684424, 3044255, 5729892, 5829040, 11470200};
    private static int round;

    private WheelPracticeServer() {}

    static void tick(ServerLevel level, TableBlockEntity table) {
        if (table.hasActiveMatch() || table.hasBlockedCorruptSnapshot()) return;
        var room = table.room();
        var members = room.members();
        if (members.size() != 2) return;
        var host = members.get(0);
        var guest = members.get(1);
        if (room.checkStart(host.playerId()) != GameRoom.StartCheck.ALLOWED) return;

        var players = level.getServer().getPlayerList();
        var a = players.getPlayer(guest.playerId());
        var b = players.getPlayer(host.playerId());
        if (a == null || b == null || !"TableA".equals(a.getGameProfile().getName())
                || !"TableB".equals(b.getGameProfile().getName())
                || !(a.getVehicle() instanceof SeatEntity seatA) || !seatA.belongsTo(table)
                || !(b.getVehicle() instanceof SeatEntity seatB) || !seatB.belongsTo(table)
                || !room.requestStart(host.playerId(), room.startRevision())) return;

        var seeds = guest.chairIndex() < host.chairIndex() ? A_BEFORE_B : B_BEFORE_A;
        long seed = seeds[round++ % seeds.length];
        var session = ColorPairServer.startColors(table, Map.of(a.getUUID(), "TableA", b.getUUID(), "TableB"), seed);
        var view = session.view(a.getUUID());
        var hand = view.personal().orElseThrow();
        if (view.table().orElseThrow().actingSeat() != hand.seat()
                || hand.hand().stream().filter(c -> c.kind() == CardKind.WHEEL).count() != 4) {
            throw new IllegalStateException("Wheel practice opening changed for seed " + seed);
        }
        RoomViews.returnedToMatch(a, table);
        RoomViews.returnedToMatch(b, table);
        LOG.info("[WHEEL-PRACTICE] ROUND {} seed={} TableA first, 4 wheels", session.roundId(), seed);
    }
}
