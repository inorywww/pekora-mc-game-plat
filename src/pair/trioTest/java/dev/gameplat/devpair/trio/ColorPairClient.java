package dev.gameplat.devpair.trio;

import com.mojang.logging.LogUtils;
import dev.gameplat.common.client.ClientColorCards;
import dev.gameplat.common.client.ClientRoom;
import dev.gameplat.common.client.colorcards.hand.HandArea;
import dev.gameplat.common.client.colorcards.hand.HandSelection;
import dev.gameplat.common.client.colorcards.input.CardInputMode;
import dev.gameplat.common.client.colorcards.screen.ColorCardsScreen;
import dev.gameplat.common.client.colorcards.screen.ColorCardsUiLayout;
import dev.gameplat.common.game.colorcards.network.request.ColorCardsActionRequest;
import dev.gameplat.common.game.colorcards.view.ColorCardsSnapshot;
import dev.gameplat.engine.games.colorcards.TurnPacing;
import dev.gameplat.forge.network.ColorCardsNetwork;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import org.slf4j.Logger;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static dev.gameplat.devpair.trio.TrioRun.*;
import static dev.gameplat.engine.games.colorcards.view.ColorCardsView.Action.DRAW;

/** 固定牌序只需选本席可出的首张数字牌。连续无解时，A 等到期，B 点击摸牌按钮。 */
final class ColorPairClient {
    private static final Logger LOG = LogUtils.getLogger();
    private static final Map<Long, Long> observed = new HashMap<>();
    private static boolean captured;
    private static long window = -1, actAt;
    private static boolean acted, settled;
    private static long resultAt = -1;

    private ColorPairClient() {}

    static boolean inGame(Minecraft mc) {
        if (has("complete")) {
            LOG.info("[TRIO-COLOR] EXIT {}", ROLE);
            mc.stop();
            return true;
        }
        var snapshot = ClientColorCards.current().orElse(null);
        if (snapshot == null) return false;
        if (!read("table").equals(snapshot.tableId().toString()) || snapshot.seats().size() != 2) {
            throw new IllegalStateException("Unexpected color table");
        }
        var player = mc.player.getUUID();
        if (snapshot.settlement().isPresent()) {
            if (settled) return false;
            if (!has("verified")) return true;
            if (snapshot.settlement().get().entries().size() != 2 || snapshot.personal().isPresent()) {
                throw new IllegalStateException("Bad settlement");
            }
            // 默认立即重开，另用 Listen 保留整段末手、落冠和成绩单供混音验证。
            if (LISTEN) {
                long now = Util.getMillis();
                if (resultAt < 0) resultAt = now;
                if (now - resultAt < TurnPacing.MAX) return true;
            }
            for (var id : read("verified").split(",")) {
                long remaining = observed.getOrDefault(Long.parseLong(id), 0L);
                if (remaining < 27000 || remaining > 30000) throw new IllegalStateException("Public timing " + remaining);
                LOG.info("[TRIO-COLOR] PUBLIC_TIMER {} window={} remainingMs={}", ROLE, id, remaining);
            }
            settled = true;
            LOG.info("[TRIO-COLOR] SETTLED {} {}", ROLE, snapshot.roundId());
            ClientColorCards.dismissSettlement();
            ClientRoom.returnToTable(snapshot.tableId());
            return false;
        }
        var hand = snapshot.personal().orElseThrow();
        var seat = snapshot.seats().stream().filter(s -> player.equals(s.playerId().orElse(null))).findFirst().orElseThrow();
        if (seat.seat() != hand.seat() || hand.hand().size() != seat.remaining()) {
            throw new IllegalStateException("Mismatched seat or hand");
        }
        if (!snapshot.roundId().toString().equals(read("first"))) {
            if (!settled || hand.hand().size() != 7) throw new IllegalStateException("Invalid new hand");
            if (!has("second-" + ROLE)) {
                mark("second-" + ROLE, snapshot.roundId());
                LOG.info("[TRIO-COLOR] REMATCH {} {}", ROLE, snapshot.roundId());
            }
            return true;
        }
        var table = snapshot.table().orElseThrow();
        if (!table.timer().hasDecision()) return true;
        long id = table.timer().windowId();
        if (table.timer().durationMillis() != 30000 || (hand.seat() != table.actingSeat() && hand.decision().isPresent())) {
            throw new IllegalStateException("Unexpected public duration or foreign action");
        }
        observed.putIfAbsent(id, table.remainingMillis());
        if (id == 3 && !captured && table.remainingMillis() < 29000) {
            captured = true;
            Screenshot.grab(mc.gameDirectory, "DRAW.png", mc.getMainRenderTarget(),
                    msg -> LOG.info("[TRIO-COLOR] DRAW {}", ROLE));
        }
        if (hand.decision().isEmpty()) return true;
        if (window != id) {
            window = id;
            acted = false;
            actAt = Util.getMillis() + 600;
        }
        if (acted || Util.getMillis() < actAt) return true;
        acted = true;
        act(snapshot, mc);
        return true;
    }

    private static void act(ColorCardsSnapshot view, Minecraft mc) {
        var choice = view.personal().orElseThrow().decision().orElseThrow();
        var token = choice.token();
        if (choice.automatic()) {
            var viewer = mc.player.getUUID();
            if (!choice.actions().contains(DRAW)
                    || CardInputMode.resolve(view, viewer, true, false, false) != CardInputMode.POINTER) {
                throw new IllegalStateException("Missing automatic draw control");
            }
            if (window == 4) {
                if (!(mc.screen instanceof ColorCardsScreen screen)) throw new IllegalStateException("Missing pointer screen");
                var area = HandArea.fit(screen.width, screen.height, view.personal().orElseThrow().hand().size());
                var buttons = ColorCardsUiLayout.actionButtons(screen.width, area.baseY(), view, new HandSelection().evaluate(view));
                if (buttons.size() != 1 || buttons.get(0).kind() != ColorCardsUiLayout.ButtonKind.DRAW
                        || !buttons.get(0).enabled()) throw new IllegalStateException("Expected one draw button");
                Screenshot.grab(mc.gameDirectory, "DRAW_NEXT.png", mc.getMainRenderTarget(),
                        msg -> LOG.info("[TRIO-COLOR] DRAW_NEXT {}", ROLE));
                var button = buttons.get(0);
                int x = button.x() + button.width() / 2, y = button.y() + button.height() / 2;
                screen.mouseMoved(x, y);
                screen.mouseClicked(x, y, 0);
                screen.mouseReleased(x, y, 0);
                if (!ClientColorCards.alreadySubmitted(view)) throw new IllegalStateException("Button did not submit");
                LOG.info("[TRIO-COLOR] CLICK_DRAW {} window={}", ROLE, window);
            } else {
                LOG.info("[TRIO-COLOR] WAIT {} window={}", ROLE, window);
            }
            return;
        }
        var card = choice.playable().stream().filter(c -> c.number() >= 0).findFirst().orElseThrow();
        var request = ColorCardsActionRequest.play(view.tableId(), token, List.of(card.id()));
        ColorCardsNetwork.sendAction(ClientColorCards.prepare(request).orElseThrow());
    }
}
