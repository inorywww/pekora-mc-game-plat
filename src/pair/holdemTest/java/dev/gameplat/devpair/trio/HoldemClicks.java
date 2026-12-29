package dev.gameplat.devpair.trio;

import com.mojang.logging.LogUtils;
import dev.gameplat.common.client.texasholdem.HoldemClient;
import dev.gameplat.common.client.texasholdem.HoldemScreen;
import dev.gameplat.common.game.texasholdem.network.HoldemState;
import dev.gameplat.engine.games.texasholdem.betting.BetDecision;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayDeque;

import static dev.gameplat.devpair.trio.HoldemChecks.check;
import static dev.gameplat.devpair.trio.HoldemUiServer.MANUAL;
import static dev.gameplat.devpair.trio.TrioRun.*;
import static dev.gameplat.engine.games.texasholdem.betting.BetDecision.Action.*;
import static org.lwjgl.glfw.GLFW.*;

/** 操作上一帧实际绘制的 Screen，脚本绝不直接提交下注包。 */
final class HoldemClicks {
    private static final ArrayDeque<Runnable> steps = new ArrayDeque<>();
    private static long token, next;
    private static int middle, right, end, bottom, actionY;
    private static int seconds;

    static void tick(Minecraft mc, HoldemState state) {
        if (state.token() != token) {
            check(steps.isEmpty(), "decision changed during input");
            token = state.token();
            if (state.decision().isPresent()) {
                next = Util.getMillis() + (MANUAL ? 1600 : HoldemFilmSet.ENABLED ? 1100 : 650);
                plan(mc, state, state.decision().get());
            }
        }
        if (steps.isEmpty() || Util.getMillis() < next) return;
        steps.remove().run();
        next = Util.getMillis() + (HoldemFilmSet.ENABLED ? 700 : 380);
    }

    private static void plan(Minecraft mc, HoldemState s, BetDecision decision) {
        var v = s.view();
        var a = decision.amounts();
        int w = mc.getWindow().getGuiScaledWidth();
        bottom = mc.getWindow().getGuiScaledHeight();
        // 联调独立核对 1K、GUI 3 的实际命中位置，不从被测界面取按钮。
        check(w == 640 && bottom == 360, "expected 640x360 GUI");
        int span = 240;
        // 脚本按下注条件独立计算可见行的中心，金额栏固定以窗口为基准。
        middle = w / 2 + (a.callCost() > 0 ? 41 : 0) - (a.canRaise() ? 41 : 0);
        end = (w + span) / 2;
        right = middle + 82;
        actionY = 262;
        int top = actionY;
        boolean pair = v.seats().size() == 2;
        boolean opening = v.handNumber() == 1 && v.board().isEmpty();
        var action = decision.actions().contains(ALL_IN) ? ALL_IN : a.callCost() > 0 ? CALL : CHECK;
        if (HoldemFilmSet.ENABLED) {
            if (opening && a.toMatch() == 20) action = RAISE;
            else if (v.board().size() <= 3) action = a.callCost() == 0 ? CHECK : CALL;
        } else if (ROLE.equals("c") && decision.actions().contains(FOLD)) action = FOLD;
        else if (pair && opening && v.dealer() == s.self() && a.paid() == 10 && a.acceptsRaiseTo(160)) action = RAISE;
        else if (pair && v.handNumber() == 1 && v.board().size() <= 3 && a.callCost() < a.balance()) {
            action = a.callCost() == 0 ? CHECK : CALL;
        }
        check(decision.actions().contains(action), "illegal script action");
        LogUtils.getLogger().info("[H6] PLAN {} seats={} hand={} board={} paid={} call={} stack={} {}",
                ROLE, v.seats().size(), v.handNumber(), v.board().size(), a.paid(), a.callCost(), a.balance(), action);
        if (action == RAISE) {
            check(a.minRaiseTo() == 40 && a.allInTo() == 1000, "opening raise range");
            if (!MANUAL && !HoldemFilmSet.ENABLED) exercise(mc, s, span);
            steps.add(() -> click(mc, right, top));
            steps.add(() -> {
                // 开局滑条从 40 到 1000，向右移动全长的 1/8 恰好加到 160。
                click(mc, end - span + 32 + (span - 64) / 8, actionY - 24);
                key(mc, GLFW_KEY_ENTER);
            });
            steps.add(() -> {
                HoldemUi.image(mc, "amount");
                click(mc, right, top);
            });
        } else if (action == ALL_IN) {
            boolean call = a.balance() == a.callCost();
            var legal = decision.actions();
            steps.add(() -> {
                if (call) HoldemUi.image(mc, "call-pair");
                click(mc, call ? middle : right, top);
            });
            if (legal.contains(BET) || legal.contains(RAISE)) {
                steps.add(() -> click(mc, end - 16, actionY - 48));
                steps.add(() -> click(mc, right, top));
            }
            steps.add(() -> {
                HoldemUi.image(mc, call ? "all-in-call" : "all-in");
                key(mc, GLFW_KEY_ENTER);
            });
            steps.add(() -> click(mc, w / 2 + 60, bottom / 2 + 12));
        } else {
            int x = action == FOLD ? middle - 82 : middle;
            steps.add(() -> {
                if (x == w / 2 - 41) HoldemUi.image(mc, "check-pair");
                click(mc, x, top);
            });
        }
    }

