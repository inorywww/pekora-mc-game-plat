package dev.gameplat.devpair.trio;

import dev.gameplat.common.client.texasholdem.HoldemClient;
import dev.gameplat.common.client.texasholdem.HoldemScreen;
import dev.gameplat.common.game.texasholdem.network.HoldemState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import org.lwjgl.glfw.GLFW;

import static dev.gameplat.devpair.trio.GuideFilm.click;
import static dev.gameplat.devpair.trio.GuideFilm.move;
import static dev.gameplat.devpair.trio.HoldemChecks.check;
import static dev.gameplat.devpair.trio.HoldemUi.image;

/** 5.1 在八席河牌叠两条新通知，按原生 GUI 2、3、4 的实际按钮中心操作和取图。 */
final class LayoutFilm {
    private int step;

    boolean advance(String scene, Minecraft mc, HoldemState s, long ms) {
        if (scene.startsWith("river")) {
            check(s != null && s.view().seats().size() == 8 && s.view().board().size() == 5, "river");
            if (scene.equals("river3")) {
                if (at(ms, 1100, 1)) check(HoldemClient.startInspect(mc, 0), "inspect on river");
                if (at(ms, 1650, 2)) click(mc, 585, 18);
                if (at(ms, 2900, 3)) HoldemClient.releaseInspect(0);
            }
            if (ms < 3250) return false;
            check(s.actor() >= 0 && s.decision().isEmpty(), "first companion after river");
            return true;
        }
        check(s != null && s.view().seats().size() == 8 && s.decision().isPresent()
                && s.motion().actions().size() == 4 && s.view().board().size() == 5, "layout decision");
        var window = mc.getWindow();
        int mid = window.getGuiScaledWidth() / 2;
        int y = switch (mid) {
            case 480 -> 430;
            case 320 -> 262;
            case 240 -> 181;
            default -> throw new IllegalStateException("Unexpected layout width " + 2 * mid);
        };
        if (scene.equals("back3")) return restore(mc, s, ms);
        if (at(ms, 200, 1)) click(mc, 2 * mid - 55, 18);
        if (at(ms, 450, 2)) click(mc, mid + (scene.equals("bet3") ? 41 : 82), y);
        if (scene.equals("confirm3")) {
            if (at(ms, 700, 3)) click(mc, mid + 90, y - 48);
            if (at(ms, 950, 4)) click(mc, mid + 41, y);
            if (at(ms, 1350, 5)) image(mc, scene);
            if (at(ms, 1700, 6)) click(mc, mid - 60, 192);
            if (at(ms, 2050, 7)) image(mc, "cancel3");
        } else {
            if (at(ms, 700, 3)) move(mc, mid + (scene.equals("raise4") ? 30 : -30), y - 48);
            if (at(ms, 1550, 4)) image(mc, scene);
            if (at(ms, 1800, 5)) click(mc, mid + 30, y - 48);
            if (at(ms, 2100, 6)) image(mc, scene + "-pot");
            if (at(ms, 2350, 7)) {
                move(mc, mid, y - 24);
                mc.screen.mouseClicked(mid, y - 24, 0);
                mc.screen.mouseDragged(mid + 44, y - 24, 0, 44, 0);
                mc.screen.mouseReleased(mid + 44, y - 24, 0);
            }
            if (at(ms, 2650, 8)) image(mc, scene + "-drag");
        }
        return ms > 3000;
    }

    private boolean restore(Minecraft mc, HoldemState s, long ms) {
        if (at(ms, 250, 1)) mc.screen.keyPressed(GLFW.GLFW_KEY_ESCAPE, 0, 0);
        if (at(ms, 550, 2)) {
            check(mc.screen == null, "collapsed");
            image(mc, "hidden3");
            HoldemClicks.rightClickTable(mc);
        }
        if (at(ms, 950, 3)) {
            check(mc.screen instanceof HoldemScreen, "decision after right click");
            image(mc, "return3");
            mc.screen.keyPressed(GLFW.GLFW_KEY_E, 0, 0);
        }
        if (at(ms, 1450, 4)) {
            check(mc.screen instanceof InventoryScreen || mc.screen instanceof CreativeModeInventoryScreen,
                    "inventory during decision");
            image(mc, "inventory3");
            mc.screen.onClose();
        }
        if (at(ms, 1850, 5)) {
            check(mc.screen instanceof HoldemScreen && s.seconds() < 45, "decision after inventory");
            image(mc, "back3");
        }
        return ms > 2600;
    }

    private boolean at(long elapsed, int time, int index) {
        if (step + 1 != index || elapsed < time) return false;
        step++;
        return true;
    }
}
