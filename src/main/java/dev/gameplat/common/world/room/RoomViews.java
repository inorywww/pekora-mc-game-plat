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
import net.minecraft.world.phys.AABB;

import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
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
    private record Projection(RoomView view, List<ServerPlayer> seatedPlayers) {}

    private RoomViews() {}

    private static final ChairInteraction CHAIRS = new ChairInteraction(RoomViews::seated, RoomViews::returnedToMatch);

    public static void sit(ServerPlayer player, BlockPos chair) {
        CHAIRS.sit(player, chair);
    }

    enum Click { RETURN, RESTORE, REQUEST_ACCESS, IGNORE }

    static Click click(boolean bound, boolean mounted, boolean sneaking, boolean mainEmpty, boolean offEmpty) {
        if (bound) return mounted ? Click.RESTORE : Click.RETURN;
        // 在模组物品允许潜行交互时也必须双手空着，避免普通路人失去世界输入。
        return !mounted && sneaking && mainEmpty && offEmpty ? Click.REQUEST_ACCESS : Click.IGNORE;
    }

    public static void inspect(ServerPlayer player, TableBlockEntity table) {
        if (player.isSpectator() || !player.isAlive() || player.isSleeping() || table.hasBlockedCorruptSnapshot()) return;
        MatchPanels.leaveOtherTables(player, table);
        var session = table.activeSeats();
        if (session.isPresent()) {
            boolean bound = session.get().seatOf(player.getUUID()).isPresent();
            var action = click(bound, player.isPassenger(), player.isShiftKeyDown(),
                    player.getMainHandItem().isEmpty(), player.getOffhandItem().isEmpty());
            switch (action) {
                case RETURN -> CHAIRS.tryReturnToMatchSeat(player, table);
                case RESTORE -> {
                    if (ColorCards.GAME.equals(table.game())) {
                        // 从独立椅或准备房间返回原局时，仍由椅子逻辑检查缺椅和跨局换座。
                        if (subscribedTable(player).orElse(null) == table) MatchPanels.inspect(player, table);
                        else CHAIRS.tryReturnToMatchSeat(player, table);
                    } else if (Doudizhu.GAME.equals(table.game())) {
                        PokerPanels.inspect(player, table);
                    }
                }
                case REQUEST_ACCESS -> {
                    stopWatching(player);
                    if (ColorCards.GAME.equals(table.game())) {
                        PokerPanels.forget(player);
                        MatchPanels.requestOutside(player, table);
                    } else if (Doudizhu.GAME.equals(table.game())) {
                        PokerPanels.inspect(player, table);
                    }
                }
                case IGNORE -> { }
            }
            return;
        }
        if (player.isPassenger()) {
            if (subscribedTable(player).orElse(null) != table) return;
        } else {
            var target = new WatchTarget(table.tableId());
            if (!target.canWatch(table.game())) return;
            stopWatching(player);
            MatchPanels.forgetOutside(player);
            PokerPanels.forget(player);
            WATCHING.put(player, new Watch(new WeakReference<>(table), target));
        }
        PENDING.put(player, new PanelRequest(table.tableId(), Panel.OPEN));
    }

    public static void returnedToMatch(ServerPlayer player, TableBlockEntity table) {
        WATCHING.remove(player);
        MatchPanels.forgetOutside(player);
        PokerPanels.forget(player);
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
        MatchPanels.forgetOutside(player);
        PokerPanels.forget(player);
        PENDING.put(player, new PanelRequest(table.tableId(), Panel.OPEN));
    }

    /** 只关闭准备房间的查房订阅，不影响在座玩家或局外管理。 */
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
        if (table == null || !table.tableId().equals(request.tableId())) return;
        // 服务端当场核对本桌乘坐、准备状态和可用实椅，只用本次核对结果分配席位。
        var projection = project(player).orElse(null);
        if (projection == null) return;
        var view = projection.view();
        if (StartRequest.from(view, request.fill()).filter(request::equals).isEmpty()) return;

        var seatedPlayers = projection.seatedPlayers();
        int count = request.fill() ? filledCount(table.game(), view.chairMask()) : view.members().size();
        if (!table.room().requestStart(player.getUUID(), request.revision(), count)) return;
        var names = new HashMap<UUID, String>();
        for (var member : view.members()) names.put(member.playerId(), member.name());
        table.startMatch(names, ThreadLocalRandom.current().nextLong(), view.chairMask(), request.fill());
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
            if (table == null || !reference.target().matches(table.tableId(), table.hasActiveMatch())) {
                stopWatching(player);
                return Optional.empty();
            }
        }
        if (!WatchTarget.reachable(player, table)) {
            stopWatching(player);
            return Optional.empty();
        }
        return Optional.of(table);
    }

    private static boolean canStart(GameDefinition game) {
        return ColorCards.GAME.equals(game) || Doudizhu.GAME.equals(game);
    }

    private static int filledCount(GameDefinition game, int chairMask) {
        return Math.min(game.maxPlayers(), Integer.bitCount(chairMask));
    }

    static RoomView.Action hostAction(GameDefinition game, GameRoom room, UUID player, int chairMask) {
        if (!canStart(game)) return RoomView.Action.NONE;
        return switch (room.checkStart(player, filledCount(game, chairMask))) {
            case NOT_HOST, WAITING_FOR_PLAYERS -> RoomView.Action.NONE;
            case INVALID_PLAYER_COUNT -> RoomView.Action.NEED_CHAIRS;
            case ALLOWED -> {
                if (room.startAccepted()) yield RoomView.Action.START_ACCEPTED;
                yield room.checkStart(player) == GameRoom.StartCheck.ALLOWED
                        ? RoomView.Action.START : RoomView.Action.FILL_ONLY;
            }
        };
    }

    public static Optional<RoomView> current(ServerPlayer player) {
        return project(player).map(Projection::view);
    }

    record Occupant(UUID id, String name, boolean maid) {}

    /** 按房间的加入顺序投影，必须逐席核对实际骑乘者、身份和椅位，不能仅凭人数相同就开局。 */
    static Optional<List<RoomView.Member>> confirmedMembers(GameRoom room, Map<Integer, Occupant> seated) {
        var roomMembers = room.members();
        if (roomMembers.size() != seated.size()) return Optional.empty();
        var host = room.host();
        var members = new ArrayList<RoomView.Member>();
        for (var member : roomMembers) {
            var id = member.playerId();
            var actual = seated.get(member.chairIndex());
            if (actual == null || !id.equals(actual.id()) || room.isMaid(id) != actual.maid()) return Optional.empty();
            members.add(new RoomView.Member(id, actual.name(), member.chairIndex(),
                    host.filter(id::equals).isPresent(), room.isReady(id), actual.maid()));
        }
        return Optional.of(List.copyOf(members));
    }

    private static Optional<Projection> project(ServerPlayer player) {
        var resolved = subscribedTable(player);
        if (resolved.isEmpty()) return Optional.empty();
        var table = resolved.get();
        if (table.hasActiveMatch() || table.hasBlockedCorruptSnapshot()) return Optional.empty();

        int mask = 0;
        var occupants = new HashMap<Integer, Occupant>();
        var seatedPlayers = new ArrayList<ServerPlayer>();
        for (var seat : TableSeats.at(player.level(), table.getBlockPos())) {
            var rider = table.occupant(seat.chair());
            if (rider != null) {
                if (!rider.isAlive() || rider.isSpectator()) return Optional.empty();
                seatedPlayers.add(rider);
                occupants.put(seat.index(), new Occupant(rider.getUUID(), rider.getGameProfile().getName(), false));
            } else {
                var mounts = player.level().getEntitiesOfClass(SeatEntity.class,
                        new AABB(seat.chair()), SeatEntity::isVehicle);
                // 先坐独立椅再摆桌时，原乘坐实体未绑定本桌，也不能被电脑占用。
                if (!mounts.isEmpty()) {
                    if (mounts.size() != 1 || !mounts.get(0).belongsTo(table)) continue;
                    var maid = mounts.get(0).maid();
                    if (maid == null) return Optional.empty();
                    var name = table.seatedMaidName(maid.getUUID(), seat.index());
                    if (name == null || name.isBlank() || name.length() > 64) return Optional.empty();
                    occupants.put(seat.index(), new Occupant(maid.getUUID(), name, true));
                }
            }
            mask |= 1 << seat.index();
        }
        var room = table.room();
        var members = confirmedMembers(room, occupants).orElse(null);
        if (members == null) return Optional.empty();
        var action = RoomView.Action.NONE;
        if (player.isPassenger()) {
            if (!seatedPlayers.contains(player)) return Optional.empty();
            var id = player.getUUID();
            if (room.host().filter(id::equals).isPresent()) action = hostAction(table.game(), room, id, mask);
            else action = room.isReady(id) ? RoomView.Action.CANCEL_READY : RoomView.Action.READY;
        }
        long revision = switch (action) {
            case START, FILL_ONLY -> room.startRevision();
            case READY, CANCEL_READY -> ((SeatEntity) player.getVehicle()).readyRevision();
            case NONE, START_ACCEPTED, NEED_CHAIRS -> 0;
        };
        var view = new RoomView(player.level().dimension().location(), table.getBlockPos(),
                table.tableId(), table.game().id(), table.game().maxPlayers(), mask, members, action, revision);
        return Optional.of(new Projection(view, seatedPlayers));
    }
}
