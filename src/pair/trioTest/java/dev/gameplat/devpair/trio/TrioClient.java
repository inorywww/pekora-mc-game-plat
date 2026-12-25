package dev.gameplat.devpair.trio;

import com.mojang.logging.LogUtils;
import dev.gameplat.common.client.ClientRoom;
import dev.gameplat.common.client.doudizhu.DoudizhuClient;
import dev.gameplat.common.game.doudizhu.network.DoudizhuUpdate;
import dev.gameplat.common.game.doudizhu.network.DoudizhuView;
import dev.gameplat.common.game.doudizhu.network.Management;
import dev.gameplat.common.network.RoomView;
import dev.gameplat.common.world.seat.GameChairBlock;
import dev.gameplat.common.world.seat.SeatEntity;
import dev.gameplat.common.world.table.TableBlock;
import dev.gameplat.engine.games.doudizhu.Doudizhu;
import dev.gameplat.engine.games.doudizhu.cards.PokerCard;
import dev.gameplat.engine.games.doudizhu.round.Action;
import dev.gameplat.forge.GamePlat;
import dev.gameplat.forge.network.DoudizhuNetwork;
import dev.gameplat.forge.network.RoomNetwork;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.ConnectScreen;
import net.minecraft.client.gui.screens.DisconnectedScreen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.multiplayer.resolver.ServerAddress;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.slf4j.Logger;

import java.net.InetSocketAddress;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

import static dev.gameplat.devpair.trio.TrioRun.*;

@Mod.EventBusSubscriber(modid = GamePlat.MOD_ID, value = Dist.CLIENT)
public final class TrioClient {
    private static final Logger LOG = LogUtils.getLogger();
    private static final String ADDRESS = "127.0.0.1:25566";
    private static final String NAME = "Table" + ROLE.toUpperCase(Locale.ROOT);
    private static int ticks;
    private static int nextClick;
    private static long lastWindow = -1;
    private static long roomRevision;
    private static boolean settled;
    private static boolean reconnectC;
    private static boolean reloading;
    private static boolean resumed;
    private static int seat = -1;
    private static List<PokerCard> savedHand;