    private static void exercise(Minecraft mc, HoldemState s, int span) {
        steps.add(() -> {
            check(HoldemClient.lookingAtTable(mc), "empty hands at own table");
            // 只在自动联调客户端本帧替换手持状态，立即还原，不发送物品操作。
            var inventory = mc.player.getInventory();
            for (int slot : new int[]{inventory.selected, net.minecraft.world.entity.player.Inventory.SLOT_OFFHAND}) {
                var original = inventory.getItem(slot);
                try {
                    inventory.setItem(slot, new ItemStack(Items.STICK));
                    check(!HoldemClient.lookingAtTable(mc), "held item obscured");
                } finally {
                    inventory.setItem(slot, original);
                }
            }
            check(HoldemClient.lookingAtTable(mc), "empty hands restored");
            seconds = s.seconds();
            LogUtils.getLogger().info("[H6] FOCUS {} cameraBefore={} / {}", ROLE, mc.player.getYRot(), mc.player.getXRot());
            mc.screen.mouseClicked(100, 100, 1);
            float yaw = mc.player.getYRot();
            mc.screen.mouseMoved(120, 118);
            mc.screen.mouseReleased(120, 118, 1);
            check(yaw != mc.player.getYRot(), "right drag");
            key(mc, GLFW_KEY_R);
        });
        steps.add(() -> {
            float expected = ROLE.equals("b") ? 16.44f : 11.78f;
            check(Math.abs(mc.player.getXRot() - expected) < .3, "recenter pitch");
            key(mc, GLFW_KEY_E);
        });
        steps.add(() -> {
            check(mc.screen instanceof InventoryScreen || mc.screen instanceof CreativeModeInventoryScreen,
                    "inventory " + mc.screen);
            mc.screen.onClose();
        });
        steps.add(() -> key(mc, GLFW_KEY_T));
        steps.add(() -> {
            check(mc.screen instanceof ChatScreen, "chat");
            mc.screen.onClose();
        });
        steps.add(() -> click(mc, 622, 18));
        steps.add(() -> {
            HoldemUi.image(mc, "gear");
            click(mc, 586, 42);
        });
        steps.add(() -> {
            check(HoldemClient.current().orElseThrow().confirming(), "gear confirmation");
            HoldemUi.image(mc, "clear-confirm");
            key(mc, GLFW_KEY_ESCAPE);
        });
        steps.add(() -> {
            check(!HoldemClient.current().orElseThrow().confirming(), "cancel clear");
            click(mc, right, actionY);
        });
        steps.add(() -> {
            int x = end - span + 42;
            mc.screen.mouseClicked(x, actionY - 24, 0);
            mc.screen.mouseDragged(x + 80, actionY - 24, 0, 80, 0);
            mc.screen.mouseReleased(x + 80, actionY - 24, 0);
        });
        steps.add(() -> click(mc, end - 14, actionY - 24));
        steps.add(() -> click(mc, end - span + 14, actionY - 24));
        steps.add(() -> click(mc, end - span + 14, actionY - 48));
        steps.add(() -> click(mc, end - span + 14, actionY - 24));
        steps.add(() -> HoldemUi.image(mc, "minimum"));
        steps.add(() -> click(mc, end - 16, actionY - 48));
        steps.add(() -> {
            mc.screen.mouseClicked(right, actionY, 0);
            mc.screen.mouseClicked(middle + 60, bottom / 2 + 12, 0);
            mc.screen.mouseReleased(right, actionY, 0);
            click(mc, middle + 60, bottom / 2 + 12);
            key(mc, GLFW_KEY_ENTER);
        });
        for (int i = 0; i < 3; i++) steps.add(() -> key(mc, GLFW_KEY_ESCAPE));
        steps.add(() -> {
            check(mc.screen == null, "Esc did not collapse");
            check(!HoldemClient.lookingAtTable(mc), "hidden overlays after Esc");
            HoldemUi.image(mc, "collapsed");
            check(!HoldemClient.startInspect(mc, GLFW_KEY_LEFT_ALT), "inspect restored decision");
            rightClickTable(mc);
        });
        steps.add(() -> {
            var current = HoldemClient.current().orElseThrow();
            check(mc.screen instanceof HoldemScreen && current.seconds() < seconds && token == current.token(), "restore");
            LogUtils.getLogger().info("[H6] RESTORE {} -> {} same token, input checks passed", seconds, current.seconds());
        });
    }

    static void rightClickTable(Minecraft mc) {
        var hit = new BlockHitResult(Vec3.atBottomCenterOf(CENTER).add(0, 1, 0), Direction.UP, CENTER, false);
        mc.gameMode.useItemOn(mc.player, InteractionHand.MAIN_HAND, hit);
    }

    static void settlement(Minecraft mc) {
        check(mc.screen instanceof HoldemScreen, "missing settlement screen");
        click(mc, mc.screen.width / 2, (int) (mc.screen.height * .77));
    }

    static void click(Minecraft mc, int x, int y) {
        check(mc.screen instanceof HoldemScreen, "missing table screen for click");
        mc.screen.mouseClicked(x, y, 0);
        mc.screen.mouseReleased(x, y, 0);
    }

    private static void key(Minecraft mc, int key) {
        check(mc.screen instanceof HoldemScreen, "missing table screen for key " + key);
        mc.screen.keyPressed(key, 0, 0);
        mc.screen.keyReleased(key, 0, 0);
    }
}
