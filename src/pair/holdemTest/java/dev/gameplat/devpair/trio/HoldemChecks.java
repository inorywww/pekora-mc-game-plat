package dev.gameplat.devpair.trio;

import com.mojang.logging.LogUtils;
import dev.gameplat.common.compat.TeamAccess;
import dev.gameplat.common.game.colorcards.network.request.ColorCardsManageRequest;
import dev.gameplat.common.game.colorcards.session.ColorCardsSession;
import dev.gameplat.common.game.colorcards.sync.ColorCardsSync;
import dev.gameplat.common.game.doudizhu.network.DoudizhuRequest;
import dev.gameplat.common.game.doudizhu.network.Management;
import dev.gameplat.common.game.doudizhu.session.DoudizhuSession;
import dev.gameplat.common.game.doudizhu.sync.DoudizhuSync;
import dev.gameplat.common.game.texasholdem.network.HoldemRequest;
import dev.gameplat.common.game.texasholdem.session.HoldemSession;
import dev.gameplat.common.game.texasholdem.sync.HoldemSync;
import dev.gameplat.common.network.ReadyRequest;
import dev.gameplat.common.network.StartRequest;
import dev.gameplat.common.world.room.RoomViews;
import dev.gameplat.common.world.seat.SeatEntity;
import dev.gameplat.common.world.table.TableBlockEntity;
import dev.gameplat.common.world.table.TableSeats;
import dev.gameplat.engine.GameDefinition;
import dev.gameplat.engine.games.doudizhu.Doudizhu;
import dev.gameplat.engine.games.texasholdem.HoldemSnapshot;
import dev.gameplat.engine.games.texasholdem.TexasHoldem;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static dev.gameplat.common.game.texasholdem.network.HoldemRequest.Kind.*;

final class HoldemChecks {
    private static final BlockPos EDGE = new BlockPos(511, 100, 511);
    private static TableBlockEntity remote;
    private static HoldemSnapshot saved;
    private static UUID id, round;

    static void check(boolean ok, String what) {
        if (!ok) throw new IllegalStateException("[H5] " + what);
    }

    static void prepare(ServerLevel level) {
        // 远离出生点和所有玩家，不加区块票，等真实卸载后再查桌。
        remote = HoldemPlacement.place(level, EDGE, TexasHoldem.GAME, Direction.EAST);
        var first = UUID.randomUUID();
        var second = UUID.randomUUID();
        remote.room().join(first, 0);
        remote.room().join(second, 4);
        remote.startMatch(Map.of(first, "First", second, "Second"), 42, 255, false);
        var session = remote.activeSession(HoldemSession.class).orElseThrow();
        check(session.match().finishDeal(1, 0), "remote table deal");
        var actor = session.match().actor().orElseThrow();
        var player = session.members().stream().filter(m -> m.seatId() == actor).findFirst().orElseThrow().playerId();
        check(session.submit(player, session.token(),
                dev.gameplat.engine.games.texasholdem.betting.BetDecision.Action.RAISE, 120), "raise before load");
        id = remote.tableId();
        round = session.roundId();
        saved = session.match().snapshot();
        remote.load(remote.saveWithFullMetadata());
        check(session.controls().closed(), "stale session");
        verify(remote);
    }

    static boolean reloaded(ServerLevel level) {
        if (!remote.isRemoved()) return false;
        for (var pos : List.of(EDGE, EDGE.south(3), EDGE.east(2), EDGE.south(3).east(2))) level.getChunkAt(pos);
        var next = (TableBlockEntity) level.getBlockEntity(EDGE);
        check(next != null && next != remote && TableSeats.at(level, EDGE).size() == 8, "chunk reload");
        verify(next);
        LogUtils.getLogger().info("[H5] RELOAD inplace+chunks=4 chairs=8 paused=true deck+decision+round=same");
        return true;
    }

    private static void verify(TableBlockEntity table) {
        var restored = table.activeSession(HoldemSession.class).orElseThrow();
        check(restored.paused() && table.tableId().equals(id) && restored.roundId().equals(round)
                && saved.equals(restored.match().snapshot()), "changed snapshot");
        check(!table.getUpdateTag().contains("MatchSnapshot"), "private block update");
    }

    static void leave(ServerPlayer player) {
        if (player.getVehicle() instanceof SeatEntity seat) seat.dismountAndDiscard();
    }

