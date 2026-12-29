package dev.gameplat.devpair.trio;

import com.mojang.logging.LogUtils;
import dev.gameplat.common.client.ClientRoom;
import dev.gameplat.common.client.input.CardShortcut;
import dev.gameplat.common.client.room.RoomPanelScreen;
import dev.gameplat.common.client.texasholdem.HoldemClient;
import dev.gameplat.common.client.texasholdem.HoldemScreen;
import dev.gameplat.common.game.texasholdem.network.HoldemAction;
import dev.gameplat.common.game.texasholdem.network.HoldemState;
import dev.gameplat.engine.games.texasholdem.betting.BetDecision.Action;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import org.lwjgl.glfw.GLFW;
import org.slf4j.Logger;

import java.util.EnumSet;

import static dev.gameplat.devpair.trio.GuideFilm.*;
import static dev.gameplat.devpair.trio.HoldemChecks.check;
import static dev.gameplat.engine.games.texasholdem.betting.BetDecision.Action.*;

/** 一人一电脑。从准备房进入，沿用正式操作、计时和回房逻辑，全程只录 A。 */
final class BasicFilm {
    private static final Logger LOG = LogUtils.getLogger();
    private final EnumSet<Action> observed = EnumSet.noneOf(Action.class);
    private int step, hand, readingHand, inspect;
    private long opened, readAt, token, waitAt, lastEvent;
    private boolean started, sent, returning;

    boolean advance(Minecraft mc, HoldemState s, long ms) {
        if (!started) {
            room(mc, ms);
            return false;
        }
        if (s == null) {
            if (!returning || !(mc.screen instanceof RoomPanelScreen)) return false;
            check(ClientRoom.current().orElseThrow().members().size() == 1, "back to solo room");
            log("roomAgain", ms);
            return true;
        }
        var v = s.view();
        check(!s.paused() && v.seats().size() == 2 && v.handLimit() == 4 && s.self() >= 0
                && s.drivers().computers().size() == 1, "heads-up");
        if (v.handNumber() != hand) {
            check(v.handNumber() == hand + 1 && readingHand == hand, "skipped reading");
            if (hand == 1) check(ms - readAt < 8000 && sent, "early ready");
            if (hand == 2) check(ms - readAt >= 11_500 && ms - readAt < 13_500 && !sent, "natural timer");
            hand++;
            lastEvent = 0;
            log("deal" + hand, ms);
        }
        for (var row : s.motion().actions()) {
            if (row.id() <= lastEvent) continue;
            lastEvent = row.id();
            if (row.source() == HoldemAction.Source.PLAYER) {
                check(row.seat() == s.self(), "player attribution");
                observed.add(Action.valueOf(row.kind().name()));
            }
            check(row.source() != HoldemAction.Source.TIMEOUT, "unexpected timeout");
            LOG.info("[T5A] ACTION hand={} nano={} row={}", hand, System.nanoTime(), row);
        }
        if (v.score().isPresent() || s.ready().total() > 0) {
            result(mc, s, ms);
        } else if (s.decision().isPresent()) {
            if (token != s.token()) {
                check(s.seconds() >= 44, "time consumed before decision");
                token = s.token();
                opened = ms;
                step = 0;
                sent = false;
                log("decision" + hand + "-" + v.board().size(), ms);
            }
            if (!sent) play(mc, s, ms - opened);
        } else if (hand == 1 && v.board().isEmpty() && s.actor() >= 0 && inspect < 3) {
            inspect(mc, ms);
        }
        return false;
    }

    private void room(Minecraft mc, long ms) {
        check(mc.screen instanceof RoomPanelScreen, "solo room");
        var room = ClientRoom.current().orElseThrow();
        check(room.canFill() && room.members().size() == 1 && room.chairMask() == BasicFixture.CHAIRS, "solo fill");
        if (at(ms, 900, 1)) click(mc, 510, 153);
        for (int page = 1; page <= 4; page++) {
            if (at(ms, 900 + 2650 * page, page + 1)) click(mc, 392, 296);
        }
        if (at(ms, 12_100, 6)) click(mc, 590, 153);
        if (at(ms, 15_500, 7)) click(mc, 234, 296);
        if (at(ms, 16_600, 8)) {
            click(mc, 590, 218);
            log("fill", ms);
            started = true;
        }
    }

    private void inspect(Minecraft mc, long ms) {
        if (inspect == 0) {
            waitAt = ms;
            check(CardShortcut.keyboard(GLFW.GLFW_KEY_LEFT_ALT, 0) == CardShortcut.INSPECT
                    && HoldemClient.startInspect(mc, 0), "waiting inspect");
            inspect++;
        } else if (inspect == 1 && ms - waitAt > 500) {
            click(mc, 580, 16);
            inspect++;
        } else if (inspect == 2 && ms - waitAt > 2150) {
            HoldemClient.releaseInspect(0);
            inspect++;
            log("released", ms);
        }
    }

