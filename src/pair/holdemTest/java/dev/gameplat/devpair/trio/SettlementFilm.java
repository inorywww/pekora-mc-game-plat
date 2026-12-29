package dev.gameplat.devpair.trio;

import com.mojang.logging.LogUtils;
import dev.gameplat.common.client.ClientRoom;
import dev.gameplat.common.client.room.RoomPanelScreen;
import dev.gameplat.common.client.texasholdem.HoldemClient;
import dev.gameplat.common.client.texasholdem.HoldemScreen;
import dev.gameplat.common.game.texasholdem.network.HoldemState;
import dev.gameplat.engine.games.texasholdem.settlement.MatchScore;
import dev.gameplat.forge.GamePlat;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.lwjgl.glfw.GLFW;

import java.util.Locale;
import java.util.concurrent.atomic.AtomicInteger;

import static dev.gameplat.devpair.trio.HoldemChecks.check;
import static dev.gameplat.devpair.trio.SettlementFixture.SCENES;
import static dev.gameplat.devpair.trio.TrioRun.*;
import static dev.gameplat.engine.games.texasholdem.betting.BetDecision.Action.*;

/** 实测原版窗口内的正式点击与 Esc。仅录 TableA 的渲染目标，帧名和日志共用单调时钟。 */
@Mod.EventBusSubscriber(modid = GamePlat.MOD_ID, value = Dist.CLIENT)
public final class SettlementFilm {
    private static final boolean PRIMARY = ROLE.equals("a");
    private static final java.io.File AUDIO = new java.io.File("actual.wav");
    private static final AtomicInteger pending = new AtomicInteger();
    private static long origin, lastFrame, lastBytes;
    private static int index;
    private static SettlementFilm current;

    private final String name;
    private final long start;
    private long readAt, exitAt;
    private boolean bet, clicked, acknowledged, recording;
    private int frames, amountStep;
    private final TableFilm table = SettlementFixture.FOUR || SettlementFixture.FULL ? new TableFilm() : null;
    private final LayoutFilm layout = SettlementFixture.LAYOUT ? new LayoutFilm() : null;
    private final BasicFilm basic = SettlementFixture.BASIC ? new BasicFilm() : null;
    private final ActionFilm actions;
    private final PayoutFilm payouts = SettlementFixture.PAYOUTS ? new PayoutFilm() : null;
    private final GuideFilm guide = SettlementFixture.GUIDE ? new GuideFilm() : null;

    private SettlementFilm(String name, long now) {
        this.name = name;
        actions = SettlementFixture.ACTIONS && !name.equals("room") ? new ActionFilm() : null;
        start = now;
        recording = PRIMARY && (layout == null || name.startsWith("river"))
                && !SettlementFixture.TOOLBAR && !SettlementFixture.AMOUNT_STEP;
    }

    private static double scale(String scene) {
        // 480 宽时双人房弹窗与房间仍然并排。单独让紧凑房间落到 445 宽，牌局恢复原生 GUI 4。
        if (SettlementFixture.LAYOUT) return Character.digit(scene.charAt(scene.length() - 1), 10);
        if (!SettlementFixture.COMPACT) return 3;
        return scene.equals("room") ? 4.32 : 4;
    }

    static void tick(Minecraft mc) {
        if (index >= SCENES.size()) return;
        var name = SCENES.get(index);
        var state = HoldemClient.current().orElse(null);
        long now = System.nanoTime() / 1_000_000;
        if (current == null) {
            if (PRIMARY && (SettlementFixture.COMPACT || SettlementFixture.LAYOUT)
                    && mc.getWindow().getGuiScale() != scale(name)) {
                var window = mc.getWindow();
                window.setGuiScale(scale(name));
                if (mc.screen != null) mc.screen.resize(mc, window.getGuiScaledWidth(), window.getGuiScaledHeight());
            }
            if (!has(name)) return;
            if (SettlementFixture.ACTIONS && !PRIMARY && name.equals("eight")) {
                if (ActionFilm.passer(mc, state, read(name))) {
                    mark(name + "-" + ROLE, "public");
                    index++;
                }
                return;
            }
            if (SettlementFixture.BASIC || SettlementFixture.FULL) {
                if (!PRIMARY || !(mc.screen instanceof RoomPanelScreen) || ClientRoom.current().isEmpty()) return;
            } else if (SettlementFixture.GUIDE && name.equals("room")) {
                if (!(mc.screen instanceof RoomPanelScreen) || ClientRoom.current().filter(
                        r -> r.center().equals(CENTER) && r.members().size() == 2).isEmpty()) return;
            } else {
                if (state == null || !read(name).equals(state.roundId().toString())) return;
                check(!state.paused() && state.center().equals(CENTER) && state.names().get(state.self())
                        .equals(mc.player.getGameProfile().getName()), "private view");
            }
            current = new SettlementFilm(name, now);
        }
        if (current.advance(mc, state, now)) {
            mark(name + "-" + ROLE, current.frames);
            index++;
            current = null;
        }
    }