    static void old(ServerLevel level, GameDefinition game, ServerPlayer a, ServerPlayer b, ServerPlayer c) {
        boolean poker = game.equals(Doudizhu.GAME);
        var center = new BlockPos(8, 100, poker ? 20 : -4);
        var table = HoldemPlacement.place(level, center, game, poker ? Direction.EAST : Direction.NORTH);
        var seats = TableSeats.at(level, center);
        RoomViews.sit(a, seats.get(0).chair());
        RoomViews.sit(b, seats.get(2).chair());
        RoomViews.handleReady(b, ReadyRequest.from(RoomViews.current(b).orElseThrow()).orElseThrow());
        RoomViews.handleStart(a, StartRequest.from(RoomViews.current(a).orElseThrow(), poker).orElseThrow());
        var s = table.activeSeats().orElseThrow();
        int seat = s.seatOf(b.getUUID()).orElseThrow();
        leave(b);
        RoomViews.sit(b, seats.get(0).chair());
        check(table.occupant(seats.get(2).chair()) == b, "old return");
        check(poker ? ((DoudizhuSession) s).yieldSeat(b.getUUID()) : ((ColorCardsSession) s).yieldSeat(b.getUUID()), "yield");
        leave(b);
        check(RoomViews.seatReplacement(c, table, seats.get(2).index()), "replacement mount");
        check(poker ? ((DoudizhuSession) s).takeOverSeat(seat, c.getUUID(), "TableC", false)
                : ((ColorCardsSession) s).takeOverSeat(seat, c.getUUID(), "TableC", false), "takeover");
        check(s.seatOf(b.getUUID()).isEmpty() && s.seatOf(c.getUUID()).orElseThrow() == seat, "binding");
        check(HoldemSync.current(c).state().isEmpty(), "old private leak");
        LogUtils.getLogger().info("[H5] LEGACY {} return=true yield=true takeover=true oldAccess=false", game.id().value());
        leave(a);
        leave(c);
    }

    static void access(ServerPlayer c, TableBlockEntity table) {
        var session = table.activeSession(HoldemSession.class).orElseThrow();
        RoomViews.sit(c, TableSeats.at(c.level(), table.getBlockPos()).get(3).chair());
        check(!c.isPassenger(), "late join");
        c.setShiftKeyDown(true);
        RoomViews.inspect(c, table);
        check(HoldemSync.current(c).state().isEmpty(), "stranger access");
        TeamAccess.install((server, one, two) -> one.equals(c.getUUID()));
        try {
            denyReplacement(c, table, session);
        } finally {
            TeamAccess.reset();
        }
        check(HoldemSync.current(c).state().isEmpty(), "revoked team");
        var list = c.serverLevel().getServer().getPlayerList();
        check(!list.isOp(c.getGameProfile()), "unexpected test op");
        list.op(c.getGameProfile());
        try {
            denyReplacement(c, table, session);
        } finally {
            list.deop(c.getGameProfile());
            c.setShiftKeyDown(false);
        }
        check(HoldemSync.current(c).state().isEmpty() && table.hasActiveMatch(), "revoked op");
        LogUtils.getLogger().info("[H5] ACCESS stranger=none team+op=clearOnly legacyDenied=true revoked=true");
    }

    private static void denyReplacement(ServerPlayer c, TableBlockEntity table, HoldemSession s) {
        RoomViews.inspect(c, table);
        var state = HoldemSync.current(c).state().orElseThrow();
        check(state.self() == -1 && state.canClear() && state.view().ownCards().isEmpty(), "management scope");
        HoldemSync.handle(c, HoldemRequest.manage(state, CONFIRM_CLEAR));
        DoudizhuSync.handle(c, new DoudizhuRequest(state.dimension(), state.center(), s.tableId(), s.roundId(),
                s.revision(), null, List.of(), Management.TAKE_OVER, 0));
        ColorCardsSync.handleManage(c, new ColorCardsManageRequest(s.tableId(), s.roundId(),
                ColorCardsManageRequest.Kind.TAKE_OVER, 0, s.revision(), Optional.of(UUID.randomUUID())));
        check(!RoomViews.seatReplacement(c, table, 3) && !c.isPassenger() && table.hasActiveMatch(), "old takeover");
        HoldemSync.handle(c, HoldemRequest.manage(state, CLEAR));
        check(HoldemSync.current(c).state().orElseThrow().confirming() && table.hasActiveMatch(), "first confirm");
    }
}
