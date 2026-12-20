package dev.gameplat.common.client.colorcards.screen;

import dev.gameplat.common.client.ClientColorCards;
import dev.gameplat.common.client.colorcards.screen.ColorCardsUiLayout.Button;
import dev.gameplat.common.client.colorcards.screen.ColorCardsUiLayout.ButtonKind;
import dev.gameplat.common.game.colorcards.view.ColorCardsSnapshot;
import dev.gameplat.engine.games.colorcards.view.ColorCardsView.Action;
import dev.gameplat.engine.games.colorcards.view.ColorCardsView.Table;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;

import static dev.gameplat.common.client.colorcards.screen.ScreenStyle.*;

record MatchPanel(Font font, int width, boolean looking) {
    void renderActions(GuiGraphics g, ColorCardsSnapshot snapshot, Table table,
                       HandPanel.Sample sample, int mouseX, int mouseY) {
        var preview = sample.preview();
        var defense = sample.defense();
        var handLayout = sample.frame().layout();
        var choice = ColorWheel.decision(snapshot);
        if (choice.isPresent()) {
            var wheel = handLayout.pages().area().wheel();
            defense.filter(d -> d.before().active())
                    .ifPresent(d -> DecisionOverlay.penalty(g, font, d, 8));
            ColorWheel.draw(g, wheel, choice.get().colorChoices(),
                    mouseX, mouseY, !looking && !ClientColorCards.alreadySubmitted(snapshot));
            return;
        }
        var buttons = ColorCardsUiLayout.actionButtons(width, handLayout.baseY(), snapshot, preview);
        if (!buttons.isEmpty()) {
            // 矮窗口的提示若压住回正视线，移至顶部空白处。
            int statusY = buttons.get(0).y() - 14;
            if (statusY < g.guiHeight() / 2 + 12) statusY = 8;
            boolean hoveringPlay = !looking && buttons.stream().anyMatch(button ->
                    button.kind() == ButtonKind.CONFIRM_PLAY && button.contains(mouseX, mouseY));
            boolean lightning = table.lightningHit();
            if (lightning) DecisionOverlay.lightning(g, font, table, statusY);
            else if (defense.isPresent()) DecisionOverlay.penalty(g, font, defense.get(), statusY);
            else if (snapshot.personal().flatMap(p -> p.decision())
                    .filter(d -> d.actions().contains(Action.PASS_BONUS)).isPresent()) {
                DecisionOverlay.bonus(g, font, table.clockwise(), statusY);
            }
            var hint = decisionHint(preview, hoveringPlay);
            if (hint.isPresent()) {
                int hw = font.width(hint.get()) + 12;
                g.fill((width - hw) / 2, statusY - 2, (width + hw) / 2, statusY + font.lineHeight + 2, 0xA8181612);
                g.drawCenteredString(font, hint.get(), width / 2, statusY, TEXT_MAIN);
            }
            for (Button button : buttons) {
                var label = buttonLabel(button, snapshot);
                if (button.kind() == ButtonKind.CONFIRM_PLAY && !preview.outcome().winning()) {
                    if (lightning) label = Component.translatable(preview.canSubmit()
                            ? "gui.pekora_game_plat.color_cards.counter_cancel"
                            : "gui.pekora_game_plat.color_cards.counter_select");
                    else if (defense.isPresent()) label = DecisionOverlay.counterLabel(defense.get());
                }
                if (button.kind() == ButtonKind.CONFIRM_PLAY && button.enabled()) {
                    if (preview.outcome().winning()) {
                        for (int i = 3; i > 0; i--) {
                            g.renderOutline(button.x() - i, button.y() - i, button.width() + i * 2,
                                    button.height() + i * 2, ((4 - i) * 72 << 24) | 0xFFCE57);
                        }
                    } else if (preview.outcome().clearCount() > 0) {
                        label = label.copy().append("  -" + preview.outcome().clearCount());
                    }
                }
                drawButton(font, g, button, label, !looking && button.contains(mouseX, mouseY));
            }
        } else if (table.paused()) {
            var resumeBtnOpt = ColorCardsUiLayout.pausedActionButton(width, handLayout.baseY(), snapshot);
            if (resumeBtnOpt.isPresent()) {
                Button resumeBtn = resumeBtnOpt.get();
                int statusY = resumeBtn.y() - 14;
                Component hint = Component.translatable("gui.pekora_game_plat.color_cards.paused_hint");
                int hw = font.width(hint) + 12;
                g.fill((width - hw) / 2, statusY - 2, (width + hw) / 2, statusY + font.lineHeight + 2, 0xA8181612);
                g.drawCenteredString(font, hint, width / 2, statusY, TEXT_WARN);
                drawButton(font, g, resumeBtn, buttonLabel(resumeBtn, snapshot),
                        !looking && resumeBtn.contains(mouseX, mouseY));
            }
        }
    }
}
