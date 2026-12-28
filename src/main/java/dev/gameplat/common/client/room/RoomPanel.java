package dev.gameplat.common.client.room;

import dev.gameplat.common.client.PlayerPortrait;
import dev.gameplat.common.client.computer.MaidPortrait;
import dev.gameplat.common.client.room.RoomPanelFrame.Target;
import dev.gameplat.common.client.texasholdem.HoldemRoomGuide;
import dev.gameplat.common.client.ui.UiButton;
import dev.gameplat.common.client.ui.UiFrame;
import dev.gameplat.common.client.ui.UiIcon;
import dev.gameplat.common.client.ui.UiMotion;
import dev.gameplat.common.client.ui.UiText;
import dev.gameplat.common.network.RoomView;
import dev.gameplat.engine.games.texasholdem.TexasHoldem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;

import java.util.Optional;

import static dev.gameplat.common.client.room.RoomPanelLayout.BUTTON_HEIGHT;
import static dev.gameplat.common.client.room.RoomPanelLayout.PADDING;

/** 准备房间的显示层。按钮文字只反映服务端提供的操作，不在此处改变准备状态。 */
public final class RoomPanel {
    private static final int LINE = 0x445E321A;

    private RoomPanel() {}

    static MutableComponent title(RoomView room) {
        return Component.translatable("game.pekora_game_plat." + room.game().value());
    }

    static Component count(RoomView room) {
        return Component.translatable("gui.pekora_game_plat.room.count", room.members().size(),
                RoomRows.displayedCapacity(room));
    }

    static boolean hasLeaderboard(RoomView room) {
        return LeaderboardPanel.supports(room.game());
    }

    public static void drawReadyHint(GuiGraphics g, RoomView room) {
        var font = Minecraft.getInstance().font;
        var text = title(room).append(" · ").append(count(room)).append(" · ").append(label("ready"));
        UiFrame.COCOA.draw(g, PADDING, PADDING, font.width(text) + 12, font.lineHeight + 10);
        g.drawString(font, text, PADDING + 6, PADDING + 5, UiText.CREAM, false);
    }

    public static void drawClosing(GuiGraphics g, RoomView room, float opacity) {
        draw(g, room, -1, -1, opacity);
    }

