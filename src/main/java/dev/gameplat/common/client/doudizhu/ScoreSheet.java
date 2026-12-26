package dev.gameplat.common.client.doudizhu;

import dev.gameplat.common.client.computer.ComputerPortrait;
import dev.gameplat.common.client.doudizhu.MatchLayout.Box;
import dev.gameplat.common.client.ui.UiFrame;
import dev.gameplat.common.client.ui.UiText;
import dev.gameplat.common.game.doudizhu.network.DoudizhuBoard;
import dev.gameplat.common.game.doudizhu.network.DoudizhuView;
import dev.gameplat.engine.games.doudizhu.round.Settlement.Spring;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;

import static dev.gameplat.common.client.doudizhu.MatchHud.*;

/** 最终分数只取服务端结果。普通炸弹数不再包含单列的王炸。 */
final class ScoreSheet {
    private ScoreSheet() {}

    static String settlementName(DoudizhuBoard.Seat seat) {
        if (seat.maid() || seat.name().isBlank()) return name(seat);
        if (seat.managedPlayer().isPresent()) return seat.name();
        return ComputerPortrait.settlementLabel(seat.name());
    }

    static Box draw(GuiGraphics g, Font font, DoudizhuView view, int width, int height) {
        var board = view.board();
        var result = view.result().orElseThrow();
        int x = width / 2 - 146, y = height / 2 - 97;
        UiFrame.LINEN.draw(g, x, y, 292, 194);
        boolean won = result.points().get(view.self()) > 0;
        UiText.title(g, font, text(won ? "win" : "loss", board.multiplier()), x, y + 12, 292);
        var details = text("calculation", result.bid(), board.bombs() - (result.rocket() ? 1 : 0));
        if (result.rocket()) details.append("  ").append(text("kind.rocket"));
        if (result.spring() != Spring.NONE) details.append("  ").append(text(result.spring().name()));
        UiText.title(g, font, details, x, y + 29, 292);
        int row = y + 45;
        for (var seat : SeatDisplay.relative(board, view.self())) {
            int points = result.points().get(seat.id());
            boolean winner = points > 0;
            g.fill(x + 10, row, x + 282, row + 32, winner ? 0x4AEDAD33 : 0x1621180F);
            if (winner) {
                g.fill(x + 10, row, x + 15, row + 25, 0xFFB53B26);
                g.fill(x + 10, row + 2, x + 15, row + 4, UiText.HONEY);
            }
            SeatRing.portrait(g, font, seat, x + 20, row + 6, 20);
            SeatRing.badge(g, font, board, seat, x + 120, row + 8);
            g.drawString(font, UiText.fit(font, settlementName(seat), 72), x + 45, row + 12, UiText.INK, false);
            g.drawString(font, role(board, seat.id()), x + 138, row + 12, UiText.MUTED, false);
            g.drawString(font, "×" + seat.doubled(), x + 188, row + 12, UiText.INK, false);
            if (seat.id() != board.landlord() && SeatDisplay.atCap(board, seat.id())) {
                g.drawString(font, text("cap"), x + 208, row + 12, UiText.RED, false);
            }
            String value = (winner ? "+" : "") + points;
            g.drawString(font, value, x + 274 - font.width(value), row + 12,
                    winner ? 0xFF2C6931 : UiText.RED, false);
            row += 36;
        }
        return new Box(x + 87, y + 160, 118, 22);
    }
}
