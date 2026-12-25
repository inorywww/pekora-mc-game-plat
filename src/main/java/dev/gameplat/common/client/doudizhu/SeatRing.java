package dev.gameplat.common.client.doudizhu;

import dev.gameplat.common.client.PlayerPortrait;
import dev.gameplat.common.client.ui.UiFrame;
import dev.gameplat.common.client.ui.UiText;
import dev.gameplat.common.client.ui.UiTexture;
import dev.gameplat.common.game.doudizhu.network.DoudizhuBoard;
import dev.gameplat.common.game.doudizhu.network.DoudizhuBoard.Seat;
import dev.gameplat.common.game.doudizhu.network.DoudizhuView;
import dev.gameplat.forge.GamePlat;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

import java.util.ArrayList;

import static dev.gameplat.common.client.doudizhu.MatchHud.*;

/** 自己在下方，下家在右上方。人数固定为三人，空椅不占圆环位置。 */
final class SeatRing {
    private static final int[] X = {69, 102, 35};
    private static final int[] Y = {66, 25, 25};
    private static final int ACTIVE = 0xFF99F5E5;

    private SeatRing() {}

    static void draw(GuiGraphics g, Font font, DoudizhuView view, int mouseX, int mouseY, float pulse) {
        var board = view.board();
        var seats = SeatDisplay.relative(board, view.self());
        UiFrame.COCOA.draw(g, 5, 5, 130, 91);
        var tips = new ArrayList<Component>();
        for (int i = 0; i < seats.size(); i++) {
            var s = seats.get(i);
            int x = X[i], y = Y[i];
            int alert = switch (s.count()) {
                case 1 -> 0xFFFF784A;
                case 2 -> 0xFFFFDA86;
                default -> 0xFFA76A3F;
            };
            boolean active = s.acting() && !board.paused();
            circle(g, x, y, 15, active ? ACTIVE : 0xFF341C14);
            circle(g, x, y, 13, alert);
            portrait(g, font, s, x - 9, y - 9, 18);
            badge(g, font, board, s, x - 22, y - 16);
            int countColor = s.count() <= 2 ? alert : UiText.CREAM;
            g.fill(x + 6, y + 2, x + 23, y + 13, 0xEB321F19);
            g.drawCenteredString(font, Integer.toString(s.count()), x + 14, y + 3, countColor);
            if (s.chosen() && s.doubled() < 0) {
                g.drawString(font, "✔", x + 12, y - 10, ACTIVE);
            }
            String status = state(board, s).getString();
            if (status.isEmpty()) status = s.id() == view.self() ? text("self").getString() : name(s);
            g.drawCenteredString(font, UiText.fit(font, status, 54), x, y + 16, active ? ACTIVE : UiText.CREAM);
            if (Math.abs(mouseX - x) <= 23 && Math.abs(mouseY - y) <= 15) {
                tips.add(Component.literal(name(s) + " ").append(role(board, s.id())));
                if (i == 0 && view.self() == board.landlord()) {
                    for (var other : seats) {
                        if (other.id() != view.self()) SeatDisplay.amount(board, other.id()).ifPresent(value ->
                                tips.add(Component.literal(name(other) + "  " + amount(board, other.id(), value))));
                    }
                }
            }
        }
        SeatDisplay.amount(board, view.self()).ifPresent(value -> {
            g.pose().pushPose();
            g.pose().translate(29, 62, 0);
            g.pose().scale(pulse, pulse, 1);
            g.drawCenteredString(font, "±" + value, 0, 0, UiText.HONEY);
            g.pose().popPose();
            if (SeatDisplay.atCap(board, view.self())) {
                g.drawCenteredString(font, text("cap"), 29, 74, UiText.HONEY);
            }
        });
        if (board.seconds() > 0 && !board.paused() && view.actions().isEmpty()) {
            g.drawCenteredString(font, board.seconds() + "s", 112, 64,
                    board.seconds() <= 5 ? 0xFFFF9666 : UiText.CREAM);
        }
        if (!tips.isEmpty()) g.renderComponentTooltip(font, tips, mouseX, mouseY);
    }

    static String amount(DoudizhuBoard board, int id, int value) {
        return "±" + value + (SeatDisplay.atCap(board, id) ? " " + text("cap").getString() : "");
    }

    private static void circle(GuiGraphics g, int cx, int cy, int r, int color) {
        for (int dy = -r; dy <= r; dy++) {
            int half = (int) Math.sqrt(r * r - dy * dy);
            g.fill(cx - half, cy + dy, cx + half + 1, cy + dy + 1, color);
        }
    }

    static void portrait(GuiGraphics g, Font font, Seat seat, int x, int y, int size) {
        var connection = Minecraft.getInstance().getConnection();
        var info = connection == null || seat.name().isBlank() ? null : connection.getPlayerInfo(seat.name());
        if (info != null) {
            PlayerPortrait.draw(g, info.getProfile().getId(), x, y, size);
        } else {
            UiFrame.WOOD.draw(g, x, y, size, size);
            g.drawCenteredString(font, Integer.toString(seat.chair() + 1), x + size / 2, y + size / 2 - 4, UiText.CREAM);
        }
    }

    static void badge(GuiGraphics g, Font font, DoudizhuBoard board, Seat seat, int x, int y) {
        if (board.landlord() < 0) return;
        String icon = board.landlord() == seat.id() ? "crown" : "wheat";
        var id = ResourceLocation.tryBuild(GamePlat.MOD_ID, "textures/gui/doudizhu/" + icon + ".png");
        var texture = UiTexture.resolve(key -> Minecraft.getInstance().getResourceManager().getResource(key).isPresent(), id);
        if (texture.isPresent()) g.blit(texture.get(), x, y, 0, 0, 16, 16, 16, 16);
        else {
            String label = role(board, seat.id()).getString();
            if (!label.isEmpty()) g.drawCenteredString(font, label.substring(0, label.offsetByCodePoints(0, 1)),
                    x + 8, y + 3, UiText.HONEY);
        }
    }
}
