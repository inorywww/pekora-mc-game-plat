package dev.gameplat.common.client.texasholdem;

import dev.gameplat.common.client.ui.UiText;
import dev.gameplat.common.game.texasholdem.network.HoldemAction;
import dev.gameplat.common.game.texasholdem.network.HoldemState;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;

import static dev.gameplat.common.client.texasholdem.HoldemHud.label;
import static dev.gameplat.common.client.texasholdem.HoldemHud.seat;
import static dev.gameplat.common.client.texasholdem.HoldemHud.text;
import static dev.gameplat.common.client.texasholdem.HoldemStyle.*;

/** 两处只读提示共享同一批动作。没有点击区域，也不参与图鉴的悬停计时。 */
final class HoldemFeedback {
    private static final int HISTORY_WIDTH = 120;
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
            var amounts = s.decision().orElseThrow().amounts();
            boolean blind = s.view().board().isEmpty() && (s.self() == s.view().smallBlind() && amounts.paid() == 10
                    || s.self() == s.view().bigBlind() && amounts.paid() == 20);
            limit = editor ? layout.editorTop() : layout.actionY() - (blind ? 37 : 24);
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
        int right = layout.width() - (int) place.x();
        if (!hideLog) {
            boolean side = layout.width() - right >= 90;
            history(g, font, s, feed, new HistoryBox(layout.width(), side ? historyWidth(layout.width() - right) : 90,
                    side ? 34 : end, layout.bottom()));
        }
        if (s.paused() || modal) return;
        int limit = Math.min(layout.bottom() - 6, Math.round(layout.height() * .69f));
        // 顶部已经完整解释退款，给桌面上一来一回的筹码留出视野。
        var tip = f.refundAmount() > 0 && f.elapsed() >= f.motion().refundStart()
                && f.elapsed() < f.motion().refundEnd() ? null : HoldemFeed.ending(s, f);
        if (tip != null) {
            int room = layout.width() - right >= 90 ? layout.width() - 18 : layout.width() - 214;
            int width = Math.min(room, font.width(tip) + 18);
            panel(g, (layout.width() - width) / 2, limit - 17, width, 18);
            label(g, font, tip, layout.width() / 2, limit - 12, width - 12, f.refundAmount() > 0 ? GOLD : CREAM);
            limit -= 17;
        }
        notices(g, font, s, feed, layout, end, limit);
    }

    private static int historyWidth(int space) { return Math.min(HISTORY_WIDTH, space - 12); }

    record HistoryBox(int screenWidth, int width, int top, int limit) {
        int room() { return limit - top - 4; }
        int header() { return room() >= 72 ? 26 : 4; }
        int row() { return Math.min(ROW_HEIGHT, (room() - header() - 4) / 4); }
        int left() { return screenWidth - width() - 8; }
    }

    static HistoryBox historyBox(HoldemLayout layout) {
        // 记录能完整放在金额栏右边时无需限高。否则两种回合都按展开后的上沿算四行。
        int width = historyWidth(layout.width() - layout.boardRight());
        int limit = layout.editorLeft() >= width + 16 ? layout.height() : layout.reservedEditorTop();
        return new HistoryBox(layout.width(), width, 34, limit);
    }

    private static void history(GuiGraphics g, Font font, HoldemState s, HoldemFeed feed, HistoryBox box) {
        if (feed.rows().isEmpty() || box.width() < 72 || box.room() < 32) return;
        int width = box.width(), x = box.left(), top = box.top();
        int header = box.header(), row = box.row();
        panel(g, x, top, width, header + row * feed.rows().size() + 4);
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
            int left = x + size + 10, right = x + width - 8;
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
