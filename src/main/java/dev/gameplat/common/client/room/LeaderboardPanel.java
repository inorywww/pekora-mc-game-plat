package dev.gameplat.common.client.room;

import dev.gameplat.common.client.ClientLeaderboard;
import dev.gameplat.common.client.ui.UiButton;
import dev.gameplat.common.client.ui.UiFrame;
import dev.gameplat.common.client.ui.UiIcon;
import dev.gameplat.common.client.ui.UiText;
import dev.gameplat.common.game.colorcards.network.update.LeaderboardUpdate.Board;
import dev.gameplat.common.game.doudizhu.network.PokerLeaderboardUpdate;
import dev.gameplat.common.game.texasholdem.network.HoldemLeaderboardUpdate;
import dev.gameplat.engine.GameId;
import dev.gameplat.engine.games.colorcards.rules.ColorCards;
import dev.gameplat.engine.games.doudizhu.Doudizhu;
import dev.gameplat.engine.games.texasholdem.TexasHoldem;
import dev.gameplat.engine.registry.BuiltInGames;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;

import java.util.Locale;
import java.util.Map;

import static dev.gameplat.common.client.ui.UiText.INK;
import static dev.gameplat.common.client.ui.UiText.MUTED;

/** 在房间界面内绘制，返回时保留房间订阅和准备状态。 */
final class LeaderboardPanel {
    private static final Map<GameId, String> PREFIX = BuiltInGames.REGISTRY.bind(Map.of(
            ColorCards.GAME, "", Doudizhu.GAME, "poker.", TexasHoldem.GAME, "holdem."));

    private LeaderboardPanel() {}

    static boolean supports(GameId game) {
        return PREFIX.containsKey(game);
    }

    static String key(GameId game, String field) {
        if (!supports(game)) throw new IllegalArgumentException("Unknown leaderboard: " + game);
        return PREFIX.get(game) + field;
    }

    private static Component label(String key, Object... args) {
        return Component.translatable("gui.pekora_game_plat.board." + key, args);
    }

    static void drawOpen(GuiGraphics g, Font font, RoomPanelLayout box, boolean hovered, GameId game) {
        UiButton.SECONDARY.draw(g, font, label(key(game, "open")), box.left(), box.top() - 23,
                box.width(), 19, true, hovered);
    }

    static void draw(GuiGraphics g, int mouseX, int mouseY, GameId game, LeaderboardLayout box) {
        var font = Minecraft.getInstance().font;
        g.pose().pushPose();
        g.pose().scale(box.scale(), box.scale(), 1);
        g.pose().translate(box.left(), box.top(), 0);
        int w = LeaderboardLayout.WIDTH;
        UiFrame.LINEN.draw(g, 0, 0, w, LeaderboardLayout.HEIGHT);
        UiFrame.stitches(g, 0, 210, w);
        g.drawString(font, label(key(game, "title")), 10, 10, INK, false);
        UiButton.SECONDARY.draw(g, font, label("back"), w - 65, 5, 58, 17, true, box.onBack(mouseX, mouseY));
        var board = ClientLeaderboard.current();
        var ranking = ClientLeaderboard.ranking();
        var holdem = ClientLeaderboard.holdem();
        if (holdem.isPresent()) drawHoldem(g, font, holdem.get());
        else if (ranking.isPresent()) drawPoker(g, font, ranking.get());
        else if (board.isPresent()) drawBoard(g, font, board.get());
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

    private static void header(GuiGraphics g, Font font, String metric, boolean empty) {
        g.drawString(font, "#", 10, 29, MUTED, false);
        g.drawString(font, label("player"), 36, 29, MUTED, false);
        if (metric.equals("holdem.net")) {
            scaledAmount(g, font, label(metric).getString(), 199, 29, 79, MUTED);
            right(g, font, label("games").getString(), 264, 29, MUTED);
        } else {
            right(g, font, label(metric).getString(), 157, 29, MUTED);
            right(g, font, label("games").getString(), 207, 29, MUTED);
            right(g, font, label("rate").getString(), 264, 29, MUTED);
        }
        if (empty) UiText.title(g, font, label("empty"), 0, 98, LeaderboardLayout.WIDTH);
        g.fill(8, 174, 266, 175, 0x84796140);
    }

    private static void player(GuiGraphics g, Font font, int y, int rank, String name, boolean self) {
        g.fill(6, y - 2, 268, y + 10, self ? 0xDAAFF1E9 : 0x166F4021);
        var medal = medal(rank);
        if (medal != null) medal.draw(g, 19, y - 2, 11);
        g.drawString(font, Integer.toString(rank), 10, y, MUTED, false);
        g.drawString(font, UiText.fit(font, name, 76), 36, y, INK, false);
    }

    private static void row(GuiGraphics g, Font font, int y, int rank, String name, boolean self,
                            String metric, long wins, long games) {
        player(g, font, y, rank, name, self);
        right(g, font, metric, 157, y, INK);
        right(g, font, Long.toString(games), 207, y, INK);
        right(g, font, percent((double) wins / games), 264, y, INK);
    }

    private static void drawHoldem(GuiGraphics g, Font font, HoldemLeaderboardUpdate.Board board) {
        header(g, font, "holdem.net", board.rows().isEmpty());
        int y = 42;
        for (var r : board.rows()) {
            player(g, font, y, r.rank(), r.name(), r.self());
            int color = r.net() > 0 ? 0xFF146146 : r.net() < 0 ? UiText.RED : INK;
            scaledAmount(g, font, signed(r.net()), 199, y, 79, color);
            scaledAmount(g, font, Long.toString(r.games()), 264, y, 57, INK);
            y += 13;
        }
        board.personal().ifPresentOrElse(r -> {
            stat(g, font, label("holdem.mine", "#" + r.rank(), r.games()), 182);
            stat(g, font, label("holdem.summary", signed(r.net())), 197);
        }, () -> stat(g, font, label("holdem.mine", "—", 0), 182));
    }

    static String signed(long net) {
        return (net > 0 ? "+" : "") + net;
    }

    // 累计净额可能超过一局的筹码位数，缩小数字，不用省略号截断低位。
    private static void scaledAmount(GuiGraphics g, Font font, String value, int right, int y, int span, int color) {
        int width = font.width(value);
        float scale = Math.min(1f, span / (float) Math.max(1, width));
        g.pose().pushPose();
        g.pose().translate(right, y + (1 - scale) * font.lineHeight / 2, 0);
        g.pose().scale(scale, scale, 1);
        g.drawString(font, value, -width, 0, color, false);
        g.pose().popPose();
    }

    private static void drawPoker(GuiGraphics g, Font font, PokerLeaderboardUpdate.Board board) {
        header(g, font, "poker.points", board.rows().isEmpty());
        int y = 42;
        for (var r : board.rows()) {
            row(g, font, y, r.rank(), r.name(), r.self(), Long.toString(r.points()), r.wins(), r.games());
            y += 13;
        }
        board.personal().ifPresentOrElse(r -> {
            stat(g, font, label("mine", "#" + r.rank(), r.games(), percent((double) r.wins() / r.games())), 182);
            stat(g, font, label("poker.summary", r.points(), r.wins(), r.games() - r.wins()), 197);
        }, () -> stat(g, font, label("mine", "—", 0, "—"), 182));
    }

    private static void drawBoard(GuiGraphics g, Font font, Board board) {
        header(g, font, "wins", board.rows().isEmpty());
        int y = 42;
        for (var r : board.rows()) {
            row(g, font, y, r.rank(), r.name(), r.self(), Long.toString(r.wins()), r.wins(), r.games());
            y += 13;
        }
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
