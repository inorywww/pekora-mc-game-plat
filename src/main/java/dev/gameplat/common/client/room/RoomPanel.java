package dev.gameplat.common.client.room;

import dev.gameplat.common.network.RoomView;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.PlayerFaceRenderer;
import net.minecraft.client.resources.DefaultPlayerSkin;
import net.minecraft.network.chat.Component;

import static dev.gameplat.common.client.room.RoomPanelLayout.BUTTON_HEIGHT;
import static dev.gameplat.common.client.room.RoomPanelLayout.PADDING;

/** 准备房间的显示层。按钮文字只反映服务端提供的操作，不在此处改变准备状态。 */
public final class RoomPanel {
    private static final int TEXT = 0xFFF9F1DD;
    private static final int MUTED = 0xFFC8C3B9;
    private static final int GOLD = 0xFFFFD484;
    private static final int GREEN = 0xFFB2EC83;
    private static final int LINE = 0x585F5545;

    private RoomPanel() {}

    public static void drawReadyHint(GuiGraphics g, RoomView room) {
        var font = Minecraft.getInstance().font;
        var text = Component.translatable("game.pekora_game_plat." + room.game().value())
                .append(" · ").append(Component.translatable("gui.pekora_game_plat.room.count",
                        room.members().size(), room.capacity()))
                .append(" · ").append(label("ready"));
        g.fill(PADDING, PADDING, PADDING + font.width(text) + 12, PADDING + font.lineHeight + 10, 0xC9211F1B);
        g.drawString(font, text, PADDING + 6, PADDING + 5, GREEN);
    }

    public static void draw(GuiGraphics g, RoomView room) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || !room.dimension().equals(mc.player.level().dimension().location())) return;
        var box = RoomPanelLayout.fit(g.guiWidth(), g.guiHeight(), room.capacity());
        g.pose().pushPose();
        g.pose().scale(box.scale(), box.scale(), 1);
        drawContents(mc, g, room, box);
        if (room.game().equals(dev.gameplat.engine.games.colorcards.rules.ColorCards.GAME.id())) {
            LeaderboardPanel.drawOpen(g, mc.font, box);
        }
        g.pose().popPose();
    }

    private static void drawContents(Minecraft mc, GuiGraphics g, RoomView room, RoomPanelLayout box) {
        int x = box.left(), y = box.top(), right = box.right();
        g.fill(x - 1, y - 1, right + 1, box.bottom() + 1, 0x78000000);
        g.fill(x, y, right, box.bottom(), 0xC9211F1B);
        g.fill(x, y, right, y + 2, 0xFFBE9859);
        g.drawCenteredString(mc.font, Component.translatable("game.pekora_game_plat." + room.game().value()),
                x + box.width() / 2, y + 10, TEXT);
        g.drawString(mc.font, label("rules"), x + PADDING, y + 26, MUTED);
        var count = Component.translatable("gui.pekora_game_plat.room.count", room.members().size(), room.capacity());
        g.drawString(mc.font, count, right - PADDING - mc.font.width(count), y + 26, GOLD);

        boolean host = false;
        for (int i = 0; i < box.rows(); i++) {
            RoomView.Member occupant = null;
            for (var member : room.members()) {
                if (member.chairIndex() == i) occupant = member;
            }
            int row = box.rowTop(i);
            g.fill(x + PADDING, row, right - PADDING, row + 1, LINE);
            int middle = row + box.rowHeight() / 2;
            if (occupant == null) {
                boolean placed = (room.chairMask() & (1 << i)) != 0;
                g.fill(x + PADDING, middle - 6, x + PADDING + 12, middle + 6, 0x24FFFFFF);
                g.drawCenteredString(mc.font, placed ? "+" : "-", x + PADDING + 6, middle - 4, MUTED);
                g.drawString(mc.font, label(placed ? "empty" : "missing"), x + PADDING + 17, middle - 4, MUTED);
            } else {
                boolean self = occupant.playerId().equals(mc.player.getUUID());
                host |= self && occupant.host();
                drawMember(mc, g, box, middle, occupant, self);
            }
        }
        g.fill(x + PADDING, box.rowTop(box.rows()), right - PADDING, box.rowTop(box.rows()) + 1, LINE);
        drawAction(mc.font, g, box, room.action(), host);
    }

    private static void drawMember(Minecraft mc, GuiGraphics g, RoomPanelLayout box, int middle,
                                   RoomView.Member member, boolean self) {
        int left = box.left() + PADDING;
        int size = box.rowHeight() >= 28 ? 16 : 12;
        var info = mc.getConnection() == null ? null : mc.getConnection().getPlayerInfo(member.playerId());
        var skin = info == null ? DefaultPlayerSkin.getDefaultSkin(member.playerId()) : info.getSkinLocation();
        PlayerFaceRenderer.draw(g, skin, left, middle - size / 2, size);
        var status = label(member.host() ? "host" : member.ready() ? "ready" : "waiting");
        int statusX = box.right() - PADDING - mc.font.width(status);
        int nameX = left + size + 5;
        String name = self ? label("self").getString() : member.name();
        int available = statusX - nameX - 4;
        if (mc.font.width(name) > available) {
            name = mc.font.plainSubstrByWidth(name, available - mc.font.width("...")) + "...";
        }
        g.drawString(mc.font, name, nameX, middle - 4, TEXT);
        g.drawString(mc.font, status, statusX, middle - 4, member.host() ? GOLD : member.ready() ? GREEN : MUTED);
    }

    private static void drawAction(Font font, GuiGraphics g, RoomPanelLayout box, RoomView.Action action, boolean host) {
        String key = switch (action) {
            case READY -> "prepare";
            case CANCEL_READY -> "cancel";
            case START -> "start";
            case START_ACCEPTED -> "start_accepted";
            case NONE -> host ? "wait_players" : "watching";
        };
        int top = box.buttonTop();
        int left = box.left() + PADDING, right = box.right() - PADDING;
        int color = switch (action) {
            case START, READY -> 0xFF496C32;
            case CANCEL_READY -> 0xFF775535;
            case NONE, START_ACCEPTED -> 0x403F403D;
        };
        g.fill(left, top, right, top + BUTTON_HEIGHT, color);
        g.fill(left, top, right, top + 1, 0x38FFFFFF);
        g.drawCenteredString(font, label(key), (left + right) / 2, top + 6,
                action == RoomView.Action.NONE ? MUTED : action == RoomView.Action.START_ACCEPTED ? GREEN : TEXT);
    }

    private static Component label(String key) {
        return Component.translatable("gui.pekora_game_plat.room." + key);
    }
}
