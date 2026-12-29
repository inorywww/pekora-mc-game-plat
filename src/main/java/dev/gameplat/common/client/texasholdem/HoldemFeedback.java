package dev.gameplat.common.client.texasholdem;

import dev.gameplat.common.client.ui.UiText;
import dev.gameplat.common.game.texasholdem.network.HoldemAction;
import dev.gameplat.common.game.texasholdem.network.HoldemState;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;

import static dev.gameplat.common.client.texasholdem.HoldemFeed.HISTORY_ROWS;
import static dev.gameplat.common.client.texasholdem.HoldemHud.label;
import static dev.gameplat.common.client.texasholdem.HoldemHud.seat;
import static dev.gameplat.common.client.texasholdem.HoldemHud.text;
import static dev.gameplat.common.client.texasholdem.HoldemStyle.*;

/** 两处只读提示共享同一批动作。没有点击区域，也不参与图鉴的悬停计时。 */
final class HoldemFeedback {
    private static final int HISTORY_WIDTH = 120;
    private static final int HISTORY_HEADER = 26;
    private static final int ROW_HEIGHT = 19;
    private static final int NOTICE_HEIGHT = 24;
    private static final int GAP = 4;
    private static final int BLUE = 0xFF9AD9EC;
    private static final int ORANGE = 0xFFFFA56D;

    private HoldemFeedback() {}

    static void playing(GuiGraphics g, Font font, HoldemState s, HoldemFrame f, HoldemLayout layout,
                        int boardEnd, int handTop, boolean editor, boolean hideLog,
                        boolean modal) {
        var feed = HoldemFeed.at(f);
        boolean deciding = layout.expanded() && s.decision().isPresent();
        int limit = handTop;
        if (deciding) {
            limit = editor ? layout.editorTop()
                    : layout.actionY() - HoldemHelp.actionHeight(s.view(), s.decision().orElseThrow());
        }
        if (!hideLog) history(g, font, s, feed, historyBox(layout));
        if (!modal && !s.paused()) {
            // 提前留出悬停解释和座前金额的位置，移入按钮时通知不会突然跳高。
            if (deciding && (!editor || HoldemHelp.shortcutAbove(layout, s.view().board().isEmpty()))) limit -= 25;
            notices(g, font, s, feed, layout, boardEnd, limit);
        }
    }

    /** 在亮牌框展开到结算表之前仍可看本手最后一次行动。多池分配开始后把空间还给原结算。 */
    static void ending(GuiGraphics g, Font font, HoldemState s, HoldemFrame f, HoldemLayout layout,
                       boolean hideLog, boolean modal) {
        if (s.view().result().isPresent() && (f.pool() >= 0 && s.view().result().get().pools().size() > 1
                || f.panelProgress(s) > 0 || s.view().score().isPresent())) return;
        var feed = HoldemFeed.at(f);
        var place = HoldemSettlement.place(layout);
        int end = (int) Math.ceil(place.y() + HoldemAwards.HEIGHT * place.scale()) + 5;
        var box = historyBox(layout);
        if (!hideLog) history(g, font, s, feed, box);
        if (s.paused() || modal) return;
        int limit = Math.min(layout.bottom() - 6, Math.round(layout.height() * .69f));
        // 顶部已经完整解释退款，给桌面上一来一回的筹码留出视野。
        var tip = f.refunding() ? null : HoldemFeed.ending(s, f);
        if (tip != null) {
            int room = hideLog || limit + 4 < box.top() ? layout.width() - 18
                    : 2 * box.left() - layout.width() - 8;
            int width = Math.min(room, font.width(tip) + 18);
            panel(g, (layout.width() - width) / 2, limit - 17, width, 18);
            label(g, font, tip, layout.width() / 2, limit - 12, width - 12, f.refundAmount() > 0 ? GOLD : CREAM);
            limit -= 17;
        }
        notices(g, font, s, feed, layout, end, limit);
    }

