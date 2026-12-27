package dev.gameplat.common.client.colorcards.screen;

import dev.gameplat.common.client.colorcards.audio.CardAudio;
import dev.gameplat.common.client.colorcards.audio.CardCue;
import dev.gameplat.common.client.colorcards.hand.HandArea.Wheel;
import dev.gameplat.common.game.colorcards.view.ColorCardsSnapshot;
import dev.gameplat.engine.games.colorcards.card.CardColor;
import dev.gameplat.engine.games.colorcards.view.ColorCardsView.Token;
import net.minecraft.client.gui.GuiGraphics;

import java.util.List;
import java.util.UUID;

/** 只跟随本人选色令牌。点击后的短暂收尾不接管输入，也不决定桌面牌色。 */
final class CloverMotion {
    private UUID table;
    private Token token;
    private long start;
    private CardColor hovered;
    private CardColor picked;

    void pick(UUID tableId, Token choice, CardColor color, long now) {
        table = tableId;
        token = choice;
        hovered = null;
        picked = color;
        start = now;
    }

    void draw(GuiGraphics g, Wheel wheel, ColorCardsSnapshot state, boolean submitted,
              int x, int y, boolean enabled, long now) {
        var choice = ColorWheel.decision(state);
        if (choice.isPresent()) {
            var current = choice.get();
            if (!state.tableId().equals(table) || !current.token().equals(token) || (picked != null && !submitted)) {
                pick(state.tableId(), current.token(), null, now);
            }
            if (picked == null) {
                var petal = enabled && !submitted ? ColorWheel.choice(wheel, current, x, y).orElse(null) : null;
                if (petal != null && petal != hovered) CardAudio.gesture(CardCue.PETAL);
                hovered = petal;
                ColorWheel.draw(g, wheel, current.colorChoices(), x, y, enabled && !submitted,
                        Math.min(1, (now - start) / 155f), null);
                return;
            }
        } else if (picked == null || !state.tableId().equals(table) || !state.roundId().equals(token.roundId())
                || state.table().orElseThrow().paused() || state.personal().orElseThrow().seat() != token.seat()
                || state.personal().get().decision().isPresent()) {
            token = null;
            picked = null;
            return;
        }
        float t = (now - start) / 155f;
        if (t < 1) ColorWheel.draw(g, wheel, List.of(), x, y, false, t, picked);
    }

    static float scale(float t, boolean picked) {
        return picked ? 1 + .18f * t : 1 - .28f * (1 - t) * (1 - t) + .085f * (float) Math.sin(t * Math.PI);
    }
}
