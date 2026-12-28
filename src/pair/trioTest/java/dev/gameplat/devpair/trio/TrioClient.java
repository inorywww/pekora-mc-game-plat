package dev.gameplat.devpair.trio;

import com.mojang.logging.LogUtils;
import dev.gameplat.common.client.ClientRoom;
import dev.gameplat.common.client.ClientColorCards;
import dev.gameplat.common.client.ClientLeaderboard;
import dev.gameplat.common.client.ClientTabletops;
import dev.gameplat.common.client.colorcards.screen.OutsideManagementScreen;
import dev.gameplat.common.client.doudizhu.DoudizhuClient;
import dev.gameplat.common.client.doudizhu.DoudizhuScreen;
import dev.gameplat.common.client.doudizhu.PokerFace;
import dev.gameplat.common.game.doudizhu.network.DoudizhuUpdate;
import dev.gameplat.common.game.doudizhu.network.DoudizhuView;
import dev.gameplat.common.game.doudizhu.network.Management;
import dev.gameplat.common.network.RoomView;
import dev.gameplat.common.world.seat.GameChairBlock;
import dev.gameplat.common.world.seat.SeatEntity;
import dev.gameplat.common.world.table.TableBlock;
import dev.gameplat.engine.games.colorcards.rules.ColorCards;
import dev.gameplat.engine.games.doudizhu.Doudizhu;
import dev.gameplat.engine.games.doudizhu.cards.PokerCard;
import dev.gameplat.engine.games.doudizhu.round.Action;
import dev.gameplat.forge.GamePlat;
import dev.gameplat.forge.network.DoudizhuNetwork;
import dev.gameplat.forge.network.ColorCardsNetwork;
import dev.gameplat.forge.network.RoomNetwork;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.ConnectScreen;
import net.minecraft.client.gui.screens.DisconnectedScreen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.multiplayer.resolver.ServerAddress;
import net.minecraft.commands.arguments.EntityAnchorArgument;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ScreenEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.slf4j.Logger;

import java.net.InetSocketAddress;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;

import static dev.gameplat.devpair.trio.TrioRun.*;

@Mod.EventBusSubscriber(modid = GamePlat.MOD_ID, value = Dist.CLIENT)
public final class TrioClient {
    private static final Logger LOG = LogUtils.getLogger();
    private static final String ADDRESS = "127.0.0.1:25566";
    private static final String NAME = "Table" + ROLE.toUpperCase(Locale.ROOT);
    private static final Set<String> CAPTURED = new HashSet<>();
    private static int ticks;
    private static boolean bothTables;
    private static int query;
    private static boolean reloadStarted;
    private static boolean reloaded;
    private static String pending;
    private static int captureAt;
    private static int nextClick;
    private static boolean practiceSeated;
    private static long lastWindow = -1;
    private static long roomRevision;
    private static boolean settled;
    private static boolean reconnectC;
    private static boolean reloading;
    private static boolean resumed;
    private static int seat = -1;
    private static List<PokerCard> savedHand;

    @SubscribeEvent
    public static void rendered(ScreenEvent.Render.Post event) {
        if (MANAGEMENT_UI && ROLE.equals("c") && event.getScreen() instanceof OutsideManagementScreen screen) {
            ManagementClient.rendered(screen);
        }
    }

