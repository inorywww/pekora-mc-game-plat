package dev.gameplat.common.client.room;

import dev.gameplat.common.client.ClientLeaderboard;
import dev.gameplat.common.client.ui.UiButton;
import dev.gameplat.common.client.ui.UiFrame;
import dev.gameplat.common.client.ui.UiIcon;
import dev.gameplat.common.client.ui.UiText;
import dev.gameplat.common.game.colorcards.network.update.LeaderboardUpdate.Board;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;

import java.util.Locale;

import static dev.gameplat.common.client.ui.UiText.INK;
import static dev.gameplat.common.client.ui.UiText.MUTED;

/** 在房间界面内绘制，返回时保留房间订阅和准备状态。 */
final class LeaderboardPanel {
    private LeaderboardPanel() {}

    private static Component label(String key, Object... args) {
        return Component.translatable("gui.pekora_game_plat.board." + key, args);
    }

    static void drawOpen(GuiGraphics g, Font font, RoomPanelLayout box, boolean hovered) {
        UiButton.SECONDARY.draw(g, font, label("open"), box.left(), box.top() - 23,
                box.width(), 19, true, hovered);
    }

    static void draw(GuiGraphics g, int mouseX, int mouseY) {
        var font = Minecraft.getInstance().font;
        var box = LeaderboardLayout.fit(g.guiWidth(), g.guiHeight());
        g.pose().pushPose();
        g.pose().scale(box.scale(), box.scale(), 1);
        g.pose().translate(box.left(), box.top(), 0);
        int w = LeaderboardLayout.WIDTH;
        UiFrame.LINEN.draw(g, 0, 0, w, LeaderboardLayout.HEIGHT);
        UiFrame.stitches(g, 0, 210, w);
        g.drawString(font, label("title"), 10, 10, INK, false);
        UiButton.SECONDARY.draw(g, font, label("back"), w - 65, 5, 58, 17, true, box.onBack(mouseX, mouseY));
        var board = ClientLeaderboard.current();
        if (board.isPresent()) drawBoard(g, font, board.get());
        else UiText.title(g, font, label(ClientLeaderboard.loading() ? "loading" : "failed"), 0, 100, w);
        g.pose().popPose();
    }

    @javax.annotation.Nullable
    static UiIcon medal(int rank) {
        return switch (rank) {
            case 1 -> UiIcon.GOLD;
            case 2 -> UiIcon.SILVER;
            case 3 -> UiIcon.BRONZE;
            default -> null;
        };
    }

    private static void drawBoard(GuiGraphics g, Font font, Board board) {
        g.drawString(font, "#", 10, 29, MUTED, false);
        g.drawString(font, label("player"), 36, 29, MUTED, false);
        right(g, font, label("wins").getString(), 157, 29, MUTED);
        right(g, font, label("games").getString(), 207, 29, MUTED);
        right(g, font, label("rate").getString(), 264, 29, MUTED);
        int y = 42;
        if (board.rows().isEmpty()) UiText.title(g, font, label("empty"), 0, 98, LeaderboardLayout.WIDTH);
        for (var row : board.rows()) {
            g.fill(6, y - 2, 268, y + 10, row.self() ? 0xDAAFF1E9 : 0x166F4021);
            // 奖牌跟随服务端名次，保留排名数字，缺图也能区分前三名。
            var medal = medal(row.rank());
            if (medal != null) medal.draw(g, 19, y - 2, 11);
            g.drawString(font, Integer.toString(row.rank()), 10, y, MUTED, false);
            g.drawString(font, UiText.fit(font, row.name(), 76), 36, y, INK, false);
            right(g, font, Long.toString(row.wins()), 157, y, INK);
            right(g, font, Long.toString(row.games()), 207, y, INK);
            right(g, font, percent((double) row.wins() / row.games()), 264, y, INK);
            y += 13;
        }
        g.fill(8, 174, 266, 175, 0x84796140);
        var stats = board.personal();
        var rank = board.personalRank().isPresent() ? "#" + board.personalRank().getAsInt() : "—";
        stat(g, font, label("mine", rank, stats.games(), percent(stats.winRate())), 182);
        stat(g, font, label("summary", stats.wins(), stats.losses(), stats.draws()), 197);
    }

    private static void stat(GuiGraphics g, Font font, Component line, int y) {
        g.drawString(font, UiText.fit(font, line.getString(), LeaderboardLayout.WIDTH - 20), 10, y, INK, false);
    }

    private static String percent(double value) {
        return String.format(Locale.ROOT, "%.1f%%", value * 100);
    }

    private static void right(GuiGraphics g, Font font, String text, int x, int y, int color) {
        String cell = UiText.fit(font, text, 42);
        g.drawString(font, cell, x - font.width(cell), y, color, false);
    }
}
