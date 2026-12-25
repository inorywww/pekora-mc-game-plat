package dev.gameplat.common.world.room;

import dev.gameplat.common.network.ReadyRequest;
import dev.gameplat.common.network.RoomUpdate.Panel;
import dev.gameplat.common.network.RoomView;
import dev.gameplat.common.network.StartRequest;
import dev.gameplat.common.world.seat.ChairInteraction;
import dev.gameplat.common.world.seat.SeatEntity;
import dev.gameplat.common.world.table.TableBlockEntity;
import dev.gameplat.common.world.table.TableSeats;
import dev.gameplat.engine.GameDefinition;
import dev.gameplat.engine.games.colorcards.rules.ColorCards;
import dev.gameplat.engine.games.doudizhu.Doudizhu;
import dev.gameplat.engine.room.GameRoom;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;

import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.WeakHashMap;
import java.util.concurrent.ThreadLocalRandom;

/** 服务端只订阅当前乘坐或主动查看的桌子，不遍历世界里的所有桌子。 */
public final class RoomViews {
    private record Watch(WeakReference<TableBlockEntity> table, WatchTarget target) {}
    private static final Map<ServerPlayer, Watch> WATCHING = new WeakHashMap<>();
    private record PanelRequest(UUID tableId, Panel panel) {}
    private static final Map<ServerPlayer, PanelRequest> PENDING = new WeakHashMap<>();

    private RoomViews() {}

    private static final ChairInteraction CHAIRS = new ChairInteraction(RoomViews::seated, RoomViews::returnedToMatch);

    public static void sit(ServerPlayer player, BlockPos chair) {
        CHAIRS.sit(player, chair);
    }

    public static void inspect(ServerPlayer player, TableBlockEntity table) {
        if (table.hasBlockedCorruptSnapshot()) return;
        // 对局进行中，若是本局已绑定的离座参与者右键桌面，按本人绑定自动归位而非进入旁观。
        var session = table.activeSeats();
        if (Doudizhu.GAME.equals(table.game()) && session.isPresent()) {
            boolean bound = session.get().seatOf(player.getUUID()).isPresent();
            switch (PokerPanels.click(bound, player.isPassenger(), player.isShiftKeyDown())) {
                case RETURN -> CHAIRS.tryReturnToMatchSeat(player, table);
                case RESTORE, REQUEST_ACCESS -> PokerPanels.inspect(player, table);
                case IGNORE -> { }
            }
            return;
        }
        var target = new WatchTarget(table.tableId(), session.map(s -> s.roundId()));
        var prior = WATCHING.get(player);
        var action = target.click(prior != null && prior.table().get() == table ? prior.target() : null,
                session.filter(s -> s.seatOf(player.getUUID()).isPresent()).isPresent());
        if (action == WatchTarget.Action.RETURN) {
            if (player.isPassenger() && player.getVehicle() instanceof SeatEntity seat
                    && seat.belongsTo(table) && seat.getFirstPassenger() == player) {
                MatchPanels.inspect(player, table);
            } else {
                CHAIRS.tryReturnToMatchSeat(player, table);
            }
            return;
        }
        if (player.isPassenger()) {
            if (!(player.getVehicle() instanceof SeatEntity seat) || !seat.belongsTo(table)
                    || seat.getFirstPassenger() != player) return;
        } else {
            if (!WatchTarget.supportsSpectators(table.game())) return;
            stopWatching(player);
            if (action == WatchTarget.Action.STOP) return;
            WATCHING.put(player, new Watch(new WeakReference<>(table), target));
        }
        // 对局进行中通知对局同步展开，准备阶段则打开准备面板。
        if (table.hasActiveMatch()) {
            MatchPanels.inspect(player, table);
        } else {
            PENDING.put(player, new PanelRequest(table.tableId(), Panel.OPEN));
        }
    }

