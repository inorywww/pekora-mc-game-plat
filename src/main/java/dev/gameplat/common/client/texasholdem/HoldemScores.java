package dev.gameplat.common.client.texasholdem;

import dev.gameplat.common.client.ui.UiText;
import dev.gameplat.common.game.texasholdem.network.HoldemState;
import dev.gameplat.engine.games.texasholdem.HoldemView.Seat;
import dev.gameplat.engine.games.texasholdem.settlement.MatchScore;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

import static dev.gameplat.common.client.texasholdem.HoldemHud.*;
import static dev.gameplat.common.client.texasholdem.HoldemStyle.*;

/** 最后一手的分池展示结束后，直接按服务端锁定的最终金额排整场名次。 */
final class HoldemScores {
    private static final int WIDTH = 286, STEP = 18;
    private static final int LOSS = 0xFFFFA49D;

    private HoldemScores() {}

    record Row(Seat seat, int rank, String name, int balance, int net, boolean self) {
        int color() { return net > 0 ? MINT : net < 0 ? LOSS : DIM; }
        String signed() { return (net > 0 ? "+" : "") + net; }
    }

    static List<Row> rows(HoldemState state) {
        var result = state.view().score().orElseThrow();
        var seats = state.view().seats().stream()
                .sorted(Comparator.comparingInt((Seat seat) -> result.balances().get(seat.seatId())).reversed()
                        .thenComparing(seat -> HoldemRing.scoreName(state, seat.seatId()))
                        .thenComparingInt(Seat::chairIndex))
                .toList();
        var rows = new ArrayList<Row>();
        int rank = 0;
        for (var seat : seats) {
            int id = seat.seatId();
            int balance = result.balances().get(id);
            if (rows.isEmpty() || rows.get(rows.size() - 1).balance() != balance) rank = rows.size() + 1;
            rows.add(new Row(seat, rank, HoldemRing.scoreName(state, id), balance, result.net().get(id),
                    id == state.self()));
        }
        return List.copyOf(rows);
    }

    static Component summary(HoldemState state) {
        var score = state.view().score().orElseThrow();
        boolean mixed = !state.drivers().computers().isEmpty() || !state.drivers().maids().isEmpty();
        var reason = score.reason() == MatchScore.Reason.BUST ? "bust" : "hand_limit";
        return text("score_summary", score.hands(), text(reason), text(mixed ? "unranked" : "ranked"));
    }

    static void draw(GuiGraphics g, Font font, HoldemState state, int returnY) {
        var rows = rows(state);
        int height = 64 + rows.size() * STEP;
        // 下方留给原有返回按钮。八席在小窗口下整体缩小，名次与金额不裁切。
        int available = Math.max(1, returnY - 10);
        float scale = Math.min(1f, Math.min(available / (float) height, (g.guiWidth() - 8f) / WIDTH));
        g.pose().pushPose();
        g.pose().translate((g.guiWidth() - WIDTH * scale) / 2, 4 + (available - height * scale) / 2, 0);
        g.pose().scale(scale, scale, 1);
        panel(g, 0, 0, WIDTH, height);
        label(g, font, text("score"), WIDTH / 2, 10, WIDTH - 24, GOLD);
        label(g, font, summary(state), WIDTH / 2, 25, WIDTH - 24, CREAM);
        g.fill(9, 39, WIDTH - 9, 40, TRIM);
        label(g, font, Component.literal("#"), 19, 44, 16, DIM);
        g.drawString(font, Component.translatable("gui.pekora_game_plat.board.player"), 57, 44, DIM);
        right(g, font, text("final_balance").getString(), 209, 44, DIM);
        right(g, font, text("match_net").getString(), 273, 44, DIM);
        int y = 61;
        for (var row : rows) {
            if (row.self()) {
                g.fill(8, y - 4, WIDTH - 8, y + 13, JADE);
                g.fill(8, y - 4, 10, y + 13, GOLD);
            }
            label(g, font, Component.literal(Integer.toString(row.rank())), 19, y, 16, row.rank() == 1 ? GOLD : DIM);
            HoldemRing.portrait(g, font, state, row.seat(), 40, y + 4, 14);
            int nameColor = row.self() ? GOLD : CREAM;
            int offset = 57;
            if (row.self()) {
                var self = Component.translatable("gui.pekora_game_plat.room.self");
                g.drawString(font, self, offset, y, nameColor);
                offset += font.width(self) + 5;
            }
            g.drawString(font, UiText.fit(font, row.name(), 154 - offset), offset, y, nameColor);
            right(g, font, Integer.toString(row.balance()), 209, y, CREAM);
            right(g, font, row.signed(), 273, y, row.color());
            y += STEP;
        }
        g.pose().popPose();
    }

    private static void right(GuiGraphics g, Font font, String value, int x, int y, int color) {
        g.drawString(font, value, x - font.width(value), y, color);
    }
}