    private boolean advance(Minecraft mc, HoldemState s, long now) {
        int timeout = SettlementFixture.FULL ? 2_300_000 : basic != null ? 280_000
                : table != null || actions != null || payouts != null ? 60_000 : 35_000;
        check(now - start < timeout, "timeout " + name + " " + mc.screen);
        boolean last = name.equals("final");
        boolean fold = name.equals("fold");
        if (exitAt != 0) {
            if (now - exitAt < 1550) return false;
            if (recording) {
                recording = false;
                check(frames >= 50, "incomplete film");
                LogUtils.getLogger().info("[SETTLE] END scene={} ms={} nano={} bytes={} frames={}",
                        name, millis(lastFrame), lastFrame, lastBytes, frames);
            }
            return pending.get() == 0;
        }
        if (table != null) {
            if (table.advance(name, mc, s, now - start)) exitAt = now;
            return false;
        }
        if (layout != null) {
            if (!layout.advance(name, mc, s, now - start)) return false;
            if (!recording) return true;
            exitAt = now;
            return false;
        }
        if (basic != null) {
            if (basic.advance(mc, s, now - start)) exitAt = now;
            return false;
        }
        if (SettlementFixture.AMOUNT_STEP) {
            if (now - start < 1800) return false;
            if (PRIMARY) {
                check(mc.screen instanceof HoldemScreen && s.decision().isPresent(), "amount preview only");
                if (now - start < 1800 + 550L * amountStep) return false;
                boolean raise = name.equals("raise");
                String prefix = raise ? "raise" : "bet";
                switch (amountStep++) {
                    case 0 -> GuideFilm.click(mc, raise ? 402 : 361, 262);
                    case 1 -> GuideFilm.click(mc, 426, 238);
                    case 2 -> GuideFilm.move(mc, 320, 156);
                    case 3 -> HoldemUi.image(mc, prefix + "-plus");
                    case 4 -> GuideFilm.click(mc, 214, 238);
                    case 5 -> HoldemUi.image(mc, prefix + "-minus");
                }
                if (amountStep < 6) return false;
            }
            exitAt = now;
            return false;
        }
        if (SettlementFixture.TOOLBAR) {
            if (now - start < 2400) return false;
            if (PRIMARY) {
                check(mc.screen instanceof HoldemScreen && s.canClear() && s.decision().isPresent(), "toolbar");
                HoldemUi.image(mc, "toolbar");
            }
            exitAt = now;
            return false;
        }
        if (payouts != null) {
            if (payouts.advance(name, mc, s, PRIMARY, now - start)) exitAt = now;
            return false;
        }
        if (actions != null) {
            if (actions.advance(name, mc, s, PRIMARY, now - start)) exitAt = now;
            return false;
        }
        if (guide != null) {
            boolean complete = PRIMARY ? guide.advance(name, mc, s, now - start)
                    : guide.inspect(name, mc, s, now - start);
            if (complete) exitAt = now;
            return false;
        }
        if (last && clicked && s == null && mc.screen instanceof RoomPanelScreen
                && ClientRoom.current().filter(room -> room.center().equals(CENTER)).isPresent()) {
            exitAt = now;
            LogUtils.getLogger().info("[SETTLE] {} returned via {}", ROLE, PRIMARY ? "button" : "Esc");
            return false;
        }
        if (s == null) return false;
        var view = s.view();
        if (!last && view.handNumber() == 2) {
            check(readAt > 0 && (fold ? !clicked && now - readAt >= 11_000 : clicked && now - readAt < 15_000),
                    "unexpected hand transition");
            LogUtils.getLogger().info("[SETTLE] {} next hand after {} ms", name, now - readAt);
            exitAt = now;
            return false;
        }
        // 等 A 已经采到正式桌面，两端才可提交最后一个决定。
        if (!bet && s.decision().isPresent() && now - start >= 1400 && has(name + "-recording")) {
            var decision = s.decision().orElseThrow();
            check(PRIMARY == last && decision.accepts(fold ? FOLD : CALL, 0), "unexpected final action");
            int middle = decision.amounts().canRaise() ? 320 : 361;
            HoldemClicks.click(mc, fold ? middle - 82 : middle, 262);
            bet = true;
            return false;
        }
        if (last ? view.score().isEmpty() : s.ready().total() == 0) return false;
        if (readAt == 0) {
            readAt = now;
            var result = view.result().orElseThrow();
            var change = result.changes().get(s.self());
            check(view.showdown().size() == (fold ? 0 : 2), "folded cards");
            if (PRIMARY) {
                check(change.won() == (fold ? 50 : last ? 80 : 200)
                        && change.invested() == (fold ? 80 : last ? 40 : 160)
                        && change.refund() == (fold ? 60 : 0), "wrong payout");
            }
            if (last) {
                var score = view.score().orElseThrow();
                check(score.hands() == 3 && score.reason() == MatchScore.Reason.BUST
                        && score.balances().containsValue(0), "early finish");
            } else check(s.ready().total() == 2 && s.ready().count() == 0, "human count");
            LogUtils.getLogger().info("[SETTLE] READ scene={} nano={} change={} score={}",
                    name, System.nanoTime(), change, view.score());
        }
        if (fold) return false;
        long elapsed = now - readAt;
        if (!clicked && elapsed >= (last ? (PRIMARY ? 8800 : 7800) : (PRIMARY ? 3300 : 6600))) {
            check(mc.screen instanceof HoldemScreen, "settlement pointer " + mc.screen);
            if (last && !PRIMARY) mc.screen.keyPressed(GLFW.GLFW_KEY_ESCAPE, 0, 0);
            else HoldemClicks.settlement(mc);
            clicked = true;
            LogUtils.getLogger().info("[SETTLE] INPUT scene={} role={} nano={}", name, ROLE, System.nanoTime());
        }
        if (!last && !acknowledged && s.ready().count() == 1) {
            check(s.ready().self() == PRIMARY, "wrong ready seat");
            acknowledged = true;
            LogUtils.getLogger().info("[SETTLE] {} observed 1/2 self={}", ROLE, PRIMARY);
        }
        if (!last && elapsed > 5000) check(acknowledged, "missing ready update");
        return false;
    }