    public static void returnedToMatch(ServerPlayer player, TableBlockEntity table) {
        WATCHING.remove(player);
        PENDING.put(player, new PanelRequest(table.tableId(), Panel.CLOSE));
        if (ColorCards.GAME.equals(table.game())) MatchPanels.inspect(player, table);
        // 同一刻内起身再归位可能没有中间的退订包，也要显式恢复收起的操作。
        if (Doudizhu.GAME.equals(table.game())) PokerPanels.inspect(player, table);
    }

    public static boolean seatReplacement(ServerPlayer player, TableBlockEntity table, int chairIndex) {
        return ChairInteraction.seatReplacementAtChair(player, table, chairIndex);
    }

    private static void seated(ServerPlayer player, TableBlockEntity table) {
        WATCHING.remove(player);
        PENDING.put(player, new PanelRequest(table.tableId(), Panel.OPEN));
    }

    /** 未入座玩家主动退出旁观时清除服务端订阅；在座玩家不受影响。 */
    public static void stopWatching(ServerPlayer player) {
        WATCHING.remove(player);
        if (!player.isPassenger()) {
            PENDING.remove(player);
            MatchPanels.clearPending(player);
        }
    }

    // 操作与 tick 末发送之间可能换桌或离座，只对最终通过现场校验的同一张桌子生效。
    public static Panel consumePanel(ServerPlayer player, Optional<RoomView> view) {
        var requested = PENDING.remove(player);
        if (view.isEmpty()) return Panel.CLOSE;
        return requested != null && requested.tableId().equals(view.get().tableId())
                ? requested.panel() : Panel.KEEP;
    }

    public static void handleReady(ServerPlayer player, ReadyRequest request) {
        if (player.isSpectator() || !(player.getVehicle() instanceof SeatEntity seat)
                || seat.readyRevision() != request.revision()) return;
        var table = seat.table();
        if (table == null || table.hasActiveMatch() || table.hasBlockedCorruptSnapshot()
                || !table.tableId().equals(request.tableId())) return;
        // 重新验证世界、实际乘坐和本人当前允许的操作，不能信任客户端缓存的按钮。
        if (current(player).flatMap(ReadyRequest::from).filter(request::equals).isEmpty()) return;
        if (!table.room().setReady(player.getUUID(), request.ready())) return;
        seat.advanceReadyRevision();
        if (request.ready()) PENDING.put(player, new PanelRequest(request.tableId(), Panel.CLOSE));
    }

    public static void handleStart(ServerPlayer player, StartRequest request) {
        if (player.isSpectator() || !(player.getVehicle() instanceof SeatEntity seat)) return;
        var table = seat.table();
        if (table == null || !canStart(table.game())
                || table.hasActiveMatch() || table.hasBlockedCorruptSnapshot()
                || !table.tableId().equals(request.tableId())) return;
        // 从实际乘坐重新投影，校验本桌全部物理席位，不能只按旧视图里的房主身份放行。
        var view = current(player);
        if (view.flatMap(StartRequest::from).filter(request::equals).isEmpty()) return;

        var seats = new BlockPos[TableSeats.CAPACITY];
        for (var physical : TableSeats.at(player.level(), table.getBlockPos())) {
            seats[physical.index()] = physical.chair();
        }
        var names = new HashMap<UUID, String>();
        var seatedPlayers = new ArrayList<ServerPlayer>();
        for (var member : table.room().members()) {
            var chair = seats[member.chairIndex()];
            var rider = chair == null ? null : table.occupant(chair);
            if (rider == null || !rider.getUUID().equals(member.playerId())) return;
            names.put(member.playerId(), rider.getGameProfile().getName());
            seatedPlayers.add(rider);
        }

        if (!table.room().requestStart(player.getUUID(), request.revision())) return;
        long seed = ThreadLocalRandom.current().nextLong();
        if (Doudizhu.GAME.equals(table.game())) table.startDoudizhu(names, seed);
        else table.startColorCards(names, seed);
        // 服务端确认开局后收起全员准备面板，直接通知对局通道展开。
        for (var participant : seatedPlayers) {
            PENDING.put(participant, new PanelRequest(table.tableId(), Panel.CLOSE));
        }
        if (ColorCards.GAME.equals(table.game())) MatchPanels.onMatchStarted(table, seatedPlayers);
    }