    static Optional<RoomPanelFrame> draw(GuiGraphics g, RoomView room, int mouseX, int mouseY, float opacity) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || !room.dimension().equals(mc.player.level().dimension().location())) {
            return Optional.empty();
        }
        var frame = RoomPanelFrame.create(g.guiWidth(), g.guiHeight(), room, opacity);
        frame.ifPresent(panel -> UiMotion.fade(g, opacity, panel.slide(),
                () -> drawPanel(mc, g, room, panel.box(), panel.target(room, mouseX, mouseY))));
        return frame;
    }

    private static void drawPanel(Minecraft mc, GuiGraphics g, RoomView room, RoomPanelLayout box, Target hover) {
        g.pose().pushPose();
        g.pose().scale(box.scale(), box.scale(), 1);
        drawContents(mc, g, room, box, hover);
        // 收起提示不占座位行，也不覆盖原版快捷栏。
        if (box.bottom() + 16 <= g.guiHeight() / box.scale() - 22) {
            var hint = label("collapse");
            g.drawString(mc.font, hint, box.right() - mc.font.width(hint) - 2, box.bottom() + 4, UiText.CREAM);
        }
        if (hasLeaderboard(room)) {
            LeaderboardPanel.drawOpen(g, mc.font, box, hover == Target.LEADERBOARD, room.game());
        }
        g.pose().popPose();
    }

    private static void drawContents(Minecraft mc, GuiGraphics g, RoomView room, RoomPanelLayout box, Target hover) {
        int x = box.left(), y = box.top(), right = box.right();
        boolean holdem = TexasHoldem.GAME.id().equals(room.game());
        int line = holdem ? 0xFF477366 : LINE;
        if (holdem) {
            HoldemRoomGuide.header(g, mc.font, x, y, box.width(), box.bottom() - y, title(room), count(room),
                    hover == Target.INTRO, hover == Target.RANKS);
        } else {
            UiFrame.LINEN.draw(g, x, y, box.width(), box.bottom() - y);
            UiFrame.stitches(g, x, y + 6, box.width());
            UiText.title(g, mc.font, title(room), x, y + 11, box.width());
            var count = count(room);
            int countX = right - PADDING - mc.font.width(count);
            var rules = UiText.fit(mc.font, label("rules").getString(), countX - x - PADDING - 3);
            g.drawString(mc.font, rules, x + PADDING, y + 26, UiText.MUTED, false);
            g.drawString(mc.font, count, countX, y + 26, UiText.RED, false);
        }

        var seats = new RoomRows(room);
        boolean host = false;
        for (int i = 0; i < box.rows(); i++) {
            var occupant = seats.occupant(i);
            int left = box.rowLeft(i);
            int row = box.rowTop(i);
            g.fill(left + PADDING, row, box.rowRight(i) - PADDING, row + 1, line);
            int middle = row + box.rowHeight() / 2;
            if (occupant == null) {
                String key = seats.emptySeatKey(i);
                g.fill(left + PADDING, middle - 6, left + PADDING + 12, middle + 6, 0x1F794628);
                g.drawString(mc.font, key.equals("empty") ? "+" : "-", left + PADDING + 3, middle - 4, UiText.MUTED, false);
                g.drawString(mc.font, label(key), left + PADDING + 17, middle - 4, UiText.MUTED, false);
            } else {
                boolean self = !occupant.maid() && occupant.playerId().equals(mc.player.getUUID());
                host |= self && occupant.host();
                drawMember(mc, g, box, i, middle, room.center(), occupant, self, holdem);
            }
        }
        g.fill(x + PADDING, box.rowsBottom(), right - PADDING, box.rowsBottom() + 1, line);
        drawAction(mc.font, g, box, room, host, hover);
    }

    private static void drawMember(Minecraft mc, GuiGraphics g, RoomPanelLayout box, int index, int middle,
                                   BlockPos center, RoomView.Member member, boolean self, boolean holdem) {
        int left = box.rowLeft(index) + PADDING;
        int size = box.rowHeight() >= 28 ? 16 : 12;
        if (member.maid()) MaidPortrait.draw(g, mc.font, center, member.playerId(), left, middle - size / 2, size);
        else PlayerPortrait.draw(g, member.playerId(), left, middle - size / 2, size);
        var status = label(member.host() ? "host" : member.ready() ? "ready" : "waiting");
        int edge = box.rowRight(index) - PADDING;
        int nameX = left + size + 5;
        String name = self ? label("self").getString() : member.name();
        UiIcon symbol = statusIcon(member);
        // 小窗口先保留头像、昵称和状态图标。缺图时始终用状态文字。
        boolean icon = symbol.available();
        boolean words = !icon || edge - nameX - mc.font.width(status) >= 39;
        int statusX = edge - (words ? mc.font.width(status) : 0);
        int markX = statusX - (icon ? (words ? 14 : 11) : 0);
        if (icon) symbol.draw(g, markX, middle - 6, 11);
        int color = member.host() ? 0xFF814012 : member.ready() ? 0xFF34572C : UiText.MUTED;
        if (holdem) color = member.host() ? 0xFFFFD277 : member.ready() ? 0xFF8DFFCD : 0xFFB5C7BB;
        if (words) g.drawString(mc.font, status, statusX, middle - 4, color, false);
        g.drawString(mc.font, UiText.fit(mc.font, name, markX - nameX - 3), nameX, middle - 4,
                holdem ? (self ? 0xFFFFD277 : UiText.CREAM) : UiText.INK, false);
    }

    static UiIcon statusIcon(RoomView.Member member) {
        return member.host() ? UiIcon.CROWN : member.ready() ? UiIcon.READY : UiIcon.WAITING;
    }

    static boolean actionable(RoomView.Action action) {
        return switch (action) {
            case READY, CANCEL_READY, START -> true;
            case NONE, START_ACCEPTED, FILL_ONLY, NEED_CHAIRS -> false;
        };
    }

    static String actionKey(RoomView room, boolean host) {
        return switch (room.action()) {
            case READY -> "prepare";
            case CANCEL_READY -> "cancel";
            case START, FILL_ONLY -> "start";
            case NEED_CHAIRS -> "need_chairs";
            case START_ACCEPTED -> "start_accepted";
            case NONE -> {
                if (!host) yield "viewing";
                // 满员且准备齐全，服务端仍未开放开局时，不再提示房主等待其他人。
                boolean ready = room.members().size() == room.capacity()
                        && room.members().stream().allMatch(m -> m.host() || m.ready());
                yield ready ? "unavailable" : "wait_players";
            }
        };
    }

    private static void drawAction(Font font, GuiGraphics g, RoomPanelLayout box, RoomView room, boolean host,
                                   Target hover) {
        var action = room.action();
        String key = actionKey(room, host);
        int top = box.buttonTop();
        int left = box.left() + PADDING;
        drawButton(room, g, font, label(key), left, top, box.buttonRight() - left,
                action != RoomView.Action.CANCEL_READY, actionable(action), hover == Target.ACTION);
        if (box.split()) {
            drawButton(room, g, font, label("fill_start"), box.fillLeft(), top,
                    box.right() - PADDING - box.fillLeft(), action == RoomView.Action.FILL_ONLY, true, hover == Target.FILL);
        }
    }

    private static void drawButton(RoomView room, GuiGraphics g, Font font, Component title, int x, int y,
                                   int width, boolean primary, boolean enabled, boolean hovered) {
        if (TexasHoldem.GAME.id().equals(room.game())) {
            HoldemRoomGuide.action(g, font, title, x, y, width, primary, enabled, hovered);
        } else {
            var style = primary ? UiButton.PRIMARY : UiButton.SECONDARY;
            style.draw(g, font, title, x, y, width, BUTTON_HEIGHT, enabled, hovered);
        }
    }

    private static Component label(String key) {
        return Component.translatable("gui.pekora_game_plat.room." + key);
    }
}