    @SubscribeEvent
    public static void tick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END || ++ticks % 4 != 0) return;
        var mc = Minecraft.getInstance();
        if (ticks == 4) verify();
        if (mc.screen instanceof DisconnectedScreen) {
            if (reconnectC && has("offline-c") || reloading && has("restored")) {
                LOG.info("[TRIO] RECONNECT {}", NAME);
                ConnectScreen.startConnecting(new TitleScreen(), mc, ServerAddress.parseString(ADDRESS),
                        new ServerData("Trio", ADDRESS, false), false);
            }
            return;
        }
        if (mc.getConnection() == null || mc.player == null || mc.level == null || mc.gameMode == null) return;
        var connection = mc.getConnection().getConnection();
        if (!connection.isConnected() || !(connection.getRemoteAddress() instanceof InetSocketAddress peer)
                || !"127.0.0.1".equals(peer.getAddress().getHostAddress()) || peer.getPort() != 25566
                || !NAME.equals(mc.player.getGameProfile().getName()) || !has("table")) return;
        if (resumed && has("complete")) {
            LOG.info("[TRIO] EXIT {}", NAME);
            mc.stop();
            return;
        }
        if (!(mc.level.getBlockState(CENTER).getBlock() instanceof TableBlock table)
                || !Doudizhu.GAME.equals(table.game())) return;
        if (!(mc.player.getVehicle() instanceof SeatEntity)) {
            sit(mc);
            return;
        }
        var view = DoudizhuClient.current();
        if (view.isPresent()) {
            handleMatch(mc, view.get());
        } else {
            ClientRoom.current().ifPresent(TrioClient::handleRoom);
        }
    }

    private static void sit(Minecraft mc) {
        if (ticks < nextClick || !ROLE.equals("a") && !has("host-a")) return;
        var chair = CENTER.relative(SIDES.get(NAME), 2);
        if (!(mc.level.getBlockState(chair).getBlock() instanceof GameChairBlock)
                || mc.player.distanceToSqr(Vec3.atCenterOf(chair)) > 16) return;
        nextClick = ticks + 30;
        var hit = new BlockHitResult(Vec3.atCenterOf(chair), Direction.UP, chair, false);
        LOG.info("[TRIO] SIT {} {}", NAME, chair);
        mc.gameMode.useItemOn(mc.player, InteractionHand.MAIN_HAND, hit);
    }

    private static void handleRoom(RoomView room) {
        if (!read("table").equals(room.tableId().toString()) || !room.game().equals(Doudizhu.GAME.id())) return;
        if (ROLE.equals("a") && !has("host-a")) {
            if (room.members().stream().noneMatch(m -> m.host() && NAME.equals(m.name()) && m.chairIndex() == 3)) {
                throw new IllegalStateException("Expected TableA in chair 3 as host");
            }
            mark("host-a", true);
        }
        if (room.action() != RoomView.Action.READY && room.action() != RoomView.Action.START) return;
        if (room.actionRevision() == roomRevision) return;
        roomRevision = room.actionRevision();
        LOG.info("[TRIO] ROOM {} {} {}/{}", NAME, room.action(), room.members().size(), room.capacity());
        RoomNetwork.sendAction(room);
    }

    private static void handleMatch(Minecraft mc, DoudizhuView view) {
        var board = view.board();
        var id = board.roundId().toString();
        if (!has("first") || !read("table").equals(board.tableId().toString())) return;
        var own = board.seats().stream().filter(s -> s.id() == view.self()).findFirst().orElseThrow();
        if (board.seats().size() != 3 || !NAME.equals(own.name()) || own.count() != view.hand().size()) {
            throw new IllegalStateException("Mismatched personal hand or seat: " + NAME);
        }
        if (!id.equals(read("first"))) {
            rematch(mc, view, id);
            return;
        }
        if (!view.points().isEmpty()) {
            if (settled) return;
            if (view.points().size() != 3 || view.points().values().stream().mapToInt(Integer::intValue).sum() != 0) {
                throw new IllegalStateException("Invalid settlement");
            }
            settled = true;
            LOG.info("[TRIO] SETTLED {} round={} points={}", NAME, id, view.points());
            ClientRoom.returnToTable(board.tableId());
            DoudizhuNetwork.manage(view, Management.CLOSE, -1);
            DoudizhuClient.accept(new DoudizhuUpdate(Optional.empty(), false));
            return;
        }
        if (view.actions().isEmpty() || lastWindow == view.window()) return;
        lastWindow = view.window();
        Action action = switch (board.phase()) {
            case "CALL" -> Action.CALL;
            case "ROB" -> Action.DECLINE_ROB;
            case "DOUBLE" -> Action.DECLINE_DOUBLE;
            case "LEAD" -> Action.PLAY;
            case "FOLLOW" -> Action.PASS;
            default -> throw new IllegalStateException("Unexpected decision " + board.phase());
        };
        if (!view.actions().contains(action)) throw new IllegalStateException("Missing action " + action);
        // 仅按本人同点牌领出，其余主动过。服务端仍须校验每次选择与过牌条件。
        List<PokerCard> cards = action != Action.PLAY ? List.of() : view.hand().stream()
                .filter(c -> c.rank() == view.hand().get(0).rank()).toList();
        LOG.info("[TRIO] ACT {} {} cards={} window={}", NAME, action, cards.size(), view.window());
        DoudizhuNetwork.send(view, action, cards);
    }

    private static void rematch(Minecraft mc, DoudizhuView view, String id) {
        if (!has("second")) return;
        if (!settled || !read("second").equals(id)) throw new IllegalStateException("Unexpected rematch");
        if (seat == -1) {
            seat = view.self();
            LOG.info("[TRIO] SECOND {} round={} seat={}", NAME, id, seat);
        }
        if (seat != view.self()) throw new IllegalStateException("Seat changed during reconnect");
        if (reloading) {
            if (view.board().paused() || resumed || !has("restored")) return;
            if (!read("restored").equals(id) || !savedHand.equals(view.hand())) {
                throw new IllegalStateException("Hand changed across restart");
            }
            resumed = true;
            mark("resumed-" + ROLE, id);
            LOG.info("[TRIO] RESUMED {} round={} handSize={}", NAME, id, savedHand.size());
        } else if (has("pause-now")) {
            savedHand = view.hand();
            reloading = true;
            disconnect(mc, "await trio server restart");
        } else if (ROLE.equals("c") && !has("rejoined-c")) {
            if (!reconnectC) {
                savedHand = view.hand();
                reconnectC = true;
                disconnect(mc, "trio client reconnect");
            } else if (has("offline-c")) {
                if (!savedHand.equals(view.hand())) throw new IllegalStateException("Hand changed during reconnect");
                reconnectC = false;
                mark("rejoined-c", id);
                LOG.info("[TRIO] REJOINED TableC round={}", id);
            }
        }
    }

    private static void disconnect(Minecraft mc, String reason) {
        LOG.info("[TRIO] LEAVE {} {}", NAME, reason);
        mc.getConnection().getConnection().disconnect(Component.literal(reason));
    }
}
