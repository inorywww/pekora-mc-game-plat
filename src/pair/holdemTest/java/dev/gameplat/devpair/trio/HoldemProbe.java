package dev.gameplat.devpair.trio;

import com.mojang.logging.LogUtils;
import dev.gameplat.common.client.ClientRoom;
import dev.gameplat.common.client.texasholdem.HoldemClient;
import dev.gameplat.common.game.texasholdem.network.HoldemRequest;
import dev.gameplat.common.game.texasholdem.network.HoldemState;
import dev.gameplat.common.network.RoomView;
import dev.gameplat.common.world.table.TableBlock;
import dev.gameplat.engine.games.texasholdem.TexasHoldem;
import dev.gameplat.forge.GamePlat;
import dev.gameplat.forge.network.HoldemNetwork;
import dev.gameplat.forge.network.RoomNetwork;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.lwjgl.glfw.GLFW;

import java.net.InetSocketAddress;

import static dev.gameplat.devpair.trio.TrioRun.*;
import static dev.gameplat.engine.games.texasholdem.betting.BetDecision.Action.*;

@Mod.EventBusSubscriber(modid = GamePlat.MOD_ID, value = Dist.CLIENT)
public final class HoldemProbe {
    private static final int WIDTH = 1920, HEIGHT = 1080;
    private static int ticks, roomTick, think, windowWait;
    private static long last;
    private static boolean done, initialized;
    private static String original;