    @SubscribeEvent
    public static void tick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        ticks++;
        if (ticks < 4 || (!WHEEL_TEST && ticks % 4 != 0)) return;
        var mc = Minecraft.getInstance();
        if (ticks == 4) verify();
        // A 首次入座后完全交还玩家，起身、准备、出牌和重开均不代操作。
        if (PRACTICE && practiceSeated && ROLE.equals("a")) return;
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
        if (WHEEL_TEST && !PRACTICE && has("aborted")) {
            LOG.error("[TRIO] ABORT {} {}", NAME, read("aborted"));
            mc.stop();
            return;
        }
        if (resumed && has("complete")) {
            LOG.info("[TRIO] EXIT {}", NAME);
            mc.stop();
            return;
        }
        if (!(mc.level.getBlockState(CENTER).getBlock() instanceof TableBlock table)
                || !(COLOR_TABLE ? ColorCards.GAME : Doudizhu.GAME).equals(table.game())) return;
        if (PRACTICE) {
            practice(mc);
            return;
        }
        if (WHEEL_TEST) {
            if (has("complete")) WheelClient.tick(mc);
            else if (has("gf1")) ManagementClient.tick(mc);
            else if (!ROLE.equals("c") && !(mc.player.getVehicle() instanceof SeatEntity)) sit(mc);
            else {
                if (!ROLE.equals("c") && !has("lobby-done") && ClientColorCards.current().isEmpty()) {
                    ClientRoom.current().ifPresent(TrioClient::handleRoom);
                }
                WheelClient.tick(mc);
            }
            return;
        }
        if (COLOR_PAIR) {
            if (!(mc.player.getVehicle() instanceof SeatEntity)) sit(mc);
            else if (!ColorPairClient.inGame(mc)) ClientRoom.current().ifPresent(TrioClient::handleRoom);
            return;
        }
        if ("a".equals(ROLE) && !reloaded) {
            if (!reloadStarted) {
                reloadStarted = true;
                mc.reloadResourcePacks().thenRunAsync(() -> {
                    long faces = PokerCard.deck().stream().filter(c -> PokerFace.resolve(c).texture().isPresent()).count();
                    LOG.info("[TRIO] RELOADED {} faces={}", NAME, faces);
                    if (faces != 54) throw new IllegalStateException("Missing card faces");
                    reloaded = true;
                }, mc);
            }
            return;
        }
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

    private static void practice(Minecraft mc) {
        if (!(mc.player.getVehicle() instanceof SeatEntity)) {
            if (ROLE.equals("b") || has("host-b")) sit(mc);
            return;
        }
        if (!practiceSeated) {
            var room = ClientRoom.current().orElse(null);
            if (room == null || !read("table").equals(room.tableId().toString())
                    || room.members().stream().noneMatch(m -> m.host() && m.name().equals("TableB"))
                    || room.members().stream().noneMatch(m -> m.playerId().equals(mc.player.getUUID()))) return;
            practiceSeated = true;
            if (ROLE.equals("b")) mark("host-b", true);
            LOG.info("[WHEEL-PRACTICE] SEATED {} action={}", NAME, room.action());
        }
        if (!ROLE.equals("b")) return;
        var view = ClientColorCards.current().orElse(null);
        if (view == null || !read("table").equals(view.tableId().toString())) return;
        if (ClientColorCards.hasVisibleSettlement()) {
            ClientColorCards.dismissSettlement();
            ClientRoom.returnToTable(view.tableId());
        } else if (view.personal().isPresent()) {
            WheelPracticePlayer.tick(mc, view);
        }
    }

    private static void sit(Minecraft mc) {
        if (ticks < nextClick || !PRACTICE && !ROLE.equals("a") && !has("host-a")) return;
        var chair = CENTER.relative(SIDES.get(NAME), 2);
        if (!(mc.level.getBlockState(chair).getBlock() instanceof GameChairBlock)
                || mc.player.distanceToSqr(Vec3.atCenterOf(chair)) > 16) return;
        nextClick = ticks + 30;
        var hit = new BlockHitResult(Vec3.atCenterOf(chair), Direction.UP, chair, false);
        LOG.info("[TRIO] SIT {} {}", NAME, chair);
        mc.gameMode.useItemOn(mc.player, InteractionHand.MAIN_HAND, hit);
    }

