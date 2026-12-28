package dev.gameplat.common.client.room;

import dev.gameplat.common.client.ClientColorCards;
import dev.gameplat.common.client.ClientLeaderboard;
import dev.gameplat.common.client.ClientRoom;
import dev.gameplat.common.client.colorcards.input.CardInputMode;
import dev.gameplat.common.client.colorcards.screen.ColorCardsScreen;
import dev.gameplat.common.client.doudizhu.DoudizhuClient;
import dev.gameplat.common.client.doudizhu.DoudizhuScreen;
import dev.gameplat.common.client.input.TableScreen;
import dev.gameplat.forge.GamePlat;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.lwjgl.glfw.GLFW;

import static dev.gameplat.common.client.room.SceneTable.*;

/** 与房间面板共用实际命中布局。只由 -Pautomation -Pscene 编译。 */
@Mod.EventBusSubscriber(modid = GamePlat.MOD_ID, value = Dist.CLIENT)
public final class SceneClient {
    private enum Step { WINDOW, ACTIVATE, FOCUS, ROOM, BOARD, START, WAIT_DECISION, DECISION, INVENTORY, RETURN, FOLD, FOLDED, RESTORE, RESTORED, EXIT }
    private static Step step = Step.WINDOW;
    private static final long BOOT = Util.getMillis();
    private static long since;
    private static boolean done;
    private static long window;

    @SubscribeEvent
    public static void render(TickEvent.RenderTickEvent event) {
        if (event.phase != TickEvent.Phase.END || done) return;
        var mc = Minecraft.getInstance();
        try {
            long now = Util.getMillis();
            check(now - BOOT < 90_000, "timeout " + mc.screen);
            if (step == Step.WINDOW) {
                long id = mc.getWindow().getWindow();
                GLFW.glfwHideWindow(id);
                GLFW.glfwSetWindowAttrib(id, GLFW.GLFW_DECORATED, GLFW.GLFW_FALSE);
                GLFW.glfwSetWindowSize(id, 1920, 1080);
                advance(Step.ACTIVATE);
                return;
            }
            if (!seated || mc.player == null || mc.level == null || mc.getOverlay() != null) return;
            // Retina 上将游戏主渲染目标也设为 1K，截图保留渲染原图。
            var win = mc.getWindow();
            if (win.getWidth() != 1920 || win.getHeight() != 1080) {
                win.setWidth(1920);
                win.setHeight(1080);
                mc.resizeDisplay();
                return;
            }
            if (now - since < (step == Step.RESTORE ? 1200 : 500)) return;
            switch (step) {
                case ACTIVATE -> {
                    // 隐藏窗口不会收到系统激活事件。先让共用界面在前台完成一帧绘制。
                    mc.setWindowActive(true);
                    mc.player.getInventory().selected = 8;
                    advance(Step.FOCUS);
                }
                case FOCUS, ROOM, BOARD -> room(mc);
                case START -> {
                    start = true;
                    advance(Step.WAIT_DECISION);
                }
                case WAIT_DECISION, DECISION, RETURN, FOLD, RESTORED -> game(mc);
                case INVENTORY -> {
                    check(mc.screen instanceof AbstractContainerScreen<?>, "inventory overridden");
                    mc.setScreen(null);
                    advance(Step.RETURN);
                }
                case FOLDED -> {
                    check(mc.screen == null, "decision reopened");
                    shot(mc, "folded");
                    advance(Step.RESTORE);
                }
                case RESTORE -> {
                    check(mc.screen == null, "fold lost on timer refresh");
                    restore = true;
                    advance(Step.RESTORED);
                }
                case EXIT -> {
                    log("PASS");
                    done = true;
                    mc.stop();
                }
            }
        } catch (RuntimeException | AssertionError failure) {
            log("FAILED " + step + " " + failure);
            failure.printStackTrace();
            done = true;
            mc.stop();
        }
    }

