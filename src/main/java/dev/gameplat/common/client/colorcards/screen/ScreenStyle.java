package dev.gameplat.common.client.colorcards.screen;

import dev.gameplat.common.client.colorcards.hand.HandSelection;
import dev.gameplat.common.client.colorcards.input.CardInputMode;
import dev.gameplat.common.client.colorcards.screen.ColorCardsUiLayout.Button;
import dev.gameplat.common.client.colorcards.screen.ColorCardsUiLayout.ButtonKind;
import dev.gameplat.common.client.ui.UiButton;
import dev.gameplat.common.game.colorcards.view.ColorCardsSnapshot;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;

import java.util.Optional;

final class ScreenStyle {
    private ScreenStyle() {}

    static final int TEXT_MAIN = 0xFFF9F1DD;
    static final int TEXT_GOLD = 0xFFFFD484;
    static final int TEXT_WARN = 0xFFF5D04C;
    static final int TEXT_DANGER = 0xFFFF6B6B;

    static UiButton style(ButtonKind kind) {
        return switch (kind) {
            case CONFIRM_PLAY, RESUME_MATCH, TAKE_OVER_SEAT, CONFIRM_MANAGE -> UiButton.PRIMARY;
            case CLEAR_MATCH, YIELD_SEAT -> UiButton.DANGER;
            default -> UiButton.SECONDARY;
        };
    }

    static void drawButton(Font font, GuiGraphics g, Button button, Component label, boolean hovered) {
        style(button.kind()).draw(g, font, label, button.x(), button.y(), button.width(), button.height(),
                button.enabled(), hovered);
    }

    static Optional<Component> decisionHint(HandSelection.Preview preview, boolean hoveringPlay) {
        if (!hoveringPlay || preview.canSubmit() || preview.selected().isEmpty()) return Optional.empty();
        return Optional.of(Component.translatable(switch (preview.status()) {
            case NEEDS_THIRD -> "gui.pekora_game_plat.color_cards.hint_needs_third";
            case FIRST_MISMATCH -> "gui.pekora_game_plat.color_cards.hint_first_mismatch";
            default -> "gui.pekora_game_plat.color_cards.hint_invalid_combo";
        }));
    }

    static Component buttonLabel(Button button, ColorCardsSnapshot snapshot) {
        return switch (button.kind()) {
            case CONFIRM_PLAY -> Component.translatable("gui.pekora_game_plat.color_cards.btn_play");
            case DRAW -> Component.translatable("gui.pekora_game_plat.color_cards.btn_draw");
            case CONFIRM_SKIP -> Component.translatable("gui.pekora_game_plat.color_cards.btn_confirm_skip");
            case PASS_EMPTY -> Component.translatable("gui.pekora_game_plat.color_cards.btn_pass_empty");
            case PASS_BONUS -> Component.translatable("gui.pekora_game_plat.color_cards.btn_pass_bonus");
            case ACCEPT_LIGHTNING, ACCEPT_PENALTY -> {
                boolean lightning = button.kind() == ButtonKind.ACCEPT_LIGHTNING;
                var label = Component.translatable(lightning ? "gui.pekora_game_plat.color_cards.btn_accept_lightning"
                        : "gui.pekora_game_plat.color_cards.btn_accept_penalty");
                var table = snapshot.table().orElseThrow();
                yield CardInputMode.automatic(snapshot) ? label
                        : label.append(" +" + (lightning ? table.lightningPower() : table.penalty()));
            }
            case CLEAR_SELECTION -> Component.translatable("gui.pekora_game_plat.color_cards.btn_clear");
            case CLOSE_SETTLEMENT -> Component.translatable("gui.pekora_game_plat.color_cards.close_settlement");
            case RESUME_MATCH -> Component.translatable("gui.pekora_game_plat.color_cards.btn_resume");
            case YIELD_SEAT, CLEAR_MATCH, TAKE_OVER_SEAT, CONFIRM_MANAGE, CANCEL_MANAGE ->
                    manageLabel(button, "");
        };
    }

    static Component manageLabel(Button button, String seat) {
        return switch (button.kind()) {
            case YIELD_SEAT -> Component.translatable("gui.pekora_game_plat.color_cards.btn_yield");
            case CLEAR_MATCH -> Component.translatable("gui.pekora_game_plat.color_cards.btn_clear_match");
            case TAKE_OVER_SEAT -> Component.translatable("gui.pekora_game_plat.color_cards.btn_takeover",
                    seat);
            case CONFIRM_MANAGE -> Component.translatable("gui.pekora_game_plat.color_cards.btn_confirm");
            case CANCEL_MANAGE -> Component.translatable("gui.pekora_game_plat.color_cards.btn_cancel");
            default -> throw new IllegalArgumentException("Not a management button");
        };
    }
}
