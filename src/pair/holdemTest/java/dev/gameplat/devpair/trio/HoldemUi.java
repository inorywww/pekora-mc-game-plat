package dev.gameplat.devpair.trio;

import com.mojang.logging.LogUtils;
import dev.gameplat.common.client.ClientRoom;
import dev.gameplat.common.client.input.CardShortcut;
import dev.gameplat.common.client.texasholdem.HoldemClient;
import dev.gameplat.common.client.texasholdem.HoldemScreen;
import dev.gameplat.common.world.table.TableBlockEntity;
import dev.gameplat.engine.games.doudizhu.cards.PokerCard;
import dev.gameplat.engine.games.texasholdem.HoldemCard;
import dev.gameplat.forge.GamePlat;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.HashSet;
import java.util.Set;
import java.util.concurrent.CompletableFuture;

import static dev.gameplat.devpair.trio.HoldemChecks.check;
import static dev.gameplat.devpair.trio.HoldemUiServer.MANUAL;
import static dev.gameplat.devpair.trio.TrioRun.*;
import static org.lwjgl.glfw.GLFW.GLFW_KEY_LEFT_ALT;
import static org.lwjgl.glfw.GLFW.GLFW_KEY_UNKNOWN;

final class HoldemUi {
    static final boolean PLAYER = MANUAL && ROLE.equals("a");
    private static CompletableFuture<Void> reload;
    private static final Set<String> shots = new HashSet<>();
    private static int returned, seated, lastSize = -1;
    private static long scoreAt, revealAt, inspection, waitingClick;

    static boolean ready(Minecraft mc) {
        if (!MANUAL && ROLE.equals("a")) {
            if (reload == null) {
                reload = mc.reloadResourcePacks();
                return false;
            }
            if (!reload.isDone()) return false;
            reload.join();
            var assets = mc.getResourceManager();
            for (var card : PokerCard.deck()) {
                check(assets.getResource(ResourceLocation.tryBuild(GamePlat.MOD_ID,
                        "textures/gui/doudizhu/cards/" + card.id() + ".png")).isPresent(), "face " + card);
            }
            for (var name : new String[]{"texas_holdem_table", "game_chair"}) {
                var item = ForgeRegistries.ITEMS.getValue(ResourceLocation.tryBuild(GamePlat.MOD_ID, name));
                check(item != null && I18n.exists(item.getDescriptionId()), "item " + name);
                var model = mc.getItemRenderer().getModel(new ItemStack(item), mc.level, mc.player, 0);
                check(model != mc.getModelManager().getMissingModel(), "model " + name);
            }
            var table = (TableBlockEntity) mc.level.getBlockEntity(CENTER);
            check(table != null && table.getRenderBoundingBox().contains(CENTER.getX() + 2.9,
                    CENTER.getY() + 1.2, CENTER.getZ() + .5), "render bounds");
            check(I18n.get("gui.pekora_game_plat.texas_holdem.dealer").equals("庄"), "zh_cn");
            LogUtils.getLogger().info("[H6] RELOADED holdem={} poker={} models=2 bounds=true zh_cn",
                    HoldemCard.deck().size(), PokerCard.deck().size());
        }
        return true;
    }

