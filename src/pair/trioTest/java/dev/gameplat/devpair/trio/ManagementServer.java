package dev.gameplat.devpair.trio;

import com.mojang.logging.LogUtils;
import dev.gameplat.common.game.colorcards.session.ColorCardsSession;
import dev.gameplat.common.game.colorcards.sync.ColorCardsAccess;
import dev.gameplat.common.game.colorcards.sync.ColorCardsSync;
import dev.gameplat.common.world.room.RoomViews;
import dev.gameplat.common.world.seat.SeatEntity;
import dev.gameplat.common.world.table.TableBlockEntity;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Blocks;
import org.slf4j.Logger;

import java.util.UUID;

import static dev.gameplat.devpair.trio.TrioRun.*;

/** 末局之后从真实房间再开一局。只在专用世界定位玩家，不改 OP 或队伍权限。 */
final class ManagementServer {
    private static final Logger LOG = LogUtils.getLogger();
    private static ManagementStep step;
    private static int ticks;
    private static UUID round;
    private static int chairSeat;

    private ManagementServer() {}

    static void start() {
        next(ManagementStep.RESTART);
    }

    private static void next(ManagementStep value) {
        step = value;
        ticks = 0;
        LOG.info("[GF1] {}", step);
        mark("gf1", step);
    }

    static boolean tick(TableBlockEntity table, ServerPlayer b, ServerPlayer c) {
        if (++ticks > 600) throw new IllegalStateException("GF1 timeout at " + step);
        if (step == ManagementStep.CHECK) {
            if (table.latestSession(ColorCardsSession.class).isPresent() || table.room().members().size() != 2
                    || ColorCardsAccess.current(c).isPresent()) throw new IllegalStateException("Bad reset");
            if (!has("clean-a") || !has("clean-b") || !has("clean-c")) return false;
            LOG.info("[GF1] PASS rematch={} denied, cancelled, left range, took seat, returned, cleared", round);
            return true;
        }
        if (step == ManagementStep.CLEAR && table.latestSession(ColorCardsSession.class).isEmpty()) {
            next(ManagementStep.CHECK);
            return false;
        }
        if (step == ManagementStep.RESTART && !table.hasActiveMatch()) return false;
        var session = table.activeSession(ColorCardsSession.class).orElseThrow();
        if (round != null && !round.equals(session.roundId())) throw new IllegalStateException("Unexpected replacement");
        if (!c.isPassenger() && ColorCardsSync.current(c).isPresent()) throw new IllegalStateException("Unseated view");
        switch (step) {
            case RESTART -> {
                round = session.roundId();
                chairSeat = session.seatOf(b.getUUID()).orElseThrow();
                // 无人让座时双手空着潜行右键也不能取得授权。
                c.setShiftKeyDown(true);
                try {
                    RoomViews.inspect(c, table);
                } finally {
                    c.setShiftKeyDown(false);
                }
                if (ColorCardsAccess.current(c).isPresent()) throw new IllegalStateException("Unexpected permission");
                next(ManagementStep.YIELD);
            }
            case YIELD -> {
                if (!session.isVacant(chairSeat) || b.isPassenger()) return false;
                RoomViews.inspect(c, table);
                if (ColorCardsAccess.current(c).isPresent() || ColorCardsSync.current(b).isPresent()) {
                    throw new IllegalStateException("Ordinary click or former seat granted access");
                }
                next(ManagementStep.CANCEL);
            }
            case CANCEL -> {
                if (has("cancel-access") && ColorCardsAccess.current(c).isEmpty()) next(ManagementStep.LEAVE);
            }
            case LEAVE -> {
                if (!has("leave-access")) return false;
                if (ColorCardsAccess.current(c).isEmpty()) throw new IllegalStateException("No active menu");
                var pos = CENTER.east(10);
                c.serverLevel().setBlockAndUpdate(pos.below(), Blocks.OAK_PLANKS.defaultBlockState());
                c.teleportTo(pos.getX() + .5, pos.getY(), pos.getZ() + .5);
                next(ManagementStep.OUT_OF_RANGE);
            }
            case OUT_OF_RANGE -> {
                if (!has("left-access")) return false;
                if (ColorCardsAccess.current(c).isPresent()) throw new IllegalStateException("Stale menu");
                var pos = CENTER.east(3);
                c.teleportTo(pos.getX() + .5, pos.getY(), pos.getZ() + .5);
                next(ManagementStep.TAKE_OVER);
            }
            case TAKE_OVER, RETURN -> {
                if (!c.isPassenger() || !has(step + "-seated")) return false;
                if (!(c.getVehicle() instanceof SeatEntity seat) || !seat.belongsTo(table)
                        || session.seatOf(c.getUUID()).orElseThrow() != chairSeat || session.hasParticipant(b.getUUID())
                        || ColorCardsSync.current(b).isPresent() || ColorCardsAccess.current(c).isPresent()) {
                    throw new IllegalStateException("Wrong seat owner after " + step);
                }
                if (step == ManagementStep.TAKE_OVER) {
                    c.stopRiding();
                    next(ManagementStep.RETURN);
                } else next(ManagementStep.CLEAR);
            }
            case CLEAR -> { }
        }
        return false;
    }
}
