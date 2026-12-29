package dev.gameplat.common.client.texasholdem;

import dev.gameplat.common.game.texasholdem.network.HoldemState;
import dev.gameplat.engine.games.texasholdem.BestFive;
import dev.gameplat.engine.games.texasholdem.HoldemCard;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import static dev.gameplat.common.client.texasholdem.HoldemHud.*;
import static dev.gameplat.common.client.texasholdem.HoldemStyle.*;

/** 仅用已经翻开的公共牌和本人的牌。翻牌尚未出齐时不提前揭示牌型。 */
final class HoldemGuide {
    private static final BestFive.Category[] TYPES = BestFive.Category.values();
    private static final int WIDTH = 120, GRID = 66, FULL = 108;

    private HoldemGuide() {}

    static BestFive evaluate(List<HoldemCard> own, List<HoldemCard> board, int visible) {
        if (own.size() != 2 || visible < 3) return null;
        var cards = new ArrayList<>(board.subList(0, visible));
        cards.addAll(own);
        return BestFive.evaluateVisible(cards);
    }

    static String name(BestFive.Category type) { return type.name().toLowerCase(Locale.ROOT); }

    static String feature(List<HoldemCard> cards) {
        if (cards.get(0).rank() == cards.get(1).rank()) return "pair";
        return cards.get(0).suit() == cards.get(1).suit() ? "suited" : "offsuit";
    }

    static Component summary(List<HoldemCard> own, BestFive best) {
        return best == null ? text("peek." + feature(own)) : text("best." + name(best.category()));
    }

    static boolean visible(HoldemState s, boolean inspecting, boolean looking) {
        return !looking && s.self() >= 0 && !s.paused() && !s.managementDialog()
                && (inspecting || s.decision().isPresent()) && s.view().result().isEmpty()
                && s.view().showdown().isEmpty() && s.view().score().isEmpty();
    }

    record Bounds(int x, int y, float scale) {
        // 按五张牌预留空间，避免首次翻牌时九宫格跟着移动。默认机位右侧筹码约从屏高 40% 开始。
        static Bounds fit(HoldemLayout layout) {
            int w = layout.width(), h = layout.height();
            int right = w - 8, y = 32;
            int space = Math.min(right - layout.boardRight() - 4, right - w / 2 - 134);
            // 最窄窗口把整个框放在齿轮左侧和金额栏上方。
            if (space < 68) {
                right = w - 34;
                y = 6;
                space = Math.min(right - layout.boardRight() - 4, 66);
            }
            float scale = Math.min(1f, Math.min(space / (float) WIDTH, (h * .4f - y - 3) / FULL));
            return new Bounds(right - Math.round(WIDTH * scale), y, scale);
        }

        int bottom(boolean detail) { return y + Math.round((detail ? FULL : GRID) * scale) + 2; }
    }

    static void draw(GuiGraphics g, Font font, HoldemState s, HoldemLayout layout) {
        var own = s.view().ownCards();
        var best = evaluate(own, s.view().board(), HoldemFrame.of(s).visibleCards());
        var box = Bounds.fit(layout);
        g.pose().pushPose();
        g.pose().translate(box.x(), box.y(), 0);
        g.pose().scale(box.scale(), box.scale(), 1);
        panel(g, 0, 0, WIDTH, best == null ? GRID : FULL);
        g.drawString(font, text("peek.title"), 9, 7, CREAM);
        label(g, font, text("peek.strong"), 80, 7, 20, DIM);
        label(g, font, text("peek.weak"), 106, 7, 17, DIM);
        g.fill(87, 11, 99, 12, TRIM);
        for (int j = 1; j <= 2; j++) {
            g.fill(98 - j, 11 - j, 99 - j, 12 - j, TRIM);
            g.fill(98 - j, 11 + j, 99 - j, 12 + j, TRIM);
        }
        g.fill(8, 17, 112, 18, LINE);
        for (int i = 0; i < TYPES.length; i++) {
            var type = TYPES[TYPES.length - 1 - i];
            boolean current = best != null && type == best.category();
            int x = 6 + i % 3 * 36, y = 19 + i / 3 * 14;
            if (current) {
                g.fill(x, y, x + 36, y + 14, 0xff23785f);
                g.renderOutline(x, y, 36, 14, GOLD);
            }
            label(g, font, text("best." + name(type)), x + 18, y + 3, 32, current ? GOLD : CREAM);
        }
        if (best != null) details(g, font, best, own);
        g.pose().popPose();
    }

    private static void details(GuiGraphics g, Font font, BestFive best, List<HoldemCard> own) {
        g.fill(6, 62, 114, 103, INK);
        var used = new ArrayList<String>();
        for (int i = 0; i < 5; i++) {
            var c = best.cards().get(i);
            int x = 10 + i * 21;
            card(g, c, x, 64, 17);
            if (own.contains(c)) {
                g.fill(x, 90, x + 17, 92, GOLD);
                used.add(c.id().split("_")[1].toUpperCase(Locale.ROOT));
            }
        }
        String key = name(best.category());
        if (key.equals("straight_flush")) key = "run_flush";
        else if (key.equals("straight") && best.cards().get(4).rank() == HoldemCard.Rank.ACE) key = "wheel";
        var description = used.isEmpty() ? text("peek.board") : text("peek.used", String.join(" / ", used));
        var rule = text("peek." + key);
        int divider = 9 + Math.round(102f * font.width(rule) / Math.max(1, font.width(rule) + font.width(description)));
        label(g, font, rule, (divider + 6) / 2, 94, divider - 11, CREAM);
        g.fill(divider - 1, 97, divider + 1, 99, TRIM);
        label(g, font, description, (divider + 114) / 2, 94, 109 - divider, GOLD);
    }
}
