package dev.gameplat.devpair.trio;

import com.mojang.logging.LogUtils;
import dev.gameplat.common.client.ClientRoom;
import dev.gameplat.common.client.texasholdem.HoldemClient;
import dev.gameplat.forge.GamePlat;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.util.Mth;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.Locale;
import java.util.concurrent.atomic.AtomicInteger;

import static dev.gameplat.devpair.trio.HoldemChecks.check;
import static dev.gameplat.devpair.trio.TrioRun.*;

/** 仅读取当帧游戏画面。三端各自从正式收包视图操作，按实测毫秒时间戳保存。 */
@Mod.EventBusSubscriber(modid = GamePlat.MOD_ID, value = Dist.CLIENT)
public final class HoldemFilm {
    private static final AtomicInteger pending = new AtomicInteger();
    private static long readyAfter, start, next, score, inspect;
    private static int frames;
    private static boolean recording, showdown, done;

    static void tick(Minecraft mc) {
        if (!has("seated") || done) return;
        // 落座后先让原版的下坐骑提示自然消失。
        if (readyAfter == 0) readyAfter = Util.getMillis() + 4000;
        if (Util.getMillis() < readyAfter) return;
        var state = HoldemClient.current().orElse(null);
        if (state == null) {
            ClientRoom.current().filter(room -> room.center().equals(CENTER) && room.members().size() == 3)
                    .ifPresent(HoldemProbe::ready);
            return;
        }
        var view = state.view();
        // 长边玩家在翻牌前等待时按住查看键，保留非空快捷栏。与界面联调一样走实际按键入口。
        if (ROLE.equals("b") && view.board().isEmpty() && state.decision().isEmpty() && state.actor() >= 0) {
            int key = org.lwjgl.glfw.GLFW.GLFW_KEY_UNKNOWN;
            if (inspect == 0 && mc.screen == null && HoldemClient.startInspect(mc, key)) {
                inspect = Util.getMillis();
            } else if (inspect > 0 && Util.getMillis() - inspect >= 850) {
                HoldemUi.image(mc, "inspect");
                HoldemClient.releaseInspect(key);
                inspect = -1;
            }
        }
        check(view.seats().size() == 3 && view.ownCards().size() == 2, "three seats");
        if (view.score().isPresent() || view.handNumber() > 1) {
            if (score == 0) score = Util.getMillis();
            if (Util.getMillis() - score > 1600) {
                recording = false;
                if (pending.get() > 0) return;
                check(showdown && frames > 100, "incomplete film");
                LogUtils.getLogger().info("[FILM] {} frames={} durationMs={}", ROLE, frames, score - start + 1600);
                mark("filmed-" + ROLE, frames);
                done = true;
            }
            return;
        }
        if (view.result().isPresent()) {
            if (!showdown) {
                check(view.board().size() == 5 && view.showdown().size() == 3, "three-way showdown");
                HoldemUi.image(mc, "river");
                showdown = true;
            }
        } else HoldemClicks.tick(mc, state);
        recording = true;
    }

    static boolean recordAwards(long shown) {
        if (!HoldemFilmSet.ENABLED || done) return true;
        recording = shown < 5000;
        if (recording || pending.get() != 0) return false;
        check(frames > 25, "incomplete awards film");
        LogUtils.getLogger().info("[FILM] awards frames={}", frames);
        done = true;
        return true;
    }

    @SubscribeEvent
    public static void frame(TickEvent.RenderTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !recording) return;
        long now = Util.getMillis();
        if (now < next) return;
        var mc = Minecraft.getInstance();
        var cam = mc.gameRenderer.getMainCamera();
        var target = mc.getMainRenderTarget();
        float yaw = ROLE.equals("a") ? 225 : ROLE.equals("b") ? 180 : 90;
        float pitch = ROLE.equals("b") ? 18 : 16;
        check(Math.abs(Mth.wrapDegrees(cam.getYRot() - yaw)) < .2 && Math.abs(cam.getXRot() - pitch) < .2
                && Math.abs(cam.getPosition().y - CENTER.getY() - 1.595) < .01, "camera changed");
        check(target.width == 1920 && target.height == 1080 && mc.options.fov().get() == 70
                && mc.getWindow().getGuiScale() == 3, "frame dimensions");
        if (frames == 0) {
            start = now;
            HoldemUi.image(mc, "camera");
        }
        check(now - start < 60_000 && pending.get() < 12, "capture backlog");
        next = now + 48;
        frames++;
        pending.incrementAndGet();
        Screenshot.grab(mc.gameDirectory, String.format(Locale.ROOT, "live-%06d.png", now - start),
                target, message -> pending.decrementAndGet());
    }
}
