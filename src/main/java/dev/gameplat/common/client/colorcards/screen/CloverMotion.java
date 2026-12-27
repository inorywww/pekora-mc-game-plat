package dev.gameplat.common.client.colorcards.screen;

import dev.gameplat.common.client.colorcards.audio.CardAudio;
import dev.gameplat.common.client.colorcards.audio.CardCue;
import dev.gameplat.common.client.colorcards.hand.HandArea.Wheel;
import dev.gameplat.common.game.colorcards.view.ColorCardsSnapshot;
import dev.gameplat.engine.games.colorcards.card.CardColor;
import dev.gameplat.engine.games.colorcards.view.ColorCardsView.Token;
import net.minecraft.client.gui.GuiGraphics;

import javax.annotation.Nullable;
import java.util.List;

import static dev.gameplat.engine.games.colorcards.card.CardColor.NONE;

/** 只记录本人这一轮选色。收到确认时操作界面可能已关闭，等待层只续播收尾。 */
final class CloverMotion {
    private static final int RELEASE_MS = 250;
    private Token token;
    private long start;
    private long hoverStart;
    private CardColor hovered = NONE;
    private CardColor picked = NONE;

    void sync(@Nullable ColorCardsSnapshot view, boolean sameSeat) {
        if (token == null) return;
        if (sameSeat && view != null && view.table().filter(t -> !t.paused()).isPresent()) {
            if (ColorWheel.decision(view).filter(d -> d.token().equals(token)).isPresent()) return;
            if (picked != NONE && view.personal().filter(p -> p.decision().isEmpty()).isPresent()
                    && view.table().orElseThrow().colors().current() == picked) return;
        }
        token = null;
        hovered = picked = NONE;
    }

    void pick(Token choice, CardColor color, long now) {
        token = choice;
        hovered = NONE;
        picked = color;
        start = now;
    }

    void draw(GuiGraphics g, Wheel wheel, ColorCardsSnapshot state, boolean submitted,
              int x, int y, boolean enabled, long now) {
        var decision = ColorWheel.decision(state).orElse(null);
        if (decision == null || submitted) {
            drawRelease(g, wheel, now);
            return;
        }
        var petal = enabled ? ColorWheel.choice(wheel, decision, x, y).orElse(NONE) : NONE;
        if (hover(decision.token(), petal, now)) CardAudio.gesture(CardCue.PETAL);
        ColorWheel.draw(g, wheel, enabled ? decision.colorChoices() : List.of(), hovered, NONE,
                now - start, now - hoverStart);
    }

    boolean hover(Token choice, CardColor petal, long now) {
        // 同一令牌被服务端驳回时可重新选择，不能继续画上次提交的颜色。
        if (!choice.equals(token) || picked != NONE) {
            pick(choice, NONE, now);
        }
        if (petal == hovered) return false;
        hovered = petal;
        hoverStart = now;
        return petal != NONE;
    }

    void drawRelease(GuiGraphics g, Wheel wheel, long now) {
        var color = release(now);
        if (color != NONE) ColorWheel.draw(g, wheel, List.of(), NONE, color, now - start, 0);
    }

    CardColor release(long now) {
        return now >= start && now - start < RELEASE_MS ? picked : NONE;
    }

    /** 展开沿顺时针错开，未展开的扇区同样允许立即点击。 */
    static float bloom(long elapsed, int index) {
        float t = Math.min(1, Math.max(0, elapsed - 45L * index) / 155f);
        return 1 - .48f * (1 - t) * (1 - t) + .13f * (float) Math.sin(t * Math.PI);
    }

    static float releaseProgress(long elapsed) {
        return Math.min(1, Math.max(0, elapsed) / (float) RELEASE_MS);
    }
}
