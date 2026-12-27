package dev.gameplat.common.client.colorcards.screen;

import dev.gameplat.common.client.computer.ComputerPortrait;
import dev.gameplat.common.client.computer.MaidPortrait;
import dev.gameplat.common.client.ClientColorCards;
import dev.gameplat.common.client.ClientRoom;
import dev.gameplat.common.client.ClientTabletops;
import dev.gameplat.common.client.PlayerPortrait;
import dev.gameplat.common.client.colorcards.screen.ColorCardsUiLayout.SettlementBox;
import dev.gameplat.common.client.ui.UiFrame;
import dev.gameplat.common.client.colorcards.tabletop.animation.VictoryTiming;
import dev.gameplat.engine.games.colorcards.TurnPacing;
import dev.gameplat.common.client.ui.UiMotion;
import dev.gameplat.common.client.ui.UiText;
import dev.gameplat.common.game.colorcards.view.ColorCardsSnapshot;
import dev.gameplat.engine.games.colorcards.event.PublicAction;
import dev.gameplat.engine.games.colorcards.view.Settlement.Outcome;
import net.minecraft.Util;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;

import java.util.UUID;

import static dev.gameplat.common.client.colorcards.screen.ScreenStyle.*;

final class SettlementPanel {
    private UUID table;
    private UUID round;
    private long receivedAt;
    private long openedAt;
    private Font font;
    // 只认上一帧真正绘出的按钮，避免庆典期间点到尚未出现的控件。
    private ColorCardsUiLayout.Button visibleButton;

    boolean canReturn(ColorCardsSnapshot snapshot, double x, double y) {
        return visibleButton != null && snapshot.tableId().equals(table) && snapshot.roundId().equals(round)
                && visibleButton.contains(x, y);
    }

    static void close(ColorCardsSnapshot snapshot) {
        ClientColorCards.dismissSettlement();
        ClientRoom.returnToTable(snapshot.tableId());
    }

    static int winnerJump(long elapsed) {
        float t = Math.max(0, Math.min(1, (elapsed - 80) / 240f));
        return Math.round(4 * t * (1 - t) * 4);
    }

    void renderSettlement(Font font, GuiGraphics g, ColorCardsSnapshot snapshot, UUID viewer,
                          int mouseX, int mouseY) {
        this.font = font;
        long now = Util.getMillis();
        if (!snapshot.tableId().equals(table) || !snapshot.roundId().equals(round)) {
            table = snapshot.tableId();
            round = snapshot.roundId();
            receivedAt = now;
            openedAt = -1;
        }
        visibleButton = null;
        if (openedAt < 0) {
            if (celebrating(snapshot, now - receivedAt)) return;
            openedAt = now;
        }
        var box = ColorCardsUiLayout.settlementBox(g.guiWidth(), g.guiHeight(),
                snapshot.settlement().orElseThrow().entries().size());
        float t = UiMotion.progress(openedAt, now);
        float scale = .95f + .05f * t;
        float dx = g.guiWidth() * (1 - scale) / 2, dy = g.guiHeight() * (1 - scale) / 2;
        g.pose().pushPose();
        try {
            g.pose().translate(dx, dy, 0);
            g.pose().scale(scale, scale, 1);
            UiMotion.fade(g, t, 0, () -> {
                draw(g, box, snapshot, viewer, now - openedAt);
                var button = box.closeButton();
                visibleButton = scaledButton(button, scale, dx, dy);
                drawButton(font, g, button, buttonLabel(button, snapshot), visibleButton.contains(mouseX, mouseY));
            });
        } finally {
            g.pose().popPose();
        }
    }

    static ColorCardsUiLayout.Button scaledButton(ColorCardsUiLayout.Button button, float scale, float dx, float dy) {
        if (scale == 1) return button;
        return new ColorCardsUiLayout.Button(button.kind(), Math.round(button.x() * scale + dx),
                Math.round(button.y() * scale + dy), Math.round(button.width() * scale),
                Math.round(button.height() * scale), button.enabled());
    }

