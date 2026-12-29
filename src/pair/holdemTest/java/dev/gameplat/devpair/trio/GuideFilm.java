package dev.gameplat.devpair.trio;

import com.mojang.logging.LogUtils;
import dev.gameplat.common.client.input.CardShortcut;
import dev.gameplat.common.client.room.RoomPanelScreen;
import dev.gameplat.common.client.texasholdem.HoldemClient;
import dev.gameplat.common.client.texasholdem.HoldemScreen;
import dev.gameplat.common.client.texasholdem.guide.GuideLayout;
import dev.gameplat.common.game.texasholdem.network.HoldemState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import org.lwjgl.glfw.GLFW;

import static dev.gameplat.devpair.trio.HoldemChecks.check;

/** 第二组专用，所有点击均经过上一帧绘制的正式 Screen。相同牌例的分支独立恢复。 */
final class GuideFilm {
    // 0 依靠显式释放。GLFW_KEY_UNKNOWN 为 -1，会与鼠标左键的 ~0 混淆。
    private static final int INSPECT_KEY = 0;
    private int step;
    private long token;

    // 第二端仅旁证自己等待时的查看路径。隐藏窗口按现有联调方式模拟按下和释放，绝不提交下注。
    boolean inspect(String name, Minecraft mc, HoldemState s, long ms) {
        if (!name.equals("side")) return true;
        check(s.decision().isEmpty() && s.actor() != s.self(), "waiting only");
        if (at(ms, 1200, 1)) {
            check(CardShortcut.keyboard(GLFW.GLFW_KEY_LEFT_ALT, 0) == CardShortcut.INSPECT, "inspect binding");
            check(HoldemClient.startInspect(mc, INSPECT_KEY), "inspect waiting");
        }
        if (at(ms, 2100, 2)) click(mc, 580, 16);
        if (at(ms, 2900, 3)) move(mc, 576, 172);
        if (at(ms, 4400, 4)) {
            HoldemUi.image(mc, "waiting-guide");
            HoldemClient.releaseInspect(INSPECT_KEY);
        }
        if (ms < 5200) return false;
        check(mc.screen == null, "inspect did not close");
        HoldemUi.image(mc, "waiting-after");
        return true;
    }

    boolean advance(String name, Minecraft mc, HoldemState s, long ms) {
        if (name.equals("room")) return room(mc, ms);
        check(s != null && s.self() >= 0 && s.view().ownCards().size() == 2, "missing private hand");
        if (step == 0) {
            check(s.decision().isPresent() && s.view().seats().size() == 4, "expected four-seat decision");
            token = s.token();
        }
        if (s.decision().isPresent()) check(token == s.token(), "decision changed " + name);
        var self = s.view().seats().stream().filter(row -> row.seatId() == s.self()).findFirst().orElseThrow();
        switch (name) {
            case "raise" -> {
                if (at(ms, 900, 1)) move(mc, 238, 262);
                if (at(ms, 2400, 2)) move(mc, 320, 262);
                if (at(ms, 4000, 3)) click(mc, 402, 262);
                if (at(ms, 5100, 4)) click(mc, 281, 214);
                if (at(ms, 7250, 5)) click(mc, 359, 214);
                if (at(ms, 8900, 6)) {
                    click(mc, 449, 238);
                    key(mc, GLFW.GLFW_KEY_8);
                    key(mc, GLFW.GLFW_KEY_0);
                }
                if (at(ms, 9800, 7)) click(mc, 390, 262);
                if (at(ms, 10800, 8)) click(mc, 437, 214);
                if (at(ms, 11900, 9)) click(mc, 390, 262);
                if (at(ms, 13200, 10)) key(mc, GLFW.GLFW_KEY_ENTER);
                if (at(ms, 14200, 11)) click(mc, 260, 192);
                if (at(ms, 15400, 12)) click(mc, 281, 214);
                if (at(ms, 17300, 13)) click(mc, 390, 262);
                if (s.decision().isPresent()) return false;
                check(step == 13 && self.paidThisRound() == 160 && self.balance() == 840, "raise to 160");
            }
            case "side" -> {
                if (at(ms, 1100, 1)) click(mc, 580, 16);
                if (at(ms, 2600, 2)) move(mc, 576, 172);
                if (at(ms, 5550, 3)) move(mc, 490, 170);
                if (at(ms, 6700, 4)) click(mc, 580, 16);
                if (at(ms, 7400, 5)) key(mc, GLFW.GLFW_KEY_ESCAPE);
                if (at(ms, 8750, 6)) {
                    check(mc.screen == null, "decision hidden");
                    HoldemClicks.rightClickTable(mc);
                }
                if (at(ms, 9900, 7)) key(mc, GLFW.GLFW_KEY_E);
                if (at(ms, 10900, 8)) {
                    check(mc.screen instanceof InventoryScreen || mc.screen instanceof CreativeModeInventoryScreen,
                            "inventory " + mc.screen);
                    mc.screen.onClose();
                }
                if (at(ms, 12400, 9)) check(mc.screen instanceof HoldemScreen && s.seconds() <= 5, "restore timer");
                if (s.decision().isPresent()) return false;
                check(step == 9 && !self.folded() && self.balance() == 840, "free check");
            }
            case "short" -> {
                if (at(ms, 1600, 1)) click(mc, 361, 262);
                if (at(ms, 3950, 2)) click(mc, 260, 192);
                if (at(ms, 5450, 3)) click(mc, 361, 262);
                if (at(ms, 6900, 4)) move(mc, 380, 192);
                if (s.decision().isPresent()) return false;
                check(step == 4 && self.folded() && self.balance() == 35, "short all-in timeout");
            }
            default -> throw new IllegalArgumentException(name);
        }
        LogUtils.getLogger().info("[GUIDE] {} after {} ms own={}", name, ms, self);
        return true;
    }

