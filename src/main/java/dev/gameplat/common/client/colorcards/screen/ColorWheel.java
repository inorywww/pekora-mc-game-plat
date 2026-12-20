package dev.gameplat.common.client.colorcards.screen;

import dev.gameplat.common.client.colorcards.card.CardFaceRenderer;
import dev.gameplat.common.client.colorcards.hand.HandArea.Wheel;
import dev.gameplat.engine.games.colorcards.card.CardColor;
import dev.gameplat.common.game.colorcards.view.ColorCardsSnapshot;
import dev.gameplat.engine.games.colorcards.view.ColorCardsView.Action;
import dev.gameplat.engine.games.colorcards.view.ColorCardsView.Decision;
import net.minecraft.client.gui.GuiGraphics;

import java.util.List;
import java.util.Optional;

import static dev.gameplat.engine.games.colorcards.card.CardColor.*;

/** 扇区的内缘、分隔线和外缘共用同一套 GUI 坐标。 */
final class ColorWheel {
    private static final List<CardColor> COLORS = List.of(RED, YELLOW, BLUE, GREEN);

    private ColorWheel() {}

    // 等待服务端选色令牌，选中手里的万能牌时还不能选色。
    static Optional<Decision> decision(ColorCardsSnapshot snapshot) {
        return snapshot.personal().flatMap(me -> me.decision().filter(d ->
                d.actions().contains(Action.CHOOSE_COLOR) && d.token().seat() == me.seat()
                        && d.token().roundId().equals(snapshot.roundId())
                        && snapshot.table().filter(t -> !t.paused() && t.actingSeat() == me.seat()).isPresent()));
    }

    static Optional<CardColor> choice(Wheel wheel, Decision decision, double x, double y) {
        return hit(wheel, x, y).filter(decision.colorChoices()::contains);
    }

    static int inner(Wheel wheel) {
        return Math.max(3, wheel.radius() / 3);
    }

    static int outer(Wheel wheel, boolean hovered) {
        return wheel.radius() + (hovered ? 3 : 0);
    }

    static Optional<CardColor> hit(Wheel wheel, double mouseX, double mouseY) {
        double x = mouseX - wheel.x(), y = mouseY - wheel.y();
        double squared = x * x + y * y;
        int inner = inner(wheel);
        if (Math.abs(x) < 1 || Math.abs(y) < 1 || squared < inner * inner
                || squared >= wheel.radius() * wheel.radius()) return Optional.empty();
        return Optional.of(y < 0 ? (x < 0 ? RED : YELLOW) : (x < 0 ? BLUE : GREEN));
    }

    static void draw(GuiGraphics g, Wheel wheel, List<CardColor> choices, int mouseX, int mouseY, boolean enabled) {
        var hovered = enabled ? hit(wheel, mouseX, mouseY).orElse(NONE) : NONE;
        g.drawManaged(() -> {
            for (var color : COLORS) {
                boolean active = enabled && choices.contains(color);
                boolean hot = active && color == hovered;
                int dx = color == RED || color == BLUE ? -1 : 1;
                int dy = color == RED || color == YELLOW ? -1 : 1;
                int radius = outer(wheel, hot);
                int hole = inner(wheel);
                wedge(g, wheel, dx, dy, radius, hole, hot ? 0xFFFFEDAE : 0xFF2E261F);
                wedge(g, wheel, dx, dy, radius - 1, hole + 1, CardFaceRenderer.fillColor(color));
                if (!active || hot) wedge(g, wheel, dx, dy, radius - 1, hole + 1, hot ? 0x42FFFFFF : 0x90000000);
                int d = (radius + hole) / 3;
                symbol(g, color, wheel.x() + dx * d, wheel.y() + dy * d, Math.min(5, radius / 7));
            }
        });
    }

    // 以像素中心逐行填充四分之一圆环，避免依赖贴图或系统字体中的图形符号。
    private static void wedge(GuiGraphics g, Wheel w, int dx, int dy, int r, int hole, int color) {
        for (int row = 1; row < r; row++) {
            double y2 = (row + .5) * (row + .5);
            int start = Math.max(1, (int) Math.round(Math.sqrt(Math.max(0, hole * hole - y2))));
            int end = (int) Math.round(Math.sqrt(r * r - y2));
            if (start >= end) continue;
            int y = w.y() + (dy < 0 ? -row - 1 : row);
            g.fill(w.x() + dx * start, y, w.x() + dx * end, y + 1, color);
        }
    }

    private static void symbol(GuiGraphics g, CardColor color, int x, int y, int size) {
        for (int i = -size; i <= size; i++) {
            int half = switch (color) {
                case RED -> size - Math.abs(i);
                case YELLOW -> (size + i) / 2;
                case BLUE -> (int) Math.sqrt(size * size - i * i);
                case GREEN -> size;
                default -> 0;
            };
            g.fill(x - half, y + i, x + half + 1, y + i + 1, color == YELLOW ? 0xFF392D1C : 0xFFFFF9EB);
        }
    }
}
