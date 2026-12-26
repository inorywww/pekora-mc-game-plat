package dev.gameplat.devpair.trio;

import com.mojang.logging.LogUtils;
import dev.gameplat.common.client.ClientColorCards;
import dev.gameplat.common.game.colorcards.network.request.ColorCardsActionRequest;
import dev.gameplat.common.game.colorcards.view.ColorCardsSnapshot;
import dev.gameplat.engine.games.colorcards.card.CardKind;
import dev.gameplat.engine.games.colorcards.view.ColorCardsView.Decision;
import dev.gameplat.engine.games.colorcards.view.ColorCardsView.Token;
import dev.gameplat.forge.network.ColorCardsNetwork;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import org.slf4j.Logger;

import java.util.List;
import java.util.UUID;

import static dev.gameplat.engine.games.colorcards.view.ColorCardsView.Action.*;

/** 仅在转盘练习桌代打 TableB。只按本席收到的合法操作提交，自动窗口照常等服务端执行。 */
final class WheelPracticePlayer {
    private static final Logger LOG = LogUtils.getLogger();
    private static Token thinking;
    private static long actAt;

    private WheelPracticePlayer() {}

    static void tick(Minecraft mc, ColorCardsSnapshot view) {
        if (!"b".equals(TrioRun.ROLE) || mc.player == null
                || !"TableB".equals(mc.player.getGameProfile().getName())) return;
        var choice = view.personal().flatMap(p -> p.decision()).orElse(null);
        if (choice == null || choice.automatic() || ClientColorCards.alreadySubmitted(view)) return;
        long now = Util.getMillis();
        if (!choice.token().equals(thinking)) {
            thinking = choice.token();
            actAt = now + 2_000;
        }
        if (now < actAt) return;
        ClientColorCards.prepare(choose(view.tableId(), choice)).ifPresent(request -> {
            actAt = now + 2_000;
            ColorCardsNetwork.sendAction(request);
            LOG.info("[WHEEL-PRACTICE] TableB {} decision={}", request.action(), request.decisionNumber());
        });
    }

    private static ColorCardsActionRequest choose(UUID table, Decision choice) {
        var token = choice.token();
        var actions = choice.actions();
        if (actions.contains(CHOOSE_COLOR)) {
            return ColorCardsActionRequest.chooseColor(table, token, choice.colorChoices().get(0));
        }
        for (var action : List.of(ACCEPT_LIGHTNING, ACCEPT_PENALTY, PASS_BONUS, PASS_EMPTY)) {
            if (actions.contains(action)) return ColorCardsActionRequest.simple(table, token, action);
        }
        // 尽量把回合还给 A。仅剩会打断练习的功能牌时，优先主动摸一张。
        for (var kind : List.of(CardKind.NUMBER, CardKind.CLEAR_COLOR, CardKind.WILD)) {
            for (var card : choice.playable()) {
                if (card.kind() == kind) return ColorCardsActionRequest.play(table, token, List.of(card.id()));
            }
        }
        if (actions.contains(DRAW)) return ColorCardsActionRequest.simple(table, token, DRAW);
        return ColorCardsActionRequest.play(table, token, List.of(choice.playable().get(0).id()));
    }
}
