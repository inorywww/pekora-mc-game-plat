package dev.gameplat.scene.holdem;

import dev.gameplat.common.world.seat.SeatEntity;
import dev.gameplat.forge.GamePlat;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.util.Mth;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.lwjgl.glfw.GLFW;

import java.util.Locale;

@Mod.EventBusSubscriber(modid = GamePlat.MOD_ID, value = Dist.CLIENT)
public final class HoldemClient {
    static final boolean MANUAL = Boolean.getBoolean("pekora.holdem.play");
    private static final long START = Util.getMillis();
    private static boolean window;
    private static boolean done;
    private static Preview preview;
    private static int index;
    private static int stable;
    private static final int FRAMES = 85;
    private static final int[] CHAIRS = {5, 3, 6};
    private static final String[] VIEWS = {"long", "end", "corner"};

    private static void log(String text) {
        System.out.println("[T1] " + Pavilion.ID + " " + text);
    }

    @SubscribeEvent
    public static void table(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_ENTITIES || preview == null
                || preview.frame == null || Minecraft.getInstance().screen != preview) return;
        // 1.20.1 在 AFTER_LEVEL 传入投影栈。此处仍是带玩家俯仰的世界视图。
        var pose = event.getPoseStack();
        var eye = event.getCamera().getPosition();
        var c = Pavilion.CENTER;
        pose.pushPose();
        pose.translate(c.getX() + .5 - eye.x, c.getY() - eye.y, c.getZ() + .5 - eye.z);
        Felt.draw(pose, preview.frame);
        pose.popPose();
        preview.worldDrawn = true;
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void render(TickEvent.RenderTickEvent event) {
        if (done) return;
        var mc = Minecraft.getInstance();
        try {
            if (event.phase == TickEvent.Phase.START) {
                begin(mc);
            } else if (!MANUAL && preview != null && preview.hudDrawn && preview.worldDrawn
                    && mc.screen == preview && mc.getOverlay() == null && stable >= 12) {
                if (SettlementPreview.ENABLED) {
                    int chair = Pavilion.requested;
                    if (SettlementPreview.record(mc)) {
                        done = true;
                        log("PASS");
                        mc.stop();
                    } else if (chair != Pavilion.requested) stable = 0;
                } else capture(mc);
            }
        } catch (RuntimeException | AssertionError e) {
            log("FAILED " + e);
            e.printStackTrace();
            done = true;
            mc.stop();
        }
    }

    private static void begin(Minecraft mc) {
        if (!MANUAL && Util.getMillis() - START > 240_000) throw new IllegalStateException("timeout at " + index);
        var win = mc.getWindow();
        if (!window) {
            if (!MANUAL) {
                GLFW.glfwHideWindow(win.getWindow());
                GLFW.glfwSetWindowAttrib(win.getWindow(), GLFW.GLFW_DECORATED, GLFW.GLFW_FALSE);
                if (!SettlementPreview.ENABLED) GLFW.glfwSetWindowSize(win.getWindow(), 1920, 1080);
            }
            window = true;
            return;
        }
        if (!MANUAL && SettlementPreview.ENABLED && !SettlementPreview.resize(mc)) return;
        int chair = Pavilion.requested;
        if (mc.player == null || mc.level == null || mc.getOverlay() != null || Pavilion.seated != chair
                || !(mc.player.getVehicle() instanceof SeatEntity seat)
                || !seat.chairPosition().equals(Pavilion.chair(chair))) {
            stable = 0;
            return;
        }
        if (!MANUAL && (win.getWidth() != 1920 || win.getHeight() != 1080)) {
            win.setWidth(1920);
            win.setHeight(1080);
            mc.resizeDisplay();
            return;
        }
        if (preview == null) {
            if (mc.screen != null) return;
            if (!MANUAL) mc.setWindowActive(true);
            mc.options.hideGui = true;
            mc.player.getInventory().selected = 8;
            preview = new Preview();
            mc.setScreen(preview);
        }
        if (mc.screen != preview) return;
        mc.player.setXRot(Pavilion.pitch(chair));
        mc.player.setYRot(LongTable.chair(chair).yaw());
        if (++stable == 12) log("SEATED chair=" + chair + " eye=" + mc.player.getEyePosition()
                + " pitch=" + mc.player.getXRot() + " yaw=" + mc.player.getYRot());
        if (SettlementPreview.ENABLED) SettlementPreview.tick(preview, stable >= 12);
        else if (MANUAL) preview.play();
        else if (index < 2) preview.sample(2, index == 0 ? 3200 : 4800);
        else preview.sample(8, (index - 2) % FRAMES * 200);
    }

    private static void capture(Minecraft mc) {
        var win = mc.getWindow();
        int[] w = {0}, h = {0};
        GLFW.glfwGetWindowSize(win.getWindow(), w, h);
        var target = mc.getMainRenderTarget();
        var camera = mc.gameRenderer.getMainCamera();
        int chair = preview.frame.viewer();
        var pos = Pavilion.chair(chair);
        if (camera.getPosition().distanceToSqr(pos.getX() + .5, pos.getY() + 1.595, pos.getZ() + .5) > .001
                || Math.abs(Mth.wrapDegrees(camera.getYRot() - LongTable.chair(chair).yaw())) > .1
                || Math.abs(camera.getXRot() - Pavilion.pitch(chair)) > .1) {
            throw new IllegalStateException("wrong camera " + camera.getPosition() + " " + camera.getXRot());
        }
        String name = index < 2 ? (index == 0 ? "long-amount" : "long-confirm")
                : String.format(Locale.ROOT, "%s-%05d", VIEWS[(index - 2) / FRAMES], preview.frame.ms());
        log("SHOT " + name + " ms=" + preview.frame.ms() + " chair=" + chair + " window=" + w[0] + "x" + h[0]
                + " render=" + target.width + "x" + target.height + " gui=" + win.getGuiScale()
                + " fov=" + mc.options.fov().get() + " lang=" + mc.options.languageCode);
        // 同步写完再切帧，防止异步截图错位或保存世界时丢掉末帧。
        var folder = mc.gameDirectory.toPath().resolve("screenshots");
        try (var image = Screenshot.takeScreenshot(target)) {
            // 只有 HUD、椅子和地板也能产生足够多的不同帧。额外取样桌布，防止丢掉世界绘制。
            int felt = 0;
            for (int y = 396; y < 760; y += 12) {
                for (int x = 540; x < 1380; x += 12) {
                    int rgba = image.getPixelRGBA(x, y);
                    int r = rgba & 255, g = rgba >> 8 & 255, b = rgba >> 16 & 255;
                    if (g > 65 && g < 140 && g - r > 40 && g > b && g - b < 32) felt++;
                }
            }
            if (felt < 120) throw new IllegalStateException("missing felt " + name + " pixels=" + felt);
            java.nio.file.Files.createDirectories(folder);
            image.writeToFile(folder.resolve(name + ".png"));
        } catch (java.io.IOException e) {
            throw new IllegalStateException(e);
        }
        if (++index == 2 + FRAMES * CHAIRS.length) {
            log("PASS");
            done = true;
            mc.stop();
        } else if (index >= 2 && (index - 2) % FRAMES == 0) {
            Pavilion.requested = CHAIRS[(index - 2) / FRAMES];
            stable = 0;
        }
    }
}
