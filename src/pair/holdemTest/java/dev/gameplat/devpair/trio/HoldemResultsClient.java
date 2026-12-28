package dev.gameplat.devpair.trio;

import com.mojang.logging.LogUtils;
import dev.gameplat.common.client.ClientLeaderboard;
import dev.gameplat.common.client.ClientRoom;
import dev.gameplat.common.client.room.RoomPanelScreen;
import dev.gameplat.common.client.texasholdem.HoldemClient;
import dev.gameplat.common.game.texasholdem.network.HoldemRequest;
import dev.gameplat.common.network.RoomView;
import dev.gameplat.forge.network.HoldemNetwork;
import dev.gameplat.forge.network.RoomNetwork;
import net.minecraft.client.Minecraft;
import org.lwjgl.glfw.GLFW;

import static dev.gameplat.devpair.trio.HoldemChecks.check;
import static dev.gameplat.devpair.trio.TrioRun.*;
import static dev.gameplat.engine.games.texasholdem.betting.BetDecision.Action.*;

final class HoldemResultsClient {
    private static int delay, score, board;
    private static long sent;
    private static boolean started, closed, mixedScore;
    private static int net;

    static void tick(Minecraft mc) {
        if (!has("pair")) return;
        var s = HoldemClient.current().orElse(null);
        if (s == null) {
            if (has("dropped") && !has("returned")) return;
            var room = ClientRoom.current().orElse(null);
            if (room == null || !(mc.screen instanceof RoomPanelScreen)) return;
            if (closed) {
                var key = (mixedScore ? "mix-" : "room-") + ROLE;
                if (!has(key)) mark(key, true);
                if (ROLE.equals("a") && !has("rank-a")) ranking(mc);
            }
            if (started && (!has("mix") || room.members().size() != 4 || has("mix-" + ROLE))) return;
            if (--delay > 0) return;
            if (room.action() == RoomView.Action.READY) RoomNetwork.sendAction(room);
            if (room.action() == RoomView.Action.START) RoomNetwork.sendAction(room, has("mix"));
            delay = 10;
            return;
        }
        started = true;
        boolean mixed = s.view().handLimit() == 16;
        if (s.view().score().isPresent()) {
            if (closed || ++score < 20) return;
            var result = s.view().score().orElseThrow();
            net = result.net().get(s.self());
            check(result.balances().get(s.self()) == net + 1000, "score");
            if (ROLE.equals("b") && !has(mixed ? "mix-a" : "room-a")) return;
            LogUtils.getLogger().info("[H8] {} score {} closed independently", ROLE, result);
            HoldemUi.image(mc, mixed ? "mixed" : "ranked");
            if (ROLE.equals("a")) HoldemClicks.click(mc, mc.screen.width / 2, mc.screen.height - 24);
            else mc.screen.keyPressed(GLFW.GLFW_KEY_ESCAPE, 0, 0);
            mixedScore = mixed;
            closed = true;
            return;
        }
        closed = false;
        score = 0;
        if (s.decision().isEmpty() || sent == s.token()) return;
        if (ROLE.equals("b") && !has("dropped")) {
            HoldemCompanionClient.disconnect(mc, s.self());
            return;
        }
        var d = s.decision().orElseThrow();
        var action = has("returned") && d.actions().contains(ALL_IN) ? ALL_IN :
                d.actions().contains(CHECK) ? CHECK : d.actions().contains(CALL) ? CALL : FOLD;
        HoldemNetwork.send(HoldemRequest.bet(s, action, action == ALL_IN ? d.amounts().allInTo() : 0));
        sent = s.token();
    }

    private static void ranking(Minecraft mc) {
        var scores = ClientLeaderboard.holdem().orElse(null);
        if (scores == null) {
            if (++board % 20 == 0) {
                check(mc.screen.width == 640 && mc.screen.height == 360, "GUI scale");
                mc.screen.mouseClicked(565, 95, 0);
                mc.screen.mouseReleased(565, 95, 0);
            }
            return;
        }
        var self = scores.personal().orElseThrow();
        check(scores.rows().size() == 10 && scores.rows().stream().allMatch(r -> !r.self() && r.rank() == 1)
                && self.self() && self.net() == net && self.games() == 1, "top and personal");
        if (++board % 20 != 0) return;
        HoldemUi.image(mc, "board");
        mc.screen.keyPressed(GLFW.GLFW_KEY_ESCAPE, 0, 0);
        mark("rank-a", true);
    }
}
