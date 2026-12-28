package dev.gameplat.common.client.texasholdem;

import dev.gameplat.common.client.PlayerPortrait;
import dev.gameplat.common.client.ring.RingFlow;
import dev.gameplat.common.client.ring.RingLayout;
import dev.gameplat.common.client.ring.RingTimer;
import dev.gameplat.common.client.ring.RingTrack;
import dev.gameplat.common.client.ui.UiText;
import dev.gameplat.common.game.texasholdem.network.HoldemState;
import dev.gameplat.engine.games.texasholdem.HoldemView;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.List;

import static dev.gameplat.common.client.texasholdem.HoldemHud.*;

final class HoldemRing {
    private static final RingFlow FLOW = new RingFlow();
    private static final int FACE = 14;

    private HoldemRing() {}

    static RingLayout layout(HoldemView view, int self, int width, int limit) {
        var rows = view.seats();
        int count = rows.size(), start = rows.indexOf(seat(view, self));
        // 头像上下各留 13 像素给外沿时钟，再各留 12 像素给角色和余额。
        int radius = count == 2 || count == 4 ? 52 : count <= 6 ? 60 : 74;
        int mid = radius + 28;
        var slots = new ArrayList<RingLayout.Slot>();
        // 服务端按实际椅号顺时针排列，席位 ID 不一定连续。
        for (int i = 0; i < count; i++) {
            double angle = 2 * Math.PI * i / count;
            slots.add(new RingLayout.Slot(rows.get((start + i) % count).seatId(),
                    mid - (int) Math.round(Math.sin(angle) * radius),
                    mid + (int) Math.round(Math.cos(angle) * radius), i == 0));
        }
        float scale = Math.min(1, Math.min(width * .35f, limit) / (2 * mid));
        return new RingLayout(mid, radius, FACE, slots, scale);
    }

    static String role(HoldemView view, int seat) {
        if (seat == view.dealer()) return seat == view.smallBlind() ? "dealer_small" : "dealer";
        if (seat == view.smallBlind()) return "small_blind";
        return seat == view.bigBlind() ? "big_blind" : "";
    }

    static boolean allIn(HoldemView.Seat row, int balance) {
        return balance == 0 && !row.folded();
    }

    static int hovered(RingLayout ring, int x, int y) {
        for (var slot : ring.slots()) {
            if (Math.abs(ring.local(x) - slot.x()) <= 10 && Math.abs(ring.local(y) - slot.y()) <= 10) {
                return slot.seat();
            }
        }
        return -1;
    }

    static void draw(GuiGraphics g, Font font, HoldemState s, RingLayout ring, HoldemFrame frame,
                     HoldemFelt.Chips chips, int x, int y) {
        ring.draw(g, () -> {
            var step = FLOW.sample(s.roundId(), true, s.paused(), Util.getMillis());
            RingTrack.draw(g, ring, step.arrows(), true);
            int mid = ring.center();
            panel(g, mid - 28, mid - 16, 56, 32);
            label(g, font, text("players", ring.slots().size()), mid, mid - 10, 46, GOLD);
            label(g, font, text("self_chair", seat(s.view(), s.self()).chairIndex() + 1), mid, mid + 1, 46, MINT);
            for (var slot : ring.slots()) face(g, font, s, ring, slot, frame, chips);
        });
        int focus = hovered(ring, x, y);
        if (focus < 0) return;
        var row = seat(s.view(), focus);
        String role = role(s.view(), focus);
        var name = UiText.fit(font, s.names().get(focus), g.guiWidth() / 2);
        g.renderComponentTooltip(font, List.of(
                Component.literal(name + "  ").append(role.isEmpty() ? Component.empty() : text(role)),
                text("stack_paid", balance(row, chips, frame), row.paidThisRound()),
                text("invested", s.view().result().map(r -> r.changes().get(focus).invested()).orElse(row.invested()))),
                x, y);
    }

    private static void face(GuiGraphics g, Font font, HoldemState s, RingLayout ring, RingLayout.Slot slot,
                             HoldemFrame frame, HoldemFelt.Chips chips) {
        var row = seat(s.view(), slot.seat());
        boolean actor = slot.seat() == s.actor();
        boolean won = HoldemAwards.winner(s.view(), frame.pool(), slot.seat());
        int x = slot.x(), y = slot.y();
        int border = won ? GOLD : slot.local() ? MINT : TRIM;
        g.fill(x - 10, y - 10, x + 10, y + 10, INK);
        g.renderOutline(x - 9, y - 9, 18, 18, border);
        var connection = Minecraft.getInstance().getConnection();
        var info = connection == null ? null : connection.getPlayerInfo(s.names().get(slot.seat()));
        String number = Integer.toString(row.chairIndex() + 1);
        if (info == null) g.drawCenteredString(font, number, x, y - 4, UiText.CREAM);
        else PlayerPortrait.draw(g, info.getProfile().getId(), x - FACE / 2, y - FACE / 2, FACE);
        if (row.folded()) g.fill(x - 9, y - 9, x + 9, y + 9, 0xAD071414);
        if (actor) {
            RingTrack.highlight(g, x, y, FACE);
            RingTimer.drawOuter(g, ring, slot, fraction(frame.remainingMillis()), frame.remainingMillis());
        }
        String role = role(s.view(), slot.seat());
        var chair = Component.literal(number);
        if (!role.isEmpty()) chair.append(" ").append(text(role));
        tag(g, font, x, y - 25, chair, row.folded() ? DIM : role.isEmpty() ? UiText.CREAM : GOLD,
                actor ? JADE : INK, ring.slots().size() == 2 ? 78 : 42);
        int balance = balance(row, chips, frame);
        var amount = allIn(row, balance) ? text("shoved", balance) : Component.literal(Integer.toString(balance));
        tag(g, font, x, y + 13, amount, won ? GOLD : row.folded() ? DIM : UiText.CREAM, won ? JADE : INK, 42);
    }

    private static void tag(GuiGraphics g, Font font, int x, int y, Component message, int color, int bg, int span) {
        int half = Math.min((font.width(message) + 7) / 2, span / 2);
        g.fill(x - half, y, x + half, y + 12, bg);
        label(g, font, message, x, y + 2, 2 * half - 4, color);
    }
}
