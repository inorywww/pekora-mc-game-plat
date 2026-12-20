package dev.gameplat.common.client.colorcards.screen;

import dev.gameplat.common.client.colorcards.card.CardFaceRenderer;
import dev.gameplat.common.client.colorcards.hand.HandSelection;
import dev.gameplat.common.client.colorcards.screen.ColorCardsUiLayout.Button;
import dev.gameplat.common.client.colorcards.screen.ColorCardsUiLayout.ButtonKind;
import dev.gameplat.common.game.colorcards.view.ColorCardsSnapshot;
import dev.gameplat.common.game.colorcards.view.ColorCardsSnapshot.SeatEntry;
import dev.gameplat.common.game.colorcards.view.ColorCardsSnapshot.SeatStatus;
import dev.gameplat.engine.games.colorcards.card.CardColor;
import dev.gameplat.engine.games.colorcards.rules.PlaySelection;
import dev.gameplat.engine.games.colorcards.view.ColorCardsView.Action;
import dev.gameplat.engine.games.colorcards.view.ColorCardsView.Table;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;

import java.util.Set;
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
        } else if (button.kind() == ButtonKind.CHOOSE_COLOR && button.color().isPresent()) {
            bg = CardFaceRenderer.fillColor(button.color().get());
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

    static Component decisionHint(ColorCardsSnapshot snapshot, Table table, HandSelection.Preview preview) {
        var actions = snapshot.personal().flatMap(p -> p.decision()).map(d -> d.actions()).orElse(Set.of());
        if (actions.contains(Action.CHOOSE_COLOR)) {
            return Component.translatable("gui.pekora_game_plat.color_cards.hint_choose_color");
        }
        if (actions.contains(Action.ACCEPT_LIGHTNING)) {
            return Component.translatable("gui.pekora_game_plat.color_cards.hint_lightning", table.lightningPower());
        }
        if (actions.contains(Action.ACCEPT_PENALTY)) {
            return Component.translatable("gui.pekora_game_plat.color_cards.hint_penalty", table.penalty());
        }
        if (actions.contains(Action.PASS_BONUS)) {
            return Component.translatable("gui.pekora_game_plat.color_cards.hint_bonus");
        }
        if (preview.status() == PlaySelection.Status.NEEDS_THIRD) {
            return Component.translatable("gui.pekora_game_plat.color_cards.hint_needs_third");
        }
        if (preview.status() == PlaySelection.Status.INVALID_COMBINATION
                || preview.status() == PlaySelection.Status.NO_COMPLETION) {
            return Component.translatable("gui.pekora_game_plat.color_cards.hint_invalid_combo");
        }
        if (preview.canSubmit() && preview.finalCard().isPresent()) {
            return Component.translatable("gui.pekora_game_plat.color_cards.hint_ready_play",
                    preview.selected().size(), CardFaceRenderer.centerLabel(preview.finalCard().get()));
        }
        if (!actions.contains(Action.DRAW)) {
            return Component.translatable("gui.pekora_game_plat.color_cards.hint_select_no_draw");
        }
        return Component.translatable("gui.pekora_game_plat.color_cards.hint_select");
    }

    static Component buttonLabel(Button button, ColorCardsSnapshot snapshot, Table table) {
        return switch (button.kind()) {
            case CONFIRM_PLAY -> Component.translatable("gui.pekora_game_plat.color_cards.btn_play");
            case DRAW -> Component.translatable("gui.pekora_game_plat.color_cards.btn_draw");
            case PASS_BONUS -> Component.translatable("gui.pekora_game_plat.color_cards.btn_pass_bonus");
            case ACCEPT_LIGHTNING -> Component.translatable("gui.pekora_game_plat.color_cards.btn_accept_lightning",
                    table.lightningPower());
            case ACCEPT_PENALTY -> Component.translatable("gui.pekora_game_plat.color_cards.btn_accept_penalty",
                    table.penalty());
            case CLEAR_SELECTION -> Component.translatable("gui.pekora_game_plat.color_cards.btn_clear");
            case CHOOSE_COLOR -> colorName(button.color().orElse(CardColor.RED));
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

    static Component colorName(CardColor color) {
        return Component.translatable(switch (color) {
            case RED -> "gui.pekora_game_plat.color_cards.color_red";
            case YELLOW -> "gui.pekora_game_plat.color_cards.color_yellow";
            case BLUE -> "gui.pekora_game_plat.color_cards.color_blue";
            case GREEN -> "gui.pekora_game_plat.color_cards.color_green";
            case NONE -> "gui.pekora_game_plat.color_cards.color_any";
        });
    }

    static int colorTint(CardColor color) {
        return switch (color) {
            case RED -> 0xFFFF8686;
            case YELLOW -> 0xFFFFDF73;
            case BLUE -> 0xFF7CB8FF;
            case GREEN -> 0xFF7CE895;
            case NONE -> TEXT_GOLD;
        };
    }

    static String formatSeatEntry(SeatEntry entry) {
        String base = entry.status() == SeatStatus.VACANT
                ? Component.translatable("gui.pekora_game_plat.color_cards.seat_vacant").getString()
                : entry.name();
        return switch (entry.status()) {
            case SEATED, VACANT -> base;
            case AWAY -> base + "(" + Component.translatable("gui.pekora_game_plat.color_cards.status_away").getString() + ")";
            case OFFLINE -> base + "(" + Component.translatable("gui.pekora_game_plat.color_cards.status_offline").getString() + ")";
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

    static String seatName(ColorCardsSnapshot snapshot, int seat) {
        return seatDisplayName(snapshot, seat);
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
