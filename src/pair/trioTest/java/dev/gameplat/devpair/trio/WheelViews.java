package dev.gameplat.devpair.trio;

import com.mojang.logging.LogUtils;
import net.minecraft.Util;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import org.lwjgl.glfw.GLFW;

import java.util.List;
import java.util.UUID;

/** 相同的两批 +8 牌例重复运行。独立服只读取档位数，窗口和镜头操作由专用 B 端执行。 */
final class WheelViews {
    static final boolean ENABLED = Boolean.getBoolean("pekora.trio.wheelViews");
    record Profile(int width, int height, int fov, float pitch) {
        Profile(int width, int height, int fov) {
            this(width, height, fov, 15);
        }
    }
    static final List<Profile> PROFILES = List.of(
            new Profile(1280, 720, 60),
            new Profile(1280, 720, 70),
            new Profile(1280, 720, 90),
            new Profile(1920, 1080, 70),
            new Profile(1024, 768, 80),
            new Profile(1680, 720, 90),
            new Profile(854, 480, 70),
            // 原始下家截图看向桌底以上 1.25 格，便于同机同机位比较。
            new Profile(1708, 960, 70, (float) Math.toDegrees(Math.atan2(1.595 - 1.25, 2))));

    private static final List<Float> DOWN = List.of(25f, 38f);

    private WheelViews() {}

    static int profiles() {
        // 原八组加同规格背后视角，另两组等盘面收起后才低头。
        return PROFILES.size() + (TrioRun.STORM ? 1 + DOWN.size() : 0);
    }

    static final class Capture {
        private final UUID round;
        private final Profile profile;
        private final CameraType perspective;
        private final float strikePitch;
        private float pitch;
        private final long start = Util.getMillis();
        private long stableSince;
        private boolean ready;

        Capture(Minecraft mc, UUID round) {
            this.round = round;
            int index = Integer.parseInt(TrioRun.read("view-" + round));
            boolean rear = index == PROFILES.size();
            profile = PROFILES.get(index >= PROFILES.size() ? 1 : index);
            pitch = profile.pitch();
            strikePitch = index > PROFILES.size() ? DOWN.get(index - PROFILES.size() - 1) : pitch;
            perspective = rear ? CameraType.THIRD_PERSON_BACK : CameraType.FIRST_PERSON;
            mc.options.setCameraType(perspective);
            mc.options.fov().set(profile.fov());
            var window = mc.getWindow();
            // GLFW 按逻辑窗口大小工作。Retina 上截图的宽高则来自实际帧缓冲。
            int w = Math.round((float) profile.width() * window.getScreenWidth() / window.getWidth());
            int h = Math.round((float) profile.height() * window.getScreenHeight() / window.getHeight());
            GLFW.glfwSetWindowSize(window.getWindow(), w, h);
        }

        boolean ready(Minecraft mc, boolean passing) {
            // 保留 lookAt 朝向桌心的水平角，单独设定俯角。
            if (passing) pitch = strikePitch;
            mc.player.setXRot(pitch);
            mc.player.xRotO = pitch;
            if (ready) return true;
            long now = Util.getMillis();
            // 首次加入离线测试服会出现原版聊天安全提示，等它自然消失后再让 A 出牌。
            long settleMillis = profile == PROFILES.get(0) ? 13_000 : 350;
            if (now - start > settleMillis + 5000) throw new IllegalStateException("View did not settle: " + describe(mc));
            if (!matches(mc)) {
                stableSince = 0;
                return false;
            }
            if (stableSince == 0) stableSince = now;
            if (now - stableSince < settleMillis) return false;
            ready = true;
            TrioRun.mark("ready-b-" + round, true);
            return true;
        }

        private boolean matches(Minecraft mc) {
            var window = mc.getWindow();
            var output = mc.getMainRenderTarget();
            var camera = mc.gameRenderer.getMainCamera();
            return window.getWidth() == profile.width() && window.getHeight() == profile.height()
                    && output.width == profile.width() && output.height == profile.height()
                    && mc.options.fov().get() == profile.fov() && Math.abs(camera.getXRot() - pitch) < .01f
                    && Math.abs(camera.getYRot()) < .01f && mc.options.getCameraType() == perspective
                    && camera.isDetached() == (perspective == CameraType.THIRD_PERSON_BACK);
        }

        void verify(Minecraft mc) {
            if (!matches(mc)) throw new IllegalStateException("View changed before capture: " + describe(mc));
            LogUtils.getLogger().info("[W-19] VIEW round={} {} strikePitch={}", round, describe(mc), strikePitch);
        }

        private String describe(Minecraft mc) {
            var window = mc.getWindow();
            var output = mc.getMainRenderTarget();
            var camera = mc.gameRenderer.getMainCamera();
            return "frame=" + output.width + "x" + output.height + " fov=" + mc.options.fov().get()
                    + " camera=" + perspective + " pitch=" + camera.getXRot() + " yaw=" + camera.getYRot() + " eye=" + camera.getPosition()
                    + " window=" + window.getScreenWidth() + "x" + window.getScreenHeight() + " requested=" + profile;
        }
    }
}
