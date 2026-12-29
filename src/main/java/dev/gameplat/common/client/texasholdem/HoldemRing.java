package dev.gameplat.common.client.texasholdem;

import com.mojang.blaze3d.systems.RenderSystem;
import dev.gameplat.common.client.PlayerPortrait;
import dev.gameplat.common.client.computer.ComputerPortrait;
import dev.gameplat.common.client.computer.MaidPortrait;
import dev.gameplat.common.client.ring.RingFace;
import dev.gameplat.common.client.ring.RingFlow;
import dev.gameplat.common.client.ring.RingLayout;
import dev.gameplat.common.client.ring.RingTimer;
import dev.gameplat.common.client.ring.RingTrack;
import dev.gameplat.common.client.ui.UiText;
import dev.gameplat.common.game.texasholdem.network.HoldemDrivers;
import dev.gameplat.common.game.texasholdem.network.HoldemState;
import dev.gameplat.engine.CardTiming;
import dev.gameplat.engine.games.texasholdem.HoldemView;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.List;

import static dev.gameplat.common.client.texasholdem.HoldemHud.*;
import static dev.gameplat.common.client.texasholdem.HoldemStyle.*;

final class HoldemRing {
    private static final RingFlow FLOW = new RingFlow();

    private HoldemRing() {}