    private static void room(Minecraft mc) {
        if (!(mc.screen instanceof RoomPanelScreen panel)) return;
        var view = ClientRoom.current().orElseThrow();
        var box = RoomPanelLayout.fit(panel.width, panel.height, view);
        int x = (box.right() - 30) * box.scale();
        int y = (box.top() - 12) * box.scale();
        if (step == Step.FOCUS) {
            mc.gui.getChat().clearMessages(false);
            mc.setWindowActive(false);
            check(!panel.foreground(), "inactive");
            mc.setWindowActive(true);
            click(panel, x, y);
            check(!ClientLeaderboard.openIn(view), "activation click leaked");
            advance(Step.ROOM);
        } else if (step == Step.ROOM) {
            shot(mc, "room");
            click(panel, x, y);
            check(ClientLeaderboard.openIn(view), "leaderboard missing");
            advance(Step.BOARD);
        } else if (!ClientLeaderboard.loading()) {
            check(POKER ? ClientLeaderboard.ranking().isPresent() : ClientLeaderboard.current().isPresent(), "wrong board");
            shot(mc, "board");
            panel.keyPressed(GLFW.GLFW_KEY_ESCAPE, 1, 0);
            panel.keyPressed(GLFW.GLFW_KEY_ESCAPE, 1, 0);
            check(mc.screen == panel && !ClientLeaderboard.openIn(view) && ClientRoom.expanded(), "repeated Esc");
            panel.keyReleased(GLFW.GLFW_KEY_ESCAPE, 1, 0);
            advance(Step.START);
        }
    }

    private static void game(Minecraft mc) {
        if (!(mc.screen instanceof TableScreen screen)
                || !(POKER ? screen instanceof DoudizhuScreen : screen instanceof ColorCardsScreen)) return;
        if (step == Step.WAIT_DECISION) {
            // 等本人限时操作真正出现，再留出界面展开时间，避免截到发牌或上一手的过渡帧。
            window = decision(mc);
            advance(Step.DECISION);
        } else if (step == Step.DECISION) {
            shot(mc, "decision");
            screen.keyPressed(GLFW.GLFW_KEY_E, 0, 0);
            check(mc.screen instanceof AbstractContainerScreen<?>, "inventory not opened");
            advance(Step.INVENTORY);
        } else if (step == Step.RETURN) {
            advance(Step.FOLD);
        } else if (step == Step.FOLD) {
            screen.keyPressed(GLFW.GLFW_KEY_ESCAPE, 1, 0);
            screen.keyReleased(GLFW.GLFW_KEY_ESCAPE, 1, 0);
            check(mc.screen == null, "fold failed");
            advance(Step.FOLDED);
        } else {
            shot(mc, "restored");
            advance(Step.EXIT);
        }
    }

    private static void click(TableScreen screen, int x, int y) {
        screen.mouseClicked(x, y, GLFW.GLFW_MOUSE_BUTTON_LEFT);
        screen.mouseReleased(x, y, GLFW.GLFW_MOUSE_BUTTON_LEFT);
    }

    private static void advance(Step next) {
        log("STEP " + next);
        step = next;
        since = Util.getMillis();
    }

    private static long decision(Minecraft mc) {
        if (POKER) {
            var view = DoudizhuClient.current().orElseThrow();
            check(view.timedDecision() && view.hand().size() == 17, "expected bidding");
            return view.window();
        }
        var view = ClientColorCards.current().orElseThrow();
        check(CardInputMode.hasTimedDecision(view, mc.player.getUUID()) && !CardInputMode.automatic(view),
                "expected manual turn");
        return view.table().orElseThrow().timer().windowId();
    }

    private static void shot(Minecraft mc, String name) {
        if (step == Step.DECISION || step == Step.FOLDED || step == Step.RESTORED) {
            check(decision(mc) == window, "changed decision");
        }
        var win = mc.getWindow();
        int[] width = {0}, height = {0};
        GLFW.glfwGetWindowSize(win.getWindow(), width, height);
        var target = mc.getMainRenderTarget();
        log("SHOT " + name + " window=" + width[0] + "x" + height[0]
                + " render=" + target.width + "x" + target.height + " gui=" + win.getGuiScale()
                + " fov=" + mc.options.fov().get() + " lang=" + mc.options.languageCode);
        check(width[0] == 1920 && height[0] == 1080 && target.width == 1920 && target.height == 1080
                && win.getGuiScale() == 3 && mc.options.fov().get() == 70
                && "zh_cn".equals(mc.options.languageCode), "unexpected capture settings");
        Screenshot.grab(mc.gameDirectory, name + ".png", target, message -> log(message.getString()));
    }
}
