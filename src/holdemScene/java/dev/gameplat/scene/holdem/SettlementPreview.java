package dev.gameplat.scene.holdem;

import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.util.Mth;
import org.lwjgl.glfw.GLFW;

import java.io.File;
import java.util.Locale;
import java.util.concurrent.atomic.AtomicInteger;

import static dev.gameplat.scene.holdem.SettlementScene.*;

/** 真实时钟推进三份固定样本。录制走同一点击入口，只采集游戏渲染目标。 */
final class SettlementPreview {
    static final boolean ENABLED = Boolean.getBoolean("pekora.holdem.settlement");
    private static final AtomicInteger PENDING = new AtomicInteger();
    private static long start = -1;
    private static int lastShot = -1;
    private static int frames;
    private static boolean resized;
    private static int sample;
    private static File folder;
    static Playback play = new Playback(SPLIT);
    static int mouseX, mouseY;

    static boolean resize(Minecraft mc) {
        var window = mc.getWindow();
        long id = window.getWindow();
        int[] w = {0}, h = {0}, px = {0}, py = {0};
        GLFW.glfwGetWindowSize(id, w, h);
        GLFW.glfwGetFramebufferSize(id, px, py);
        if (Math.min(Math.min(w[0], h[0]), Math.min(px[0], py[0])) < 1) return false;
        if (!resized) {
            // Retina 使用点数设置窗口，以实际帧缓冲核对录制尺寸。
            GLFW.glfwSetWindowSize(id, Math.round(1920f * w[0] / px[0]), Math.round(1080f * h[0] / py[0]));
            resized = true;
            return false;
        }
        return px[0] == 1920 && py[0] == 1080 && window.getWidth() == 1920 && window.getHeight() == 1080
                && mc.getMainRenderTarget().width == 1920 && mc.getMainRenderTarget().height == 1080;
    }

    static void select(int index) {
        sample = index;
        play = new Playback(values()[index]);
        Pavilion.requested = play.scene.viewer;
        start = -1;
        frames = 0;
        lastShot = -1;
    }

    static void tick(Preview preview, boolean stable) {
        long now = Util.getMillis();
        if (start < 0 && stable) start = now;
        play.advance(start < 0 ? 0 : Math.toIntExact(now - start));
        mouseX = mouseY = -1;
        if (!HoldemClient.MANUAL && play.scene != FOLD) {
            int at = play.readTime() - (play.scene == FINAL ? 6500 : 3400);
            if (at >= -950 && at <= 750) {
                double f = Math.min(1, (at + 950) / 650.);
                double p = f * f * (3 - 2 * f);
                mouseX = (int) (441 - 90 * p);
                mouseY = (int) (255 + 29 * p);
                if (at >= 0 && play.clicked < 0 && !preview.mouseClicked(
                        mouseX * preview.width / 640., mouseY * preview.height / 360., 0)) {
                    throw new IllegalStateException("missed button");
                }
            }
        }
        preview.worldDrawn = preview.hudDrawn = false;
        preview.frame = play.scene.table(play.elapsed, play.closing() >= 140);
    }

    static boolean record(Minecraft mc) {
        if (start < 0) return false;
        if (play.closing() >= 2000) {
            if (PENDING.get() > 0) return false;
            var files = new File(folder, "screenshots").list((dir, name) -> name.endsWith(".png"));
            if (files == null || files.length != frames || frames < 80 || (play.scene == FOLD) != (play.clicked < 0)
                    || play.scene == SPLIT && play.ready != 4) throw new IllegalStateException("incomplete scene");
            System.out.printf("[G1] %s frames=%d readAt=%d clicked=%d exit=%d last=%d%n",
                    play.scene, frames, play.scene.readAt(), play.clicked, play.exit, lastShot);
            if (sample + 1 == values().length) return true;
            select(sample + 1);
            return false;
        }
        int ms = play.elapsed;
        if (lastShot >= 0 && ms - lastShot < 10) return false;
        var camera = mc.gameRenderer.getMainCamera();
        var target = mc.getMainRenderTarget();
        int viewer = play.scene.viewer;
        var pos = Pavilion.chair(viewer);
        if (target.width != 1920 || target.height != 1080 || mc.getWindow().getGuiScale() != 3
                || mc.options.fov().get() != 70 || !"zh_cn".equals(mc.options.languageCode)
                || camera.getPosition().distanceToSqr(pos.getX() + .5, pos.getY() + 1.595, pos.getZ() + .5) > .001
                || Math.abs(Mth.wrapDegrees(camera.getYRot() - LongTable.chair(viewer).yaw())) > .1
                || Math.abs(camera.getXRot() - Pavilion.pitch(viewer)) > .1) {
            throw new IllegalStateException("G1 invalid camera or capture settings");
        }
        if (PENDING.get() >= 16) throw new IllegalStateException("G1 screenshot write backlog");
        if (frames == 0) {
            folder = new File(mc.gameDirectory, play.scene.name().toLowerCase(Locale.ROOT));
            if (ms != 0 || !folder.mkdir()) throw new IllegalStateException("G1 requires a new clip directory");
            int[] w = {0}, h = {0};
            GLFW.glfwGetWindowSize(mc.getWindow().getWindow(), w, h);
            System.out.printf("[G1] %s window=%dx%d render=1920x1080 GUI=3 FOV=70 zh_cn yaw=%.1f pitch=%.1f%n",
                    play.scene, w[0], h[0], camera.getYRot(), camera.getXRot());
        }
        frames++;
        lastShot = ms;
        PENDING.incrementAndGet();
        Screenshot.grab(folder, String.format(Locale.ROOT, "live-%06d.png", ms), target,
                message -> PENDING.decrementAndGet());
        return false;
    }
}
