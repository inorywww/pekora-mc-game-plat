package dev.gameplat.common.client.texasholdem;

import dev.gameplat.common.game.texasholdem.network.HoldemState;
import dev.gameplat.engine.games.texasholdem.BestFive;
import dev.gameplat.engine.games.texasholdem.HoldemCard;
import net.minecraft.Util;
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
    private boolean open;
    private int button = -1;
    private long entered = -1;
    private int focus = -1;

    void clearHit() { button = -1; }
    boolean open() { return open; }

    void close() { open = false; entered = -1; focus = -1; }

    static boolean overButton(int left, double x, double y) {
        return left >= 0 && x >= left && x < left + 50
                && y >= HoldemLayout.TOOLBAR_Y && y < HoldemLayout.TOOLBAR_Y + 20;
    }

    boolean click(double x, double y) {
        if (!overButton(button, x, y)) return false;
        if (open) close();
        else open = true;
        return true;
    }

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

    // 高牌行中心在 228，底部还需留出高亮底色、边框与阴影。
    static final int LIST_HEIGHT = 246;
    static final int EXPANDED_HEIGHT = LIST_HEIGHT + 55;

    record Bounds(int x, int y, float scale, boolean compact) {
        static Bounds fit(HoldemLayout layout, boolean editing) {
            int free = layout.width() / 2 - (editing ? layout.editorSpan() / 2 : 127) - 10;
            float scale = Math.min(1f, Math.min(free / 112f, (layout.bottom() - 34) / (float) EXPANDED_HEIGHT));
            int left = layout.width() - 8 - Math.round(112 * scale);
            // 窄高窗口里九行列表会随高度放大，需要同时避让公共框的右侧阴影。
            if (free < 70 || left < layout.boardRight() + 2) return new Bounds(layout.width() - 102, 30, 1, true);
            return new Bounds(left, 32, scale, false);
        }
    }

    private int expansion(int index, boolean hovering, long now) {
        if (index < 0 || !hovering) entered = -1;
        else if (entered < 0 || focus != index) entered = now;
        focus = index;
        return entered < 0 ? 0 : (int) Math.min(55, Math.max(0, now - entered - 600) * 55 / 180);
    }

    void draw(GuiGraphics g, Font font, HoldemState s, HoldemLayout layout, int mx, int my, boolean editing) {
        if (s.self() < 0 || s.view().result().isPresent() || !s.view().showdown().isEmpty()) return;
        button = layout.width() - 80;
        ButtonStyle.SECONDARY.draw(g, font, text(open ? "peek.close" : "peek.open"), button,
                HoldemLayout.TOOLBAR_Y, 50, true, overButton(button, mx, my));
        if (!open) return;
        var own = s.view().ownCards();
        var best = evaluate(own, s.view().board(), HoldemFrame.of(s).visibleCards());
        var b = Bounds.fit(layout, editing);
        int index = best == null ? -1 : 8 - best.category().ordinal();
        if (b.compact()) {
            compact(g, font, layout, b, mx, my, best, own, index);
            return;
        }
        int row = 52 + 22 * index;
        double px = (mx - b.x()) / b.scale(), py = (my - b.y()) / b.scale();
        int extra = expansion(index, px >= 6 && px < 106 && py >= row - 10 && py < row + 10, Util.getMillis());
        g.pose().pushPose();
        g.pose().translate(b.x(), b.y(), 0);
        g.pose().scale(b.scale(), b.scale(), 1);
        panel(g, 0, 0, 112, LIST_HEIGHT + extra);
        label(g, font, text("peek.title"), 56, 14, 96, DIM);
        for (int i = 0; i < 9; i++) {
            int y = 52 + 22 * i + (i > index ? extra : 0);
            boolean current = i == index;
            if (current) g.fill(6, y - 10, 106, y + 10, 0xff23785f);
            label(g, font, Component.literal("0" + (i + 1)), 21, y - 4, 19, current ? GOLD : DIM);
            label(g, font, text("best." + name(TYPES[8 - i])), 66, y - 4, 62, current ? GOLD : CREAM);
        }
        if (extra > 0) {
            int y = row + 10;
            // GuiGraphics 的裁剪坐标不跟随 pose。
            g.enableScissor(b.x(), b.y() + Math.round(y * b.scale()), layout.width(),
                    b.y() + Math.round((y + extra) * b.scale()));
            details(g, font, best, own, y);
            g.disableScissor();
        }
        g.pose().popPose();
    }

    private void compact(GuiGraphics g, Font font, HoldemLayout layout, Bounds b, int mx, int my,
                         BestFive best, List<HoldemCard> own, int index) {
        g.fill(b.x(), b.y(), b.x() + 99, b.y() + 39, INK);
        boolean hover = false;
        for (int i = 0; i < 9; i++) {
            int x = b.x() + i % 3 * 33, y = b.y() + i / 3 * 13;
            if (i == index) {
                g.fill(x, y, x + 33, y + 13, JADE);
                hover = mx >= x && mx < x + 33 && my >= y && my < y + 13;
            }
            label(g, font, text("best." + name(TYPES[8 - i])), x + 16, y + 2, 31, i == index ? GOLD : CREAM);
        }
        if (expansion(index, hover, Util.getMillis()) > 0) {
            g.pose().pushPose();
            g.pose().translate(layout.width() - 104, layout.handY(), 0);
            g.pose().scale(.85f, .85f, 1);
            details(g, font, best, own, 0);
            g.pose().popPose();
        }
    }

    private static void details(GuiGraphics g, Font font, BestFive best, List<HoldemCard> own, int y) {
        g.fill(6, y, 106, y + 55, INK);
        var used = new ArrayList<String>();
        for (int i = 0; i < 5; i++) {
            var c = best.cards().get(i);
            int x = 9 + i * 19;
            card(g, c, x, y + 3, 17);
            if (own.contains(c)) {
                g.fill(x, y + 29, x + 17, y + 30, GOLD);
                used.add(c.id().split("_")[1].toUpperCase(Locale.ROOT));
            }
        }
        String key = name(best.category());
        if (key.equals("straight_flush")) key = "run_flush";
        else if (key.equals("straight") && best.cards().get(4).rank() == HoldemCard.Rank.ACE) key = "wheel";
        label(g, font, text("peek." + key), 56, y + 32, 94, CREAM);
        var description = used.isEmpty() ? text("peek.board") : text("peek.used", String.join(" / ", used));
        label(g, font, description, 56, y + 43, 94, GOLD);
    }
}
