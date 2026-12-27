package dev.gameplat.common.client.colorcards.screen;

import dev.gameplat.common.client.ui.UiFrame;
import dev.gameplat.common.game.colorcards.view.ColorCardsSnapshot;
import dev.gameplat.engine.games.colorcards.card.CardKind;
import dev.gameplat.engine.games.colorcards.view.ColorCardsView.Action;
import dev.gameplat.engine.games.colorcards.view.ColorCardsView.Token;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;

import java.util.Objects;
import java.util.UUID;

/** 只管理当前操作的短提示，倒计时到零不在客户端代替服务端出牌。 */
final class ActionFeedback {
    private UUID table;
    private Token token;
    private String invalid;
    private long flashUntil;
    private long expiredAt = -1;

    void sync(ColorCardsSnapshot view) {
        var next = view.personal().flatMap(p -> p.decision()).map(d -> d.token()).orElse(null);
        if (!view.tableId().equals(table) || !Objects.equals(next, token) || view.table().filter(t -> t.paused()).isPresent()) {
            table = view.tableId();
            token = next;
            invalid = null;
            expiredAt = -1;
        }
    }

    void invalid(String id, long now) {
        invalid = id;
        flashUntil = now + 150;
    }

    boolean flashing(String id, long now) {
        return token != null && id.equals(invalid) && now < flashUntil;
    }

    float shake(String id, long now) {
        if (!flashing(id, now)) return 0;
        float t = 1 - (flashUntil - now) / 150f;
        return (float) Math.sin(4 * Math.PI * t) * 3 * (1 - .5f * t);
    }

    boolean timeout(boolean expired, long now) {
        if (!expired || token == null) {
            expiredAt = -1;
            return false;
        }
        if (expiredAt < 0) expiredAt = now;
        return now - expiredAt < 1500;
    }

    static String reason(ColorCardsSnapshot view, CardKind kind, boolean selected, boolean automatic) {
        var action = view.personal().flatMap(p -> p.decision()).orElseThrow();
        var table = view.table().orElseThrow();
        if (automatic) return "auto_card";
        if (action.actions().contains(Action.ACCEPT_LIGHTNING)) return "shield_only";
        if (action.actions().contains(Action.ACCEPT_PENALTY)) {
            if (kind == CardKind.SKIP || kind == CardKind.REVERSE) return "match_defense";
            return "defense_only";
        }
        if (kind == CardKind.LIGHTNING && table.lightningPower() > 0) return "bolt_active";
        return selected ? "bad_append" : "hint_first_mismatch";
    }

    // 窄屏选色盘可能占用顶部中央，状态条移到盘下，保持扇区可见。
    static int statusY(HandPanel.Sample sample) {
        if (ColorWheel.decision(sample.snapshot()).isEmpty()) return 24;
        var wheel = sample.frame().layout().pages().area().wheel();
        return wheel.y() - wheel.radius() < 42 ? wheel.y() + wheel.radius() + 10 : 24;
    }

    static void waiting(GuiGraphics g, int y, long now) {
        int x = g.guiWidth() / 2;
        UiFrame.COCOA.draw(g, x - 11, y - 5, 22, 22);
        for (int i = 0; i < 8; i++) {
            double angle = i * Math.PI / 4;
            int dx = x + (int) Math.round(6 * Math.cos(angle));
            int dy = y + 6 + (int) Math.round(6 * Math.sin(angle));
            int alpha = 255 - 26 * (int) ((now / 100 - i) & 7);
            g.fill(dx - 1, dy - 1, dx + 1, dy + 1, (alpha << 24) | 0xFFDF8A);
        }
    }

    static void notice(GuiGraphics g, Font font, int y, String key) {
        var text = Component.translatable("gui.pekora_game_plat.color_cards." + key);
        int half = font.width(text) / 2 + 4;
        int x = Math.min(g.guiWidth() - half - 3, Math.max(g.guiWidth() / 2, 106 + half));
        UiFrame.COCOA.draw(g, x - half - 2, y - 5, half * 2 + 4, font.lineHeight + 10);
        g.drawCenteredString(font, text, x, y, ScreenStyle.TEXT_WARN);
    }
}