    static void tick(Minecraft mc) {
        boolean trio = has("trio");
        var board = HoldemClient.publicAt(mc.level.dimension().location(), CENTER).orElse(null);
        var state = HoldemClient.current().orElse(null);
        if (board != null) {
            var v = board.view();
            check(board.self() == -1 && v.ownCards().isEmpty() && v.showdown().isEmpty() && v.result().isEmpty()
                    && v.score().isEmpty() && board.decision().isEmpty(), "public leak");
            if (!trio && ROLE.equals("c")) {
                check(state == null, "private state for passer");
                if (!has("passer")) mark("passer", true);
                mc.player.setYRot(180);
                mc.player.setXRot(13);
                if (v.board().size() == 5 && board.seconds() == 2) image(mc, "passer");
                return;
            }
        }
        if (state == null) {
            var room = ClientRoom.current().orElse(null);
            if (room == null || !room.center().equals(CENTER) || room.members().size() != (trio ? 3 : 2)) return;
            if (returned == room.members().size()) {
                if (ClientRoom.expanded() && !has("room" + returned + "-" + ROLE)) {
                    mark("room" + returned + "-" + ROLE, true);
                    LogUtils.getLogger().info("[H6] RETURN {} seats={}", ROLE, returned);
                }
            } else if (!PLAYER) HoldemProbe.ready(room);
            return;
        }
        var view = state.view();
        int count = view.seats().size();
        check(view.ownCards().size() == 2 && state.names().get(state.self()).equals("Table" + ROLE.toUpperCase()),
                "private projection");
        if (seated != count) {
            seated = count;
            scoreAt = 0;
        }
        if (lastSize != view.board().size()) {
            revealAt = Util.getMillis();
            lastSize = view.board().size();
            LogUtils.getLogger().info("[H6] BOARD {} seats={} board={} pot={} shown={} own=2", ROLE, count,
                    view.board(), view.pot(), view.showdown().keySet());
        }
        if (view.score().isPresent()) {
            if (scoreAt == 0) {
                scoreAt = Util.getMillis();
                returned = count;
                LogUtils.getLogger().info("[H6] SCORE {} seats={} {}", ROLE, count, view.score().get());
            }
            if (!PLAYER && Util.getMillis() - scoreAt > 900 && mc.screen instanceof HoldemScreen screen) {
                image(mc, "score-" + count);
                HoldemClicks.click(mc, screen.width / 2, screen.height - 24);
            }
            return;
        }
        if (view.result().isPresent()) {
            if (!MANUAL && count == 3) {
                check(view.showdown().size() == 2 && view.showdown().keySet().stream()
                        .noneMatch(id -> state.names().get(id).equals("TableC")), "folded exposure");
            }
            if (Util.getMillis() - revealAt > 1000) image(mc, "show-" + count);
            return;
        }
        if (state.seconds() > 0 && view.board().isEmpty() && Util.getMillis() - revealAt > 1400) image(mc, "seat-" + count);
        if (!MANUAL && count == 2 && view.handNumber() == 1 && view.board().isEmpty()
                && state.actor() == view.dealer() && state.self() != view.dealer()) {
            inspect(mc);
        }
        if (!PLAYER) HoldemClicks.tick(mc, state);
    }

    private static void inspect(Minecraft mc) {
        if (inspection == 0 && waitingClick == 0 && mc.screen == null) {
            HoldemClicks.rightClickTable(mc);
            waitingClick = Util.getMillis();
        } else if (inspection == 0 && waitingClick > 0 && Util.getMillis() - waitingClick > 750) {
            check(mc.screen == null, "right-click opened a menu while waiting");
            image(mc, "waiting-right-click");
            check(CardShortcut.keyboard(GLFW_KEY_LEFT_ALT, 0) == CardShortcut.INSPECT, "inspect binding");
            // 隐藏窗口没有物理按键。核对真实绑定后，按扫描码模式显式发送按下与松开。
            check(HoldemClient.startInspect(mc, GLFW_KEY_UNKNOWN), "inspect on");
            inspection = Util.getMillis();
        } else if (inspection > 0 && Util.getMillis() - inspection > 850) {
            check(mc.screen instanceof HoldemScreen, "inspect pointer");
            image(mc, "inspect");
            HoldemClicks.click(mc, mc.screen.width - 18, 18);
            HoldemClient.releaseInspect(GLFW_KEY_UNKNOWN);
            inspection = -Util.getMillis();
        } else if (inspection < -2 && Util.getMillis() + inspection > 450) {
            check(mc.screen instanceof HoldemScreen, "gear closed on Alt release");
            image(mc, "waiting-gear");
            mc.screen.keyPressed(org.lwjgl.glfw.GLFW.GLFW_KEY_ESCAPE, 0, 0);
            inspection = -1;
        } else if (inspection == -1 && mc.screen == null) {
            LogUtils.getLogger().info("[H6] INSPECT leftAlt=true released=true no decision");
            inspection = -2;
        }
    }

    static void image(Minecraft mc, String name) {
        if (MANUAL || !shots.add(name)) return;
        var target = mc.getMainRenderTarget();
        var camera = mc.gameRenderer.getMainCamera();
        check(target.width == 1920 && target.height == 1080 && mc.options.fov().get() == 70, "render size or FOV");
        LogUtils.getLogger().info("[H6] CAMERA {} eye={} yaw={} pitch={} scale={} size={}x{}", name,
                camera.getPosition(), camera.getYRot(), camera.getXRot(), mc.getWindow().getGuiScale(),
                target.width, target.height);
        Screenshot.grab(mc.gameDirectory, name + ".png", target,
                message -> LogUtils.getLogger().info("[H6] IMAGE {}", message.getString()));
    }
}
