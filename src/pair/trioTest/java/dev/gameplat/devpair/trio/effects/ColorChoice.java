package dev.gameplat.devpair.trio.effects;

import dev.gameplat.common.client.ClientColorCards;
import dev.gameplat.common.client.colorcards.hand.HandArea;
import dev.gameplat.common.client.colorcards.screen.ColorCardsScreen;
import dev.gameplat.common.game.colorcards.view.ColorCardsSnapshot;
import dev.gameplat.engine.games.colorcards.view.ColorCardsView.Action;
import net.minecraft.Util;
import net.minecraftforge.client.event.ScreenEvent;

import static dev.gameplat.engine.games.colorcards.card.CardColor.*;

/** 专用 A 端调用真实四叶草命中，预览坐标不发往另外两端。 */
public final class ColorChoice {
    private long started;
    private boolean submitted;

    public boolean render(ScreenEvent.Render.Pre event, ColorCardsScreen screen, ColorCardsSnapshot view, EffectCase example) {
        var me = view.personal().orElseThrow();
        if (me.decision().filter(d -> d.actions().contains(Action.CHOOSE_COLOR)).isEmpty()) return false;
        if (!example.choice()) throw new IllegalStateException("Unexpected color wheel");
        long now = Util.getMillis();
        if (started == 0) started = now;
        long elapsed = now - started;
        // 换色先试黄再点蓝。超时始终悬停蓝色，只有服务器按余牌选出的绿色才应公开。
        var color = example == EffectCase.TIMEOUT ? BLUE
                : example == EffectCase.CHANGE && elapsed < 450 ? YELLOW : example.color;
        var wheel = HandArea.fit(screen.width, screen.height, me.hand().size()).wheel();
        int offset = wheel.radius() / 2;
        int x = wheel.x() + (color == RED || color == BLUE ? -offset : offset);
        int y = wheel.y() + (color == RED || color == YELLOW ? -offset : offset);
        // 模拟从出牌按钮移入四叶草，避免把试选合并进按键后的 95 ms 保护期。
        if (elapsed < 180) x = y = -1;
        event.setCanceled(true);
        screen.mouseMoved(x, y);
        screen.renderWithTooltip(event.getGuiGraphics(), x, y, event.getPartialTick());
        if (!submitted && elapsed >= 1050 && example != EffectCase.TIMEOUT) {
            screen.mouseClicked(x, y, 0);
            screen.mouseReleased(x, y, 0);
            if (!ClientColorCards.alreadySubmitted(view)) throw new IllegalStateException("Missed color " + color);
            submitted = true;
        }
        return true;
    }

    public void verify(EffectCase example) {
        if (example.choice() != (started != 0) || submitted != (example.choice() && example != EffectCase.TIMEOUT)) {
            throw new IllegalStateException("Unexpected choice or timeout " + example);
        }
    }
}