    private boolean celebrating(ColorCardsSnapshot view, long elapsed) {
        // 两个通道到达有先后。缺帧或动画积压时有上限，成绩单出现后不因迟到动画再次收起。
        var frameAtTable = ClientTabletops.playbackAt(view.dimension(), view.center())
                .filter(frame -> frame.batch().after().tableId().equals(table) && frame.batch().after().roundId().equals(round))
                .map(frame -> frame.events().get(0) instanceof PublicAction.RoundEnded ? frame.progress() : 0f);
        boolean draw = view.settlement().orElseThrow().entries().stream().allMatch(e -> e.outcome() == Outcome.DRAW);
        return (!draw || elapsed < 1200) && waitingForCrown(elapsed, frameAtTable.orElse(-1f));
    }

    static boolean waitingForCrown(long elapsed, float progress) {
        // 五张顺子、清空及前一手余帧会推迟落冠，以实际进度为准，上限沿用公开队列预算。
        if (elapsed >= TurnPacing.MAX) return false;
        return progress < 0 ? elapsed < 80 : progress < VictoryTiming.PANEL;
    }

    private void draw(GuiGraphics g, SettlementBox box, ColorCardsSnapshot snapshot, UUID viewer, long elapsed) {
        var rows = SettlementRow.from(snapshot, viewer);
        UiFrame.LINEN.draw(g, box.left(), box.top(), box.width(), box.height());
        UiFrame.stitches(g, box.left(), box.top() + 6, box.width());
        UiText.title(g, font, Component.translatable("gui.pekora_game_plat.color_cards.settlement_title"),
                box.left(), box.top() + 11, box.width());

        // 先给本地化后的结果和最大余牌数留出整列，再按实际字体宽度裁剪昵称。
        int remainingWidth = 0;
        int outcomeWidth = 0;
        for (var row : rows) {
            remainingWidth = Math.max(remainingWidth, font.width(remaining(row)));
            outcomeWidth = Math.max(outcomeWidth, font.width(outcome(row)));
        }
        for (int i = 0; i < rows.size(); i++) {
            drawRow(g, box, snapshot.center(), rows.get(i), box.rowTop(i), remainingWidth, outcomeWidth, elapsed);
        }
    }

    private void drawRow(GuiGraphics g, SettlementBox box, BlockPos center, SettlementRow row, int top,
                         int remainingWidth, int outcomeWidth, long elapsed) {
        int middle = top + box.rowHeight() / 2;
        int bottom = top + box.rowHeight() - 1;
        g.fill(box.left() + 7, top, box.right() - 7, bottom, row.local() ? 0xDAAFF1E9 : 0x226F4021);
        if (row.local()) g.fill(box.left() + 7, top, box.left() + 9, bottom, 0xFF338D86);
        boolean winner = row.result().outcome() == Outcome.WIN;
        if (winner) WinnerSeal.draw(g, box, top, elapsed);

        int size = box.portraitSize();
        if (row.result().player() == null) {
            g.fill(box.portraitX(), middle - 1, box.portraitX() + size, middle + 1, UiText.MUTED);
        } else {
            int y = middle - size / 2 - (winner ? winnerJump(elapsed) : 0);
            if (row.maid()) {
                MaidPortrait.draw(g, font, center, row.result().player(), box.portraitX(), y, size);
            } else if (!ComputerPortrait.draw(g, row.name(), box.portraitX(), y, size)) {
                PlayerPortrait.draw(g, row.result().player(), box.portraitX(), y, size);
            }
        }
        int available = box.nameWidth(remainingWidth, outcomeWidth);
        String name = UiText.fit(font, row.displayName(), available);
        int y = middle - 4;
        g.drawString(font, name, box.nameX(), y, UiText.INK, false);
        int color = switch (row.result().outcome()) {
            case WIN -> 0xFF8D410F;
            case LOSS -> UiText.MUTED;
            case DRAW -> UiText.INK;
        };
        var result = outcome(row);
        var count = remaining(row);
        g.drawString(font, result, box.outcomeRight(remainingWidth) - font.width(result), y, color, false);
        g.drawString(font, count, box.remainingRight() - font.width(count), y, UiText.MUTED, false);
    }

    private static Component outcome(SettlementRow row) {
        return Component.translatable(switch (row.result().outcome()) {
            case WIN -> "gui.pekora_game_plat.color_cards.outcome_win";
            case LOSS -> "gui.pekora_game_plat.color_cards.outcome_loss";
            case DRAW -> "gui.pekora_game_plat.color_cards.outcome_draw";
        });
    }

    private static Component remaining(SettlementRow row) {
        return Component.translatable("gui.pekora_game_plat.color_cards.remaining_cards", row.result().remaining());
    }
}