    record HistoryBox(int left, int top, int width, int header, int row) {
        boolean visible(int rows) { return rows > 0 && width >= 60; }
        int height(int rows) { return header + row * rows + 4; }
    }

    static HistoryBox historyBox(HoldemLayout layout) {
        int w = layout.width(), h = layout.height();
        // 给最宽的居中提示（264）、阴影和右边距留位。极窄窗口在余额条下方贴着快捷栏右侧排四行。
        int side = w - (w / 2 + 132 + 6) - 8;
        if (side < 72) {
            int width = Math.min(w - layout.boardRight() - 10, w - (w / 2 + 94) - 6);
            int height = 4 + 10 * HISTORY_ROWS + 4;
            return new HistoryBox(w - width - 6, h - height - 6, width, 4, 10);
        }
        // 按四行固定左上角。邻座牌背下沿约在屏高 2/3，矮窗只收行距。
        int width = Math.min(HISTORY_WIDTH, Math.min(w - layout.boardRight() - 12, side));
        int room = h - 8 - (h * 2 / 3 + 4) - HISTORY_HEADER - 4;
        int row = Math.max(11, Math.min(ROW_HEIGHT, room / HISTORY_ROWS));
        int top = h - 8 - (HISTORY_HEADER + row * HISTORY_ROWS + 4);
        return new HistoryBox(w - width - 8, top, width, HISTORY_HEADER, row);
    }

    private static void history(GuiGraphics g, Font font, HoldemState s, HoldemFeed feed, HistoryBox box) {
        if (!box.visible(feed.rows().size())) return;
        int width = box.width(), x = box.left(), top = box.top();
        int header = box.header(), row = box.row();
        panel(g, x, top, width, box.height(feed.rows().size()));
        if (header > 4) {
            g.drawString(font, text("feed.history"), x + 10, top + 10, CREAM);
            g.fill(x + 9, top + 22, x + width - 9, top + 23, LINE);
        }
        int y = top + header;
        for (int i = 0; i < feed.rows().size(); i++) {
            var e = feed.rows().get(i);
            boolean newest = i == feed.rows().size() - 1;
            if (newest) g.fill(x + 5, y, x + width - 5, y + row, 0xFF1F634F);
            int size = Math.min(row - 2, 12);
            int cy = y + row / 2;
            boolean system = e.seat() < 0;
            if (system) {
                g.fill(x + 7, cy - size / 2 + 1, x + 7 + size / 2, cy + size / 2, TRIM);
                g.fill(x + 9, cy - size / 2, x + 10 + size / 2, cy + size / 2 - 1, CREAM);
                g.fill(x + 9 + size / 4, cy - 2, x + 11 + size / 4, cy, 0xFFBB362A);
            } else HoldemRing.portrait(g, font, s, seat(s.view(), e.seat()), x + 7 + size / 2, cy, size);
            var name = HoldemFeed.who(s, e.seat());
            var action = HoldemFeed.action(e);
            int left = x + size + (width < 72 ? 8 : 10), right = x + width - (width < 72 ? 5 : 8);
            int roomForText = right - left - 3;
            // 亮牌框较宽时给短名字留足六个拉丁字符，避免两名玩家都只剩同一个前缀。
            int reserved = Math.min(31, roomForText / 2);
            int actionSpan = Math.min(font.width(action), roomForText - Math.min(reserved, font.width(name)));
            int nameSpan = roomForText - actionSpan;
            int color = system ? BLUE : e.seat() == s.self() ? MINT : CREAM;
            int accent = e.allIn() ? ORANGE : newest ? GOLD : system ? BLUE : CREAM;
            float scale = Math.min(1, (row - 1) / 9f);
            if (!system && e.seat() != s.self() && font.width(name) > nameSpan * 1.22f) {
                name = Component.literal(UiText.fit(font, name.getString(), nameSpan));
            }
            int nameWidth = Math.min(nameSpan, font.width(name));
            label(g, font, name, left + nameWidth / 2, cy - 4, nameWidth, color, scale);
            label(g, font, action, right - actionSpan / 2, cy - 4, actionSpan, accent, scale);
            y += row;
        }
    }