    @SubscribeEvent
    public static void tick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END || done) return;
        var mc = Minecraft.getInstance();
        if (!initialized) {
            verify();
            if (!HoldemUi.PLAYER) {
                long id = mc.getWindow().getWindow();
                GLFW.glfwHideWindow(id);
                GLFW.glfwSetWindowAttrib(id, GLFW.GLFW_DECORATED, GLFW.GLFW_FALSE);
            }
            initialized = true;
            return;
        }
        try {
            if (has("complete") || has("aborted") || RecoveryClient.stopping()) {
                done = true;
                mc.stop();
                return;
            }
            check(++ticks < (SettlementFixture.FULL ? 48_000 : 7200) || HoldemUiServer.MANUAL, "timeout");
            if (!HoldemUi.PLAYER && windowWait == 0 && !windowReady(mc)) return;
            if ((RecoveryViews.ENABLED || HoldemCompanions.ENABLED || HoldemResults.ENABLED) && HoldemCompanionClient.reconnecting(mc)) return;
            if (mc.getConnection() == null || mc.player == null || mc.level == null || mc.getOverlay() != null) return;
            var connection = mc.getConnection().getConnection();
            check(connection.getRemoteAddress() instanceof InetSocketAddress peer && peer.getAddress().isLoopbackAddress()
                    && peer.getPort() == 25566 && mc.player.getGameProfile().getName().equals("Table" + ROLE.toUpperCase()),
                    "expected isolated connection");
            if (!(mc.level.getBlockState(CENTER).getBlock() instanceof TableBlock table)
                    || !table.game().equals(TexasHoldem.GAME)) return;
            if (!HoldemUi.PLAYER) mc.setWindowActive(true);
            String online = (RecoveryViews.ENABLED ? "online-" + RecoveryClient.STEP + "-" : "online-") + ROLE;
            if (!has(online)) {
                if (!windowReady(mc) || (HoldemUiServer.UI || HoldemFilmSet.ENABLED || SettlementFixture.ENABLED)
                        && !HoldemUi.ready(mc)) return;
                var w = mc.getWindow();
                var target = mc.getMainRenderTarget();
                mark(online, true);
                LogUtils.getLogger().info("[H5] ONLINE {} {}x{} window={}x{} render={}x{} gui={} fov={} lang={}",
                        ROLE, w.getWidth(), w.getHeight(), w.getScreenWidth(), w.getScreenHeight(),
                        target.width, target.height, w.getGuiScale(), mc.options.fov().get(), mc.options.languageCode);
            }
            if (RecoveryViews.ENABLED) {
                RecoveryClient.tick(mc);
                return;
            }
            if (SettlementFixture.ENABLED) {
                SettlementFilm.tick(mc);
                return;
            }
            if (HoldemResults.ENABLED) {
                HoldemResultsClient.tick(mc);
                return;
            }
            if (HoldemCompanions.ENABLED) {
                HoldemCompanionClient.tick(mc);
                return;
            }
            if (HoldemFilmSet.ENABLED) {
                HoldemFilm.tick(mc);
                return;
            }
            if (!has("pair")) return;
            if (HoldemUiServer.UI) {
                HoldemUi.tick(mc);
                return;
            }
            boolean trio = has("trio");
            if (!trio && !has("seen-" + ROLE) || trio && !has("show-" + ROLE)) {
                ClientRoom.current().filter(v -> v.center().equals(CENTER)
                        && v.members().size() == (trio ? 3 : 2)).ifPresent(HoldemProbe::ready);
            }
            var board = HoldemClient.publicAt(mc.level.dimension().location(), CENTER).orElse(null);
            var state = HoldemClient.current().orElse(null);
            if (board != null) {
                var v = board.view();
                check(board.self() == -1 && v.ownCards().isEmpty() && v.showdown().isEmpty()
                        && v.score().isEmpty() && v.result().isEmpty() && board.decision().isEmpty(), "public leak");
                if (!trio && ROLE.equals("c")) {
                    check(state == null, "passer received personal state");
                    if (!has("seen-c")) mark("seen-c", true);
                    if (v.handNumber() == 2 && v.board().size() == 5 && !has("public-c")) {
                        LogUtils.getLogger().info("[H5] PASSER board=5 private=0 own=0 shown=0 score=0 decision=0");
                        mark("public-c", true);
                    }
                    return;
                }
            }
            if (state == null) {
                if (ROLE.equals("b") && has("away") && !has("away-b")) mark("away-b", true);
                return;
            }
            observe(mc, state);
        } catch (RuntimeException | AssertionError ex) {
            mark("aborted", ROLE + " " + ex);
            LogUtils.getLogger().error("[H5] FAILED", ex);
            done = true;
            mc.stop();
        }
    }

    private static boolean windowReady(Minecraft mc) {
        // 人工窗口保留系统边框和游戏尺寸，只确认 Retina 帧缓冲与实际画面一致。
        var window = mc.getWindow();
        long id = window.getWindow();
        int[] w = {0}, h = {0}, pixelsX = {0}, pixelsY = {0};
        GLFW.glfwGetWindowSize(id, w, h);
        GLFW.glfwGetFramebufferSize(id, pixelsX, pixelsY);
        if (w[0] <= 0 || h[0] <= 0 || pixelsX[0] <= 0 || pixelsY[0] <= 0) return false;
        var target = mc.getMainRenderTarget();
        if (HoldemUi.PLAYER) {
            return window.getWidth() == pixelsX[0] && window.getHeight() == pixelsY[0]
                    && target.width == pixelsX[0] && target.height == pixelsY[0];
        }
        if (windowWait >= 100) {
            throw new IllegalStateException("Window did not settle: window=" + w[0] + "x" + h[0]
                    + " framebuffer=" + pixelsX[0] + "x" + pixelsY[0] + " render=" + target.width + "x" + target.height);
        }
        if (windowWait++ == 0) {
            // GLFW 接收逻辑尺寸，Retina 上需从实际帧缓冲换算，不能直接改写游戏记录的像素数。
            int width = Math.round((float) WIDTH * w[0] / pixelsX[0]);
            int height = Math.round((float) HEIGHT * h[0] / pixelsY[0]);
            GLFW.glfwSetWindowSize(id, width, height);
            return false;
        }
        boolean ready = pixelsX[0] == WIDTH && pixelsY[0] == HEIGHT && window.getScreenWidth() == w[0]
                && window.getScreenHeight() == h[0] && window.getWidth() == WIDTH && window.getHeight() == HEIGHT
                && target.width == WIDTH && target.height == HEIGHT;
        if (ready) windowWait = 1;
        return ready;
    }

    static void ready(RoomView room) {
        if (ticks < roomTick || room.action() != RoomView.Action.READY && room.action() != RoomView.Action.START) return;
        check(room.canFill() == (room.action() == RoomView.Action.START) && room.chairMask() == 255, "fill or chair mask");
        RoomNetwork.sendAction(room);
        roomTick = ticks + 10;
    }

    private static void observe(Minecraft mc, HoldemState s) {
        var v = s.view();
        int count = v.seats().size();
        check(v.ownCards().size() == 2 && s.names().get(s.self()).equals(mc.player.getGameProfile().getName())
                && v.handLimit() == count * 2, "personal projection");
        if (count == 2 && v.handNumber() == 1) {
            String own = s.self() + "-" + v.ownCards();
            if (original == null) {
                original = own;
                mark("seen-" + ROLE, true);
            }
            check(original.equals(own), "return changed cards");
            if (!has("returned") || ROLE.equals("b") && !has("away-b")) return;
        }
        if (v.result().isPresent()) {
            var r = v.result().get();
            if (count == 2 && v.handNumber() == 1) {
                check(v.showdown().isEmpty(), "uncontested cards");
                return;
            }
            String key = (count == 2 ? "pair-" : "show-") + ROLE;
            if (has(key)) return;
            check(v.board().size() == 5 && v.showdown().size() == 2
                    && v.showdown().keySet().stream().noneMatch(i -> s.names().get(i).equals("TableC")), "showdown");
            var pot = r.pools().get(0).pot();
            int refund = r.changes().values().stream().mapToInt(c -> c.refund()).sum();
            if (count == 2) check(pot.amount() == 80 && refund == 1920, "short all in");
            LogUtils.getLogger().info("[H5] RESULT {} seats={} self={} own=2 shown={} board=5 pot={} refund={} awards={}",
                    ROLE, count, s.self(), v.showdown().keySet(), pot.amount(), refund, pot.awards());
            mark(key, true);
            return;
        }
        if (s.decision().isEmpty() || s.token() == last || count == 2 && has("pair-" + ROLE)
                || count == 3 && has("show-" + ROLE)) return;
        if (++think < 10) return;
        if (count == 2 && v.handNumber() == 1 && !has("screen-" + ROLE)) {
            mc.player.setXRot(30f);
            if (think < 15) return;
            Screenshot.grab(mc.gameDirectory, "decision.png", mc.getMainRenderTarget(),
                    message -> LogUtils.getLogger().info("[H5] IMAGE {}", message.getString()));
            mark("screen-" + ROLE, true);
        }
        var d = s.decision().orElseThrow();
        var action = ROLE.equals("c") ? FOLD : ALL_IN;
        if (count == 2 && v.handNumber() == 1 && s.self() == v.dealer()) {
            action = d.amounts().paid() == 10 ? RAISE : FOLD;
        }
        int target = action == RAISE ? 960 : action == ALL_IN ? d.amounts().allInTo() : 0;
        check(d.accepts(action, target), "unexpected decision " + d);
        var request = HoldemRequest.bet(s, action, target);
        HoldemNetwork.send(request);
        HoldemNetwork.send(request);
        LogUtils.getLogger().info("[H5] ACTION {} hand={} {} {} sentTwice", ROLE, v.handNumber(), action, target);
        last = s.token();
        think = 0;
    }

    private static void check(boolean ok, String what) {
        if (!ok) throw new IllegalStateException(what);
    }
}
