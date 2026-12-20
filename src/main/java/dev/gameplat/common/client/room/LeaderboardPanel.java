package dev.gameplat.common.client.room;

import dev.gameplat.common.client.ClientLeaderboard;
import dev.gameplat.common.game.colorcards.network.update.LeaderboardUpdate.Board;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;

import java.util.Locale;

/** 使用房间面板的配色和整数缩放，覆盖同一 Screen，返回时保留房间订阅。 */
final class LeaderboardPanel {
    private static final int GOLD = 0xFFFFD484;
    private static final int TEXT = 0xFFF9F1DD;
    private static final int MUTED = 0xFFC8C3B9;

    private LeaderboardPanel() {}

    private static Component label(String key, Object... args) {
        return Component.translatable("gui.pekora_game_plat.board." + key, args);
    }

    static void drawOpen(GuiGraphics g, Font font, RoomPanelLayout box) {
        int y = box.top() - 23;
        g.fill(box.left(), y, box.right(), y + 19, 0xEF423729);
        g.drawCenteredString(font, label("open"), box.left() + box.width() / 2, y + 5, GOLD);
    }

    static void draw(GuiGraphics g, int mouseX, int mouseY) {
        var font = Minecraft.getInstance().font;
        var box = LeaderboardLayout.fit(g.guiWidth(), g.guiHeight());
        g.pose().pushPose();
        g.pose().scale(box.scale(), box.scale(), 1);
        g.pose().translate(box.left(), box.top(), 0);
        int w = LeaderboardLayout.WIDTH;
        g.fill(0, 0, w, LeaderboardLayout.HEIGHT, 0xF41F1C18);
        g.fill(0, 0, w, 2, 0xFFBE9859);
        g.drawString(font, label("title"), 10, 9, GOLD);
        g.fill(w - 65, 5, w - 7, 22, box.onBack(mouseX, mouseY) ? 0xFF795F38 : 0xFF453828);
        g.drawCenteredString(font, label("back"), w - 36, 9, TEXT);
        var board = ClientLeaderboard.current();
        if (board.isPresent()) drawBoard(g, font, board.get());
        else g.drawCenteredString(font, label(ClientLeaderboard.loading() ? "loading" : "failed"), w / 2, 100, MUTED);
        g.pose().popPose();
    }

    private static void drawBoard(GuiGraphics g, Font font, Board board) {
        g.drawString(font, "#", 10, 29, MUTED);
        g.drawString(font, label("player"), 36, 29, MUTED);
        right(g, font, label("wins").getString(), 157, 29, MUTED);
        right(g, font, label("games").getString(), 207, 29, MUTED);
        right(g, font, label("rate").getString(), 264, 29, MUTED);
        int y = 42;
        if (board.rows().isEmpty()) g.drawCenteredString(font, label("empty"), 137, 98, MUTED);
        for (var row : board.rows()) {
            int color = row.self() ? 0xFFB2EC83 : TEXT;
            g.fill(6, y - 2, 268, y + 10, row.self() ? 0x403F862C : 0x12FFFFFF);
            g.drawString(font, Integer.toString(row.rank()), 10, y, GOLD);
            g.drawString(font, font.plainSubstrByWidth(row.name(), 76), 36, y, color);
            right(g, font, Long.toString(row.wins()), 157, y, color);
            right(g, font, Long.toString(row.games()), 207, y, color);
            right(g, font, percent((double) row.wins() / row.games()), 264, y, color);
            y += 13;
        }
        g.fill(8, 174, 266, 175, 0xFF796140);
        var stats = board.personal();
        var rank = board.personalRank().isPresent() ? "#" + board.personalRank().getAsInt() : "—";
        g.drawString(font, label("mine", rank, stats.games(), percent(stats.winRate())), 10, 182, GOLD);
        g.drawString(font, label("summary", stats.wins(), stats.losses(), stats.draws()), 10, 198, TEXT);
    }

    private static String percent(double value) {
        return String.format(Locale.ROOT, "%.1f%%", value * 100);
    }

    private static void right(GuiGraphics g, Font font, String text, int x, int y, int color) {
        g.drawString(font, text, x - font.width(text), y, color);
    }
}