    private static void handleRoom(RoomView room) {
        var game = COLOR_TABLE ? ColorCards.GAME : Doudizhu.GAME;
        if (!read("table").equals(room.tableId().toString()) || !room.game().equals(game.id())) return;
        if (COLOR_TABLE && room.action() == RoomView.Action.START && !has("first")) return;
        if (ROLE.equals("a") && !has("host-a")) {
            if (room.members().stream().noneMatch(m -> m.host() && NAME.equals(m.name()) && m.chairIndex() == 3)) {
                throw new IllegalStateException("Expected TableA in chair 3 as host");
            }
            mark("host-a", true);
        }
        // C 必须在只读面板看到 B 取消准备、再准备，开局时保持查房状态。
        if (WHEEL_TEST && ROLE.equals("b") && has("checked-room") && !has("cancelled")) {
            if (room.action() != RoomView.Action.CANCEL_READY) return;
        } else if (room.action() != RoomView.Action.READY && room.action() != RoomView.Action.START) return;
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
        var dimension = board.dimension();
        if (ClientColorCards.current().flatMap(s -> s.personal()).isPresent()
                || ClientTabletops.at(dimension, CENTER).isPresent()
                || ClientTabletops.pokerAt(dimension, COLORS).isPresent()) {
            throw new IllegalStateException("Table or hand leaked across games");
        }
        if (!bothTables && ClientTabletops.at(dimension, COLORS).filter(c -> c.hands().size() == 2).isPresent()
                && ClientTabletops.pokerAt(dimension, CENTER).filter(s -> s.board().roundId().equals(board.roundId())).isPresent()) {
            bothTables = true;
            LOG.info("[TRIO] BOTH_VISIBLE {} ownHand={} seats=3+2", NAME, view.hand().size());
        }
        // 两种胜局均不抢、不主动加倍。春天或反春天应从末手过渡开始计入公共倍数。
        if (board.phase().equals("FINISH") && (board.multiplier() != (2 << board.bombs())
                || view.result().isPresent())) {
            throw new IllegalStateException("Wrong finish multiplier or early result");
        }
        if (mc.screen == null && view.actions().isEmpty()) {
            ClientTabletops.pokerAt(dimension, CENTER).flatMap(scene -> scene.motion()).ifPresent(motion -> {
                float progress = motion.progress(net.minecraft.Util.getMillis());
                String phase = board.phase().equals("FINISH") ? "FINISH" : motion.kind().name();
                if (Set.of("DEAL", "REVEAL", "PLAY", "FINISH").contains(phase) && progress >= .53f
                        && progress < .9f && CAPTURED.add(phase)) {
                    Screenshot.grab(mc.gameDirectory, phase + ".png", mc.getMainRenderTarget(),
                            msg -> LOG.info("[TRIO] AMBIENT {} {}", NAME, phase));
                }
            });
        }
        if (!view.automaticPass() && capture(mc, view)) return;
        if (!view.points().isEmpty()) {
            if (settled) return;
            if (!bothTables) throw new IllegalStateException("Did not observe both tables");
            if (!verifyRankings(view)) return;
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
        if (lastWindow == view.window()) return;
        if (view.automaticPass()) {
            if (board.seconds() < 37 || board.seconds() > 40 || !view.actions().equals(Set.of(Action.PASS))) {
                throw new IllegalStateException("Leaked automatic pass timing");
            }
            // 前台端首次无解时点击真实按钮，其他窗口一律等服务端到期。
            if (mc.isWindowActive() && !CAPTURED.contains("AUTO_PASS")) {
                if (!"AUTO_PASS".equals(pending)) {
                    pending = "AUTO_PASS";
                    captureAt = ticks + 12;
                }
                if (ticks < captureAt) return;
                if (!(mc.screen instanceof DoudizhuScreen screen)) throw new IllegalStateException("Missing pass screen");
                CAPTURED.add("AUTO_PASS");
                Screenshot.grab(mc.gameDirectory, "AUTO_PASS.png", mc.getMainRenderTarget(),
                        msg -> LOG.info("[TRIO] AUTO_PASS {}", NAME));
                // 单按钮在展开手牌最大抬起位置上方，中点距牌顶 25 个 GUI 单位。
                int scale = Math.min(8, Math.min((screen.width - 320) / 22, (screen.height - 240) / 30));
                int x = screen.width / 2, y = screen.height - 81 - 3 * Math.max(0, scale);
                mark("clicked-" + view.window(), NAME);
                screen.mouseClicked(x, y, 0);
                screen.mouseReleased(x, y, 0);
                LOG.info("[TRIO] CLICK_PASS {} window={} publicSeconds={}", NAME, view.window(), board.seconds());
            } else {
                LOG.info("[TRIO] WAIT_PASS {} window={} publicSeconds={}", NAME, view.window(), board.seconds());
            }
            lastWindow = view.window();
            return;
        }
        if (view.actions().isEmpty()) return;
        lastWindow = view.window();
        // 农民胜用例中地主先领最低单牌。仅当目标仍属地主时才由能接的农民压过。
        boolean takeLead = FARMERS && board.target().size() == 1 && board.seats().stream()
                .anyMatch(s -> s.id() == board.landlord() && s.cards().equals(board.target()))
                && view.hand().get(0).rank().compareTo(board.target().get(0).rank()) > 0;
        Action action = switch (board.phase()) {
            // 前台 C 在地主胜用例中作为农民，便于实际点击无解窗口。
            case "CALL" -> !FARMERS && ROLE.equals("c") ? Action.DECLINE_CALL : Action.CALL;
            case "ROB" -> Action.DECLINE_ROB;
            case "DOUBLE" -> Action.DECLINE_DOUBLE;
            case "LEAD" -> Action.PLAY;
            case "FOLLOW" -> takeLead ? Action.PLAY : Action.PASS;
            default -> throw new IllegalStateException("Unexpected decision " + board.phase());
        };
        if (!view.actions().contains(action)) throw new IllegalStateException("Missing action " + action);
        List<PokerCard> cards = List.of();
        if (action == Action.PLAY) {
            if (takeLead) cards = List.of(view.hand().get(0));
            else if (FARMERS && board.landlord() == view.self()) cards = List.of(view.hand().get(view.hand().size() - 1));
            else cards = view.hand().stream().filter(c -> c.rank() == view.hand().get(0).rank()).toList();
        }
        LOG.info("[TRIO] ACT {} {} cards={} window={}", NAME, action, cards.size(), view.window());
        DoudizhuNetwork.send(view, action, cards);
    }

    private static boolean verifyRankings(DoudizhuView view) {
        if (query == 0) {
            DoudizhuNetwork.requestLeaderboard(ClientLeaderboard.begin(Doudizhu.GAME.id()));
            query++;
            return false;
        }
        if (ClientLeaderboard.loading()) return false;
        if (query == 1) {
            var ranking = ClientLeaderboard.ranking().orElseThrow();
            var own = ranking.personal().orElseThrow();
            if (ranking.rows().size() != 3 || own.games() != 1 || !own.name().equals(NAME)
                    || own.points() != view.points().get(view.self())) throw new IllegalStateException("Wrong personal score");
            ColorCardsNetwork.requestLeaderboard(ClientLeaderboard.begin(ColorCards.GAME.id()));
            query++;
            return false;
        }
        var colors = ClientLeaderboard.current().orElseThrow();
        if (ClientLeaderboard.ranking().isPresent() || colors.rows().size() != 2 || colors.personal().games() != 0) {
            throw new IllegalStateException("Mixed scores");
        }
        LOG.info("[TRIO] BOTH_RANKINGS {} poker=3 colors=2", NAME);
        ClientLeaderboard.clear();
        return true;
    }

    // 只在标记过的本机自动化世界取图。多窗口中后台客户端不会自动取得指针。
    private static boolean capture(Minecraft mc, DoudizhuView view) {
        String phase = view.board().phase();
        if (!Set.of("LEAD", "FOLLOW", "SETTLED").contains(phase) || CAPTURED.contains(phase)
                || !DoudizhuClient.wantsScreen(mc)) return false;
        if (!phase.equals(pending)) {
            pending = phase;
            captureAt = ticks + 12;
            mc.player.lookAt(EntityAnchorArgument.Anchor.EYES, Vec3.atCenterOf(CENTER));
            if (!(mc.screen instanceof DoudizhuScreen)) {
                mc.setScreen(new DoudizhuScreen(DoudizhuNetwork::send, DoudizhuNetwork::manage));
            }
        }
        if (ticks == captureAt - 4 && "LEAD".equals(phase) && view.hand().size() == 20
                && mc.screen instanceof DoudizhuScreen screen) {
            // 从牌列中央向右划，再回拖。松手后等待一帧取图，之后才由驱动显式发包。
            int x = screen.width / 2, y = screen.height - 24;
            screen.mouseClicked(x - 10, y, 0);
            screen.mouseDragged(x + 80, y, 0, 90, 0);
            screen.mouseDragged(x + 10, y, 0, -70, 0);
            screen.mouseReleased(x + 10, y, 0);
            LOG.info("[TRIO] DRAG {} gui={}x{}", NAME, screen.width, screen.height);
        }
        if (ticks < captureAt) return true;
        CAPTURED.add(phase);
        Screenshot.grab(mc.gameDirectory, phase + ".png", mc.getMainRenderTarget(),
                message -> LOG.info("[TRIO] CAPTURE {} {} {}", NAME, phase, message.getString()));
        return false;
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