    static RingLayout layout(HoldemView view, int self, int width, int limit) {
        var rows = view.seats();
        int count = rows.size(), start = rows.indexOf(seat(view, self));
        // 多人桌收小头像，上下给庄盲、余额、计时和本人指示留位。
        // 八席相邻斜位纵向相差约 0.707 个半径，需留出头像和两排标签的 60 格。
        int radius = count == 2 || count == 4 ? 52 : count <= 6 ? 60 : 85;
        int mid = radius + 34;
        var slots = new ArrayList<RingLayout.Slot>();
        // 服务端按实际椅号顺时针排列，席位 ID 不一定连续。
        for (int i = 0; i < count; i++) {
            double angle = 2 * Math.PI * i / count;
            slots.add(new RingLayout.Slot(rows.get((start + i) % count).seatId(),
                    mid - (int) Math.round(Math.sin(angle) * radius),
                    mid + (int) Math.round(Math.cos(angle) * radius), i == 0));
        }
        float scale = Math.min(1, Math.min(width * .35f, limit) / (2 * mid));
        return new RingLayout(mid, radius, count >= 5 ? 18 : 20, slots, scale);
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
            for (var slot : ring.slots()) face(g, font, s, ring, slot, frame, chips);
        });
        int focus = hovered(ring, x, y);
        if (focus < 0) return;
        var row = seat(s.view(), focus);
        String role = role(s.view(), focus);
        var name = UiText.fit(font, name(s, focus), g.guiWidth() / 2);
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
        int size = ring.faceSize(), half = size / 2;
        if (actor) {
            int glow = (int) (46 + 18 * Math.cos(frame.elapsed() * Math.PI / 840));
            g.fill(x - half - 8, y - half - 8, x + half + 8, y + half + 8, glow << 24 | MINT & 0xffffff);
            RingTrack.highlight(g, x, y, size);
        }
        RingFace.frame(g, slot, size);
        int border = actor || slot.local() ? MINT : won ? GOLD : TRIM;
        g.renderOutline(x - half - 1, y - half - 1, size + 2, size + 2, border);
        portrait(g, font, s, row, x, y, size);
        if (row.folded()) g.fill(x - half, y - half, x + half, y + half, 0xAD071414);
        if (actor) {
            RingTimer.drawOuter(g, ring, slot, fraction(s.drivers(), slot.seat(), frame.remainingMillis()), frame.remainingMillis());
        }
        String role = role(s.view(), slot.seat());
        var chair = Component.literal(Integer.toString(row.chairIndex() + 1));
        if (!role.isEmpty()) chair.append(" ").append(text(role));
        // 外沿计时和上下标签占满头像边缘，状态和庄盲同排，避免遮挡余额或相邻头像。
        var status = status(s.drivers(), slot.seat());
        if (status != null) chair.append(" ").append(status);
        int color = status != null ? GOLD : row.folded() ? DIM : role.isEmpty() ? CREAM : GOLD;
        tag(g, font, x, y - half - 19, chair, color, actor ? JADE : INK, ring.slots().size() == 2 ? 78 : 42);
        int balance = balance(row, chips, frame);
        var amount = allIn(row, balance) ? text("shoved", balance) : Component.literal(Integer.toString(balance));
        int paid = HoldemFeed.debit(frame, slot.seat());
        if (paid > 0) amount = amount.copy().append(Component.literal(" -" + paid)
                .withStyle(style -> style.withColor(GOLD & 0xFFFFFF)));
        tag(g, font, x, y + half + (slot.local() ? 10 : 7), amount,
                won ? GOLD : row.folded() ? DIM : CREAM, won ? JADE : INK, paid > 0 ? 54 : 42);
    }

    static float fraction(HoldemDrivers drivers, int seat, long remaining) {
        boolean automatic = drivers.computers().containsKey(seat) || drivers.maids().contains(seat)
                || drivers.managed().contains(seat);
        return automatic ? Math.max(0, Math.min(1, remaining / (float) CardTiming.AUTO_ACTION_MS))
                : HoldemHud.fraction(remaining);
    }

    static Component status(HoldemDrivers drivers, int seat) {
        if (drivers.managed().contains(seat)) return Component.translatable("gui.pekora_game_plat.managed");
        if (drivers.missingChairs().contains(seat)) return text("missing");
        return drivers.absent().contains(seat) ? text("away") : null;
    }

    static String name(HoldemState s, int seat) {
        var computer = s.drivers().computers().get(seat);
        if (computer != null) return ComputerPortrait.label(computer.publicName());
        String name = s.names().get(seat);
        return s.drivers().maids().contains(seat) ? MaidPortrait.label(name) : name;
    }

    static String turnName(HoldemState state, int seat) {
        return state.drivers().computers().containsKey(seat) ? scoreName(state, seat) : name(state, seat);
    }

    // 每手分池和整场成绩单共用短名，只有头像悬停显示电脑前缀。
    static String scoreName(HoldemState state, int seat) {
        var computer = state.drivers().computers().get(seat);
        return computer == null ? state.names().get(seat) : ComputerPortrait.settlementLabel(computer.publicName());
    }

    static void portrait(GuiGraphics g, Font font, HoldemState s, HoldemView.Seat row, int x, int y, int size) {
        int seat = row.seatId(), left = x - size / 2, top = y - size / 2;
        var computer = s.drivers().computers().get(seat);
        if (computer != null) {
            RenderSystem.enableBlend();
            ComputerPortrait.draw(g, computer.publicName(), left, top, size);
            RenderSystem.disableBlend();
        } else if (s.drivers().maids().contains(seat)) {
            var maid = s.drivers().maidId(seat);
            if (maid.isPresent()) MaidPortrait.draw(g, font, s.center(), maid.get(), left, top, size);
            else MaidPortrait.draw(g, font, left, top, size);
        } else {
            var connection = Minecraft.getInstance().getConnection();
            var info = connection == null ? null : connection.getPlayerInfo(s.names().get(seat));
            if (info == null) g.drawCenteredString(font, Integer.toString(row.chairIndex() + 1), x, y - 4, CREAM);
            else PlayerPortrait.draw(g, info.getProfile().getId(), left, top, size);
        }
    }

    private static void tag(GuiGraphics g, Font font, int x, int y, Component message, int color, int bg, int span) {
        int half = Math.min((font.width(message) + 7) / 2, span / 2);
        g.fill(x - half, y, x + half, y + 12, bg);
        label(g, font, message, x, y + 2, 2 * half - 4, color);
    }
}