    private void play(Minecraft mc, HoldemState s, long t) {
        var decision = s.decision().orElseThrow();
        int board = s.view().board().size();
        if (hand == 1 && board == 0) {
            check(decision.accepts(RAISE, 50) && inspect == 3, "raise after inspection");
            if (at(t, 800, 1)) click(mc, 361, 262);
            if (at(t, 1600, 2)) click(mc, 426, 238);
            if (at(t, 2500, 3)) click(mc, 214, 238);
            if (at(t, 3100, 4)) click(mc, 426, 238);
            if (at(t, 4400, 5)) send(mc, 390, 262, RAISE);
        } else if (hand == 1 && board == 3) {
            check(decision.accepts(BET, 30) && decision.amounts().shortcuts().size() == 4, "flop bet");
            if (at(t, 800, 1)) click(mc, 361, 262);
            if (at(t, 1450, 2)) move(mc, 290, 214);
            if (at(t, 3200, 3)) move(mc, 350, 214);
            if (at(t, 4900, 4)) click(mc, 320, 238);
            if (at(t, 5600, 5)) click(mc, 230, 214);
            if (at(t, 6300, 6)) click(mc, 426, 238);
            if (at(t, 7600, 7)) send(mc, 390, 262, BET);
        } else if (hand == 1 && board == 4 && decision.accepts(CHECK, 0)) {
            if (at(t, 750, 1)) mc.screen.keyPressed(GLFW.GLFW_KEY_ESCAPE, 0, 0);
            if (at(t, 1600, 2)) {
                check(mc.screen == null, "Esc hides decision");
                HoldemClicks.rightClickTable(mc);
            }
            if (at(t, 2700, 3)) {
                check(mc.screen instanceof HoldemScreen, "right click restores decision");
                mc.screen.keyPressed(GLFW.GLFW_KEY_E, 0, 0);
            }
            if (at(t, 3800, 4)) {
                check(mc.screen instanceof InventoryScreen || mc.screen instanceof CreativeModeInventoryScreen,
                        "inventory opens");
                mc.screen.onClose();
            }
            if (at(t, 4900, 5)) {
                check(s.seconds() <= 41, "clock reset");
                send(mc, 279, 262, CHECK);
            }
        } else if (hand == 4) {
            check(decision.actions().contains(RAISE), "last hand raise");
            if (at(t, 1000, 1)) click(mc, 402, 262);
            if (at(t, 1800, 2)) click(mc, 410, 214);
            if (at(t, 2800, 3)) click(mc, 390, 262);
            if (at(t, 4600, 4)) click(mc, 260, 192);
            if (at(t, 5550, 5)) click(mc, 390, 262);
            if (at(t, 7700, 6)) send(mc, 380, 192, ALL_IN);
        } else {
            var action = decision.actions().contains(FOLD) ? (hand == 1 ? CALL : FOLD) : CHECK;
            int x = action == CALL ? 320 : action == CHECK ? 279 : decision.amounts().canRaise() ? 238 : 279;
            if (at(t, 500, 1)) move(mc, x, 262);
            if (at(t, 2000, 2)) send(mc, x, 262, action);
        }
    }

    private void result(Minecraft mc, HoldemState s, long ms) {
        if (readingHand != hand) {
            var own = s.view().result().orElseThrow().changes().get(s.self());
            if (hand == 1) check(own.invested() == 100 && own.won() == 200 && own.net() == 100, "showdown");
            if (hand == 2) check(own.net() == -10 && s.view().showdown().isEmpty(), "fold loss");
            check(hand == 4 ? s.view().score().orElseThrow().hands() == 4 : s.ready().total() == 1,
                    "only human prepares");
            readAt = ms;
            readingHand = hand;
            sent = false;
            LOG.info("[T5A] READ hand={} nano={} ms={} own={} seconds={}", hand, System.nanoTime(), ms, own, s.seconds());
        }
        if (sent || hand == 2 || ms - readAt < (hand == 4 ? 5500 : 3600)) return;
        if (hand == 4) {
            check(observed.equals(EnumSet.allOf(Action.class)), "missing player actions " + observed);
            returning = true;
        }
        HoldemClicks.settlement(mc);
        sent = true;
        log(returning ? "return" : "ready" + hand, ms);
    }

    private boolean at(long elapsed, int time, int index) {
        if (step + 1 != index || elapsed < time) return false;
        step++;
        return true;
    }

    private void send(Minecraft mc, int x, int y, Action action) {
        click(mc, x, y);
        sent = true;
        LOG.info("[T5A] SEND hand={} action={} nano={}", hand, action, System.nanoTime());
    }

    private static void log(String event, long ms) {
        LOG.info("[T5A] EVENT {} nano={} ms={}", event, System.nanoTime(), ms);
    }
}
