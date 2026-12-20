package dev.gameplat.common.client.colorcards.screen;

import dev.gameplat.common.client.colorcards.hand.HandSelection;
import dev.gameplat.common.client.colorcards.screen.ColorCardsUiLayout.Button;
import dev.gameplat.common.client.colorcards.screen.ColorCardsUiLayout.ButtonKind;
import dev.gameplat.common.game.colorcards.view.ColorCardsSnapshot;
import dev.gameplat.common.game.colorcards.view.ColorCardsSnapshot.SeatEntry;
import dev.gameplat.common.game.colorcards.view.ColorCardsSnapshot.SeatStatus;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;

import java.util.Optional;
import java.util.UUID;

final class ScreenStyle {
    private ScreenStyle() {}

    static final int BG_DARK = 0xC81C1A16;
    static final int BORDER_GOLD = 0xFFBE9859;
    static final int TEXT_MAIN = 0xFFF9F1DD;
    static final int TEXT_MUTED = 0xFFC5BFB3;
    static final int TEXT_GOLD = 0xFFFFD484;
    static final int TEXT_GREEN = 0xFFB2EC83;
    static final int TEXT_WARN = 0xFFF5D04C;
    static final int TEXT_DANGER = 0xFFFF6B6B;

    static void drawButton(Font font, GuiGraphics g, Button button, Component label, boolean hovered) {
        int bg;
        if (!button.enabled()) {
            bg = 0x503A3A38;
        } else if (button.kind() == ButtonKind.CONFIRM_PLAY || button.kind() == ButtonKind.CLOSE_SETTLEMENT
                || button.kind() == ButtonKind.RESUME_MATCH || button.kind() == ButtonKind.TAKE_OVER_SEAT
                || button.kind() == ButtonKind.CONFIRM_MANAGE) {
            bg = hovered ? 0xFF5A843E : 0xFF496C32;
        } else if (button.kind() == ButtonKind.ACCEPT_PENALTY || button.kind() == ButtonKind.ACCEPT_LIGHTNING
                || button.kind() == ButtonKind.CLEAR_MATCH || button.kind() == ButtonKind.YIELD_SEAT) {
            bg = hovered ? 0xFF96423A : 0xFF7D342E;
        } else {
            bg = hovered ? 0xFF6B583B : 0xFF54452E;
        }
        g.fill(button.x(), button.y(), button.x() + button.width(), button.y() + button.height(), bg);
        g.fill(button.x(), button.y(), button.x() + button.width(), button.y() + 1,
                hovered && button.enabled() ? 0x80FFFFFF : 0x38FFFFFF);
        g.drawCenteredString(font, label, button.x() + button.width() / 2, button.y() + 6,
                button.enabled() ? TEXT_MAIN : TEXT_MUTED);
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
            case PASS_BONUS -> Component.translatable("gui.pekora_game_plat.color_cards.btn_pass_bonus");
            case ACCEPT_LIGHTNING -> Component.translatable("gui.pekora_game_plat.color_cards.btn_accept_lightning");
            case ACCEPT_PENALTY -> Component.translatable("gui.pekora_game_plat.color_cards.btn_accept_penalty");
            case CLEAR_SELECTION -> Component.translatable("gui.pekora_game_plat.color_cards.btn_clear");
            case CLOSE_SETTLEMENT -> Component.translatable("gui.pekora_game_plat.color_cards.close_settlement");
            case EXIT_SPECTATING -> Component.translatable("gui.pekora_game_plat.color_cards.btn_exit_spectating");
            case RESUME_MATCH -> Component.translatable("gui.pekora_game_plat.color_cards.btn_resume");
            case YIELD_SEAT -> Component.translatable("gui.pekora_game_plat.color_cards.btn_yield");
            case CLEAR_MATCH -> Component.translatable("gui.pekora_game_plat.color_cards.btn_clear_match");
            case TAKE_OVER_SEAT -> Component.translatable("gui.pekora_game_plat.color_cards.btn_takeover",
                    seatDisplayName(snapshot, button.targetSeat()));
            case CONFIRM_MANAGE -> Component.translatable("gui.pekora_game_plat.color_cards.btn_confirm");
            case CANCEL_MANAGE -> Component.translatable("gui.pekora_game_plat.color_cards.btn_cancel");
        };
    }

    static String seatDisplayName(ColorCardsSnapshot snapshot, int seat) {
        for (SeatEntry entry : snapshot.seats()) {
            if (entry.seat() == seat) {
                return entry.status() == SeatStatus.VACANT
                        ? Component.translatable("gui.pekora_game_plat.color_cards.seat_vacant").getString()
                        : entry.name();
            }
        }
        return "#" + seat;
    }

    static String playerName(ColorCardsSnapshot snapshot, UUID playerId) {
        if (playerId == null) {
            return Component.translatable("gui.pekora_game_plat.color_cards.seat_vacant").getString();
        }
        for (SeatEntry entry : snapshot.seats()) {
            if (entry.playerId().filter(playerId::equals).isPresent()) return entry.name();
        }
        return playerId.toString().substring(0, 8);
    }
}
