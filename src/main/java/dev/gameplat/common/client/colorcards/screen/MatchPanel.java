package dev.gameplat.common.client.colorcards.screen;

import dev.gameplat.common.client.ClientColorCards;
import dev.gameplat.common.client.colorcards.input.CardInputMode;
import dev.gameplat.common.client.colorcards.screen.ColorCardsUiLayout.Button;
import dev.gameplat.common.client.colorcards.screen.ColorCardsUiLayout.ButtonKind;
import dev.gameplat.common.client.ui.UiFrame;
import dev.gameplat.common.client.ui.UiIcon;
import dev.gameplat.common.game.colorcards.view.ColorCardsSnapshot;
import dev.gameplat.engine.games.colorcards.view.ColorCardsView.Action;
import dev.gameplat.engine.games.colorcards.view.ColorCardsView.Table;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;

import static dev.gameplat.common.client.colorcards.screen.ScreenStyle.*;

record MatchPanel(Font font, int width, boolean looking, ButtonMotion motion) {
    void renderActions(GuiGraphics g, ColorCardsSnapshot snapshot, Table table,
                       HandPanel.Sample sample, int mouseX, int mouseY) {
        var preview = sample.preview();
        var defense = sample.defense();
        var handLayout = sample.frame().layout();
        var choice = ColorWheel.decision(snapshot);
        if (choice.isPresent()) {
            defense.filter(d -> d.before().active())
                    .ifPresent(d -> DecisionOverlay.penalty(g, font, d, CurrentCard.choiceHintY(handLayout.pages().area())));
            return;
        }
        var buttons = ColorCardsUiLayout.actionButtons(width, sample.actionBaseY(), snapshot, preview);
        if (!buttons.isEmpty()) {
            // 矮窗口的提示若压住回正视线，移至顶部空白处。
            int statusY = buttons.get(0).y() - 14;
            if (statusY < g.guiHeight() / 2 + 12) statusY = CurrentCard.hintY(g);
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
                UiFrame.COCOA.draw(g, (width - hw) / 2, statusY - 5, hw, font.lineHeight + 9);
                g.drawCenteredString(font, hint.get(), width / 2, statusY, TEXT_MAIN);
            }
            long left = ClientColorCards.progress(sample.now())
                    .map(progress -> progress.forViewer(snapshot).remainingMillis()).orElse(0L);
            boolean urgent = sample.choosing() && left > 0 && left <= 5000;
            for (Button button : buttons) {
                var label = buttonLabel(button, snapshot);
                UiIcon icon = null;
                if (button.kind() == ButtonKind.CONFIRM_PLAY && !preview.outcome().winning()) {
                    if (lightning) {
                        label = Component.translatable(preview.canSubmit()
                                ? "gui.pekora_game_plat.color_cards.counter_cancel"
                                : "gui.pekora_game_plat.color_cards.counter_select");
                        if (preview.canSubmit()) icon = UiIcon.SHIELD;
                    } else if (defense.isPresent()) {
                        label = DecisionOverlay.counterLabel(defense.get());
                        icon = DecisionOverlay.counterIcon(defense.get().effect());
                    }
                }
                boolean confirm = button.kind() == ButtonKind.CONFIRM_PLAY && button.enabled();
                boolean winning = confirm && preview.outcome().winning();
                if (confirm && !winning && preview.outcome().clearCount() > 0) {
                    label = label.copy().append("  -" + preview.outcome().clearCount());
                }
                motion.draw(g, font, button, label, icon, !looking && button.contains(mouseX, mouseY),
                        winning, urgent, CardInputMode.automatic(snapshot), sample.now());
            }
        } else if (table.paused()) {
            var resumeBtnOpt = ColorCardsUiLayout.pausedActionButton(width, handLayout.baseY(), snapshot);
            if (resumeBtnOpt.isPresent()) {
                Button resumeBtn = resumeBtnOpt.get();
                drawButton(font, g, resumeBtn, buttonLabel(resumeBtn, snapshot),
                        !looking && resumeBtn.contains(mouseX, mouseY));
            }
        }
    }
}