    record Place(int center, int bottom, float scale) {}

    static Place place(HoldemLayout layout, int above, int below) {
        int bottom = Math.min(Math.round(layout.height() * .68f), below - 7);
        int width = layout.width();
        // 只有最矮窗口的金额栏会用尽中间空白。这时移到底牌左侧，仍不遮牌、按钮或计时。
        if (bottom - above < 34) {
            int space = width / 2 - layout.cardWidth(layout.expanded()) - 10;
            float scale = Math.min(.83f, Math.min(space / 165f, layout.cardWidth(layout.expanded()) * 1.5f / 56));
            return new Place(space / 2 + 3, layout.bottom() - 10, scale);
        }
        float scale = Math.min(1, Math.min((width - 212) / 165f, (bottom - above - 2) / 52f));
        return new Place(width / 2, bottom, scale);
    }

    private static void notices(GuiGraphics g, Font font, HoldemState s, HoldemFeed feed,
                                HoldemLayout layout, int above, int below) {
        var latest = feed.notice(0);
        if (latest == null) return;
        var previous = feed.notice(1);
        float rise = feed.rise(latest);
        var pos = place(layout, above, below);
        int shift = Math.round((NOTICE_HEIGHT + GAP) * rise);
        var stack = g.pose();
        stack.pushPose();
        stack.translate(pos.center(), pos.bottom(), 0);
        stack.scale(pos.scale(), pos.scale(), 1);
        boolean old = previous != null && feed.opacity(previous) > 0;
        if (old) layer(g, feed.opacity(previous), -shift, () -> notice(g, font, s, previous, false));
        // 旧条离开后露出新条，避免刚开始上移时两排文字叠印。
        boolean clip = old && rise < 1;
        if (clip) g.enableScissor(0, pos.bottom() - Math.round((shift - 2) * pos.scale()), layout.width(), layout.height());
        layer(g, feed.opacity(latest), 4 * (1 - rise), () -> notice(g, font, s, latest, true));
        if (clip) g.disableScissor();
        stack.popPose();
    }

    private static void notice(GuiGraphics g, Font font, HoldemState s, HoldemAction e, boolean latest) {
        var action = HoldemFeed.action(e);
        int actionWidth = Math.min(77, font.width(action));
        String name = UiText.fit(font, HoldemFeed.who(s, e.seat()).getString(), Math.min(54, 116 - actionWidth));
        int nameWidth = font.width(name);
        int width = actionWidth + nameWidth + 43;
        int x = -width / 2, y = -NOTICE_HEIGHT;
        int edge = latest ? e.allIn() ? ORANGE : GOLD : 0xFFA98F66;
        g.fill(x + 2, y + 2, x + width + 2, 2, 0x6608110D);
        g.fill(x + 2, y, x + width - 2, 0, 0xFF40291F);
        g.fill(x, y + 2, x + width, -2, 0xFF40291F);
        g.renderOutline(x + 1, y + 1, width - 2, NOTICE_HEIGHT - 2, edge);
        g.fill(x + 2, y + 2, x + width - 2, -2, latest ? 0xFF103D32 : 0xFF162F28);
        g.renderOutline(x + 5, -20, 16, 16, TRIM);
        HoldemRing.portrait(g, font, s, seat(s.view(), e.seat()), x + 13, -12, 14);
        g.drawString(font, name, x + 25, -16, e.seat() == s.self() ? MINT : CREAM);
        int divider = x + 30 + nameWidth;
        g.fill(divider, -17, divider + 1, -7, TRIM);
        label(g, font, action, divider + 6 + actionWidth / 2, -16, actionWidth, latest ? edge : 0xFFE8D4B2);
    }
}