    private boolean room(Minecraft mc, long ms) {
        check(mc.screen instanceof RoomPanelScreen, "room pointer");
        if (SettlementFixture.REVIEW) return reviewRoom(mc, ms);
        if (at(ms, 1500, 1)) click(mc, 510, 137);
        if (at(ms, 4400, 2)) click(mc, 397, 303);
        if (at(ms, 7350, 3)) click(mc, 397, 303);
        if (at(ms, 10500, 4)) click(mc, 397, 303);
        if (at(ms, 14000, 5)) click(mc, 590, 137);
        if (at(ms, 17600, 6)) click(mc, 550, 235);
        return step == 6; // 准备成功会收起房间，服务端下一段前核实准备状态。
    }

    private boolean reviewRoom(Minecraft mc, long ms) {
        int w = mc.screen.width, h = mc.screen.height;
        // 双人房高 146、宽 164。分别验证标题被覆盖和两块面板并排的情况。
        int left = w - 172, top = (h - 146) / 2, button = top + 118;
        var guide = GuideLayout.fit(w, h, left, button);
        int right = guide.left() + Math.round(GuideLayout.WIDTH * guide.scale());
        check(SettlementFixture.COMPACT ? right > left + 41 : right < left, "room overlap");
        int y = guide.top() + Math.round(281 * guide.scale());
        if (at(ms, 1100, 1)) roomClick(mc, left + 41, top + 29, "intro", ms);
        if (at(ms, 3650, 2)) roomClick(mc, guide.left() + Math.round(62 * guide.scale()), y, "closeIntro", ms);
        if (at(ms, 4750, 3)) roomClick(mc, left + 123, top + 29, "ranks", ms);
        if (at(ms, 7450, 4)) roomClick(mc, guide.left() + Math.round(214 * guide.scale()), y, "closeRanks", ms);
        if (at(ms, 8300, 5)) roomClick(mc, left + 82, button + 10, "ready", ms);
        return step == 5;
    }

    private static void roomClick(Minecraft mc, int x, int y, String event, long ms) {
        click(mc, x, y);
        ActionFilm.log("room", event, ms);
    }

    private boolean at(long now, long target, int index) {
        if (index != step + 1 || now < target) return false;
        step = index;
        return true;
    }

    static void click(Minecraft mc, int x, int y) {
        move(mc, x, y);
        mc.screen.mouseClicked(x, y, 0);
        mc.screen.mouseReleased(x, y, 0);
    }

    // 不移动桌面鼠标。仅调用该隐藏测试窗口原有的光标回调，渲染仍读 MouseHandler 的真实位置。
    static void move(Minecraft mc, int x, int y) {
        check(mc.screen instanceof HoldemScreen || mc.screen instanceof RoomPanelScreen, "missing screen");
        var window = mc.getWindow();
        long id = window.getWindow();
        var cursor = GLFW.glfwSetCursorPosCallback(id, null);
        check(cursor != null, "missing cursor callback");
        GLFW.glfwSetCursorPosCallback(id, cursor);
        cursor.invoke(id, (x + .5) * window.getScreenWidth() / window.getGuiScaledWidth(),
                (y + .5) * window.getScreenHeight() / window.getGuiScaledHeight());
    }

    private static void key(Minecraft mc, int key) {
        check(mc.screen instanceof HoldemScreen, "key outside decision " + key);
        var screen = mc.screen;
        screen.keyPressed(key, 0, 0);
        screen.keyReleased(key, 0, 0);
    }
}
