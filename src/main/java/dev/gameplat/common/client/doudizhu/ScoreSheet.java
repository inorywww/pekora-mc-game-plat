package dev.gameplat.common.client.doudizhu;

import com.mojang.blaze3d.systems.RenderSystem;
import dev.gameplat.common.client.computer.ComputerPortrait;
import dev.gameplat.common.client.doudizhu.MatchLayout.Box;
import dev.gameplat.common.client.ui.UiButton;
import dev.gameplat.common.client.ui.UiFrame;
import dev.gameplat.common.client.ui.UiMotion;
import dev.gameplat.common.client.ui.UiText;
import dev.gameplat.common.game.doudizhu.network.DoudizhuBoard;
import dev.gameplat.common.game.doudizhu.network.DoudizhuView;
import dev.gameplat.engine.games.doudizhu.round.Settlement.Spring;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;

import java.util.Optional;

import static dev.gameplat.common.client.doudizhu.MatchHud.*;

/** 最终分数只取服务端结果。普通炸弹数不再包含单列的王炸。 */
final class ScoreSheet {
    private static final int WIDTH = 292, HEIGHT = 194;
    private static final Box RETURN = new Box(-59, 63, 118, 22);
    private DoudizhuBoard round;
    private long openedAt;

    Optional<Frame> frame(DoudizhuBoard board, int width, int height, long now) {
        if (round == null || !PokerTabletop.sameRound(round, board)) {
            round = board;
            openedAt = now;
        }
        float opacity = UiMotion.progress(openedAt, now);
        if (!UiMotion.visible(opacity)) return Optional.empty();
        return Optional.of(new Frame(width / 2, height / 2, opacity, .95f + .05f * opacity));
    }

    /** 面板中心是局部原点，悬停和点击都对同一个变换求逆，保留缩放后的小数边界。 */
    record Frame(int centerX, int centerY, float opacity, float scale) {
        boolean onReturn(double x, double y) {
            return RETURN.contains((x - centerX) / scale, (y - centerY) / scale);
        }

        void draw(GuiGraphics g, Font font, DoudizhuView view, int mouseX, int mouseY, boolean down) {
            g.pose().pushPose();
            try {
                g.pose().translate(centerX, centerY, 0);
                g.pose().scale(scale, scale, 1);
                UiMotion.fade(g, opacity, 0, () -> {
                    drawScores(g, font, view);
                    UiButton.PRIMARY.draw(g, font, text("return"), RETURN.x(), RETURN.y(), RETURN.w(), RETURN.h(),
                            true, onReturn(mouseX, mouseY), down);
                });
            } finally {
                g.pose().popPose();
            }
        }
    }

    static String settlementName(DoudizhuBoard.Seat seat) {
        if (seat.maid()) return seat.name();
        if (seat.name().isBlank()) return name(seat);
        if (seat.managedPlayer().isPresent()) return seat.name();
        return ComputerPortrait.settlementLabel(seat.name());
    }

    private static void drawScores(GuiGraphics g, Font font, DoudizhuView view) {
        var board = view.board();
        var result = view.result().orElseThrow();
        int x = -WIDTH / 2, y = -HEIGHT / 2;
        UiFrame.LINEN.draw(g, x, y, WIDTH, HEIGHT);
        boolean won = result.points().get(view.self()) > 0;
        UiText.title(g, font, text(won ? "win" : "loss", board.multiplier()), x, y + 12, WIDTH);
        var details = text("calculation", result.bid(), board.bombs() - (result.rocket() ? 1 : 0));
        if (result.rocket()) details.append("  ").append(text("kind.rocket"));
        if (result.spring() != Spring.NONE) details.append("  ").append(text(result.spring().name()));
        UiText.title(g, font, details, x, y + 29, WIDTH);
        int row = y + 45;
        for (var seat : SeatDisplay.relative(board, view.self())) {
            int points = result.points().get(seat.id());
            boolean winner = points > 0;
            g.fill(x + 10, row, x + 282, row + 32, winner ? 0x4AEDAD33 : 0x1621180F);
            if (winner) {
                g.fill(x + 10, row, x + 15, row + 25, 0xFFB53B26);
                g.fill(x + 10, row + 2, x + 15, row + 4, UiText.HONEY);
            }
            // 原版头像及女仆模型绘制后都可能关闭混合，直接贴图需各自启用才能随面板淡入。
            RenderSystem.enableBlend();
            try {
                SeatRing.portrait(g, font, view, seat, x + 20, row + 6, 20);
                RenderSystem.enableBlend();
                SeatRing.badge(g, font, board, seat, x + 120, row + 8);
            } finally {
                RenderSystem.disableBlend();
            }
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
    }
}