    /** 供准备面板和对局同步共用的桌子订阅入口，保持同一套距离与有效性校验。 */
    public static Optional<TableBlockEntity> subscribedTable(ServerPlayer player) {
        TableBlockEntity table;
        if (player.isPassenger()) {
            WATCHING.remove(player);
            if (!(player.getVehicle() instanceof SeatEntity seat) || seat.isRemoved()
                    || seat.getFirstPassenger() != player) return Optional.empty();
            table = seat.table();
        } else {
            var reference = WATCHING.get(player);
            if (reference == null) return Optional.empty();
            table = reference.table().get();
            if (table == null || !reference.target().matches(table.tableId(),
                    table.latestSession().map(s -> s.roundId()), table.hasActiveMatch())) {
                stopWatching(player);
                return Optional.empty();
            }
        }
        if (table == null || !player.isAlive()
                || !WatchTarget.inRange(table.getLevel() == player.level(), !table.isRemoved(),
                        table.getBlockPos(), player.position())
                || !player.level().hasChunkAt(table.getBlockPos())
                || player.level().getBlockEntity(table.getBlockPos()) != table) {
            stopWatching(player);
            return Optional.empty();
        }
        return Optional.of(table);
    }

    public static boolean watchingMatch(ServerPlayer player) {
        var watch = WATCHING.get(player);
        return watch != null && watch.target().round().isPresent();
    }

    private static boolean canStart(GameDefinition game) {
        return ColorCards.GAME.equals(game) || Doudizhu.GAME.equals(game);
    }

    static RoomView.Action hostAction(GameDefinition game, GameRoom room, UUID player) {
        if (!canStart(game) || room.checkStart(player) != GameRoom.StartCheck.ALLOWED) {
            return RoomView.Action.NONE;
        }
        return room.startAccepted() ? RoomView.Action.START_ACCEPTED : RoomView.Action.START;
    }

    public static Optional<RoomView> current(ServerPlayer player) {
        var resolved = subscribedTable(player);
        if (resolved.isEmpty()) return Optional.empty();
        var table = resolved.get();
        if (watchingMatch(player) || table.hasActiveMatch() || table.hasBlockedCorruptSnapshot()) return Optional.empty();

        int mask = 0;
        var chairs = new BlockPos[TableSeats.CAPACITY];
        for (var seat : TableSeats.at(player.level(), table.getBlockPos())) {
            mask |= 1 << seat.index();
            chairs[seat.index()] = seat.chair();
        }
        var room = table.room();
        var members = new ArrayList<RoomView.Member>();
        var action = RoomView.Action.NONE;
        boolean seated = false;
        for (var member : room.members()) {
            var id = member.playerId();
            boolean host = room.host().filter(id::equals).isPresent();
            boolean ready = room.isReady(id);
            // 房间与实际乘坐不一致时先撤销视图，避免沿用上一次的可用操作。
            var chair = chairs[member.chairIndex()];
            if (chair == null) return Optional.empty();
            var rider = table.occupant(chair);
            if (rider == null || !rider.getUUID().equals(id)) return Optional.empty();
            String name = rider.getGameProfile().getName();
            members.add(new RoomView.Member(id, name, member.chairIndex(), host, ready));
            if (rider == player) {
                seated = true;
                if (!host) action = ready ? RoomView.Action.CANCEL_READY : RoomView.Action.READY;
                else action = hostAction(table.game(), room, id);
            }
        }
        if (player.isPassenger() && !seated) return Optional.empty();
        long revision = switch (action) {
            case START -> room.startRevision();
            case READY, CANCEL_READY -> ((SeatEntity) player.getVehicle()).readyRevision();
            case NONE, START_ACCEPTED -> 0;
        };
        return Optional.of(new RoomView(player.level().dimension().location(), table.getBlockPos(),
                table.tableId(), table.game().id(), table.game().maxPlayers(), mask, members, action, revision));
    }
}