    private static long millis(long nano) {
        return (nano - origin) / 1_000_000;
    }

    @SubscribeEvent
    public static void frame(TickEvent.RenderTickEvent event) {
        if (event.phase != TickEvent.Phase.END || current == null || !current.recording) return;
        long nano = System.nanoTime();
        if (nano - lastFrame < 31_000_000 || pending.get() >= 8) return;
        var mc = Minecraft.getInstance();
        var camera = mc.gameRenderer.getMainCamera();
        var target = mc.getMainRenderTarget();
        check(target.width == 1920 && target.height == 1080 && mc.options.fov().get() == 70
                && mc.getWindow().getGuiScale() == scale(current.name)
                && "zh_cn".equals(mc.options.languageCode), "film settings");
        if (origin == 0) origin = nano;
        lastBytes = AUDIO.length();
        if (current.frames++ == 0) {
            var window = mc.getWindow();
            LogUtils.getLogger().info("[SETTLE] GUI scene={} size={}x{} scale={}", current.name,
                    window.getGuiScaledWidth(), window.getGuiScaledHeight(), window.getGuiScale());
            LogUtils.getLogger().info("[SETTLE] START scene={} ms={} nano={} bytes={} eye={} yaw={} pitch={}",
                    current.name, millis(nano), nano, lastBytes, camera.getPosition(), camera.getYRot(), camera.getXRot());
            mark(current.name + "-recording", true);
        }
        lastFrame = nano;
        pending.incrementAndGet();
        Screenshot.grab(mc.gameDirectory, String.format(Locale.ROOT, "live-%06d.png", millis(nano)),
                target, message -> pending.decrementAndGet());
    }
}
