package dev.gameplat.common.client.doudizhu;

import dev.gameplat.common.client.computer.ComputerPortrait;
import dev.gameplat.common.client.computer.MaidPortrait;
import dev.gameplat.common.client.PlayerPortrait;
import dev.gameplat.common.client.doudizhu.animation.TableAnimation;
import dev.gameplat.common.client.ring.RingFace;
import dev.gameplat.common.client.ring.RingFlow;
import dev.gameplat.common.client.ring.RingLayout;
import dev.gameplat.common.client.ring.RingTimer;
import dev.gameplat.common.client.ring.RingTrack;
import dev.gameplat.common.client.ui.UiFrame;
import dev.gameplat.common.client.ui.UiIcon;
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
import java.util.Optional;
import java.util.UUID;
import java.util.function.Function;

import static dev.gameplat.common.client.doudizhu.MatchHud.*;

/** 自己在下方，下家在右上方。人数固定为三人，空椅不占圆环位置。 */
final class SeatRing {
    // 等待 HUD 和操作界面共用时钟。只缓存箭头位置，局号变化时自动归零。
    private static final RingFlow FLOW = new RingFlow();

    private SeatRing() {}

    static void draw(GuiGraphics g, Font font, DoudizhuView view, SeatDisplay display,
                     int mouseX, int mouseY, TableAnimation frame, long now) {
        var board = display.board();
        int self = display.seats().get(0).id();
        var layout = display.layout();
        layout.draw(g, () -> {
            var step = FLOW.sample(board.roundId(), false, board.paused(), now);
            RingTrack.draw(g, layout, step.arrows(), false);
            for (int i = 0; i < display.seats().size(); i++) {
                drawSeat(g, font, view, display, display.seats().get(i), layout.slots().get(i), frame);
            }
            if (board.paused()) RingTrack.pause(g, font, layout.center(), display.attendance());
            else display.centerAmount().ifPresent(value -> score(g, font, layout, value, pulse(frame),
                    SeatDisplay.atCap(board, self)));
        });
        int hovered = display.hovered(mouseX, mouseY);
        if (hovered >= 0) {
            var seat = display.seats().get(hovered);
            var tips = new ArrayList<Component>();
            var label = Component.literal(name(seat));
            if (seat.id() == self) label.append(" (").append(text("self")).append(")");
            label.append(" ").append(role(board, seat.id()));
            if (display.locked(seat)) label.append(" ").append(text("chosen"));
            else if (seat.doubled() > 0 && !"DOUBLE".equals(board.phase())) label.append(" ×" + seat.doubled());
            tips.add(label);
            for (var other : display.breakdown(hovered)) {
                SeatDisplay.amount(board, other.id()).ifPresent(value ->
                        tips.add(Component.literal(name(other) + "  " + amount(board, other.id(), value))));
            }
            g.renderComponentTooltip(font, tips, mouseX, mouseY);
        }
    }

    private static void drawSeat(GuiGraphics g, Font font, DoudizhuView view, SeatDisplay display,
                                 Seat seat, RingLayout.Slot slot, TableAnimation frame) {
        int size = display.layout().faceSize(), x = slot.x() - size / 2, y = slot.y() - size / 2;
        if (display.active(seat)) RingTrack.highlight(g, slot.x(), slot.y(), size);
        RingFace.frame(g, slot, size);
        portrait(g, font, view, seat, x, y, size);
        if (seat.managedPlayer().isPresent()) RingFace.managed(g, font, display.layout(), slot);
        else if (!"SEATED".equals(seat.presence())) RingFace.status(g, font, slot, size, text(seat.presence()));
        float timer = display.outerTimer(seat);
        if (timer > 0) {
            RingTimer.drawOuter(g, display.layout(), slot, timer, display.board().seconds() * 1000L);
        }
        int count = frame.arrived(seat.count());
        int alert = countColor(seat.count());
        if (seat.count() == 1 || seat.count() == 2) g.renderOutline(x, y, size, size, alert);
        RingFace.count(g, font, slot, size, count, alert);
        // 身份在左上，已锁定在右上。加倍揭晓前只标是否选择。
        badge(g, font, display.board(), seat, x - 7, y - (slot.local() ? 2 : 7), 12);
        if (display.locked(seat) && !UiIcon.READY.draw(g, x + size - 4, y - 6, 10)) {
            g.drawString(font, "✔", x + size - 4, y - 6, 0xFF99F5E5);
        }
    }

    static int countColor(int count) {
        return switch (count) {
            case 1 -> 0xFFFF784A;
            case 2 -> 0xFFFFDA86;
            default -> 0xFFFFF1D8;
        };
    }

    private static void score(GuiGraphics g, Font font, RingLayout layout, int value, float pulse, boolean capped) {
        int mid = layout.center();
        String label = "±" + value;
        // 最小圆环也给两侧头像的余牌角标留出空隙。
        float scale = Math.min(pulse, (layout.radius() - 2f) / Math.max(1, font.width(label)));
        g.pose().pushPose();
        g.pose().translate(mid, capped ? mid + 1 : mid - font.lineHeight / 2, 0);
        g.pose().scale(scale, scale, 1);
        g.drawCenteredString(font, label, 0, 0, UiText.HONEY);
        g.pose().popPose();
        if (capped) g.drawCenteredString(font, text("cap"), mid, mid + 11, UiText.CREAM);
    }

    static String amount(DoudizhuBoard board, int id, int value) {
        return "±" + value + (SeatDisplay.atCap(board, id) ? " " + text("cap").getString() : "");
    }

    static Optional<UUID> player(Seat seat, Function<String, UUID> lookup) {
        if (seat.maid()) return Optional.empty();
        if (seat.managedPlayer().isPresent()) return seat.managedPlayer();
        if (seat.name().isBlank() || "VACANT".equals(seat.presence())) return Optional.empty();
        return Optional.ofNullable(lookup.apply(seat.name()));
    }

    static void portrait(GuiGraphics g, Font font, DoudizhuView view, Seat seat, int x, int y, int size) {
        if (seat.maid()) {
            var maid = view.maidId(seat);
            if (maid.isPresent()) MaidPortrait.draw(g, font, view.board().center(), maid.get(), x, y, size);
            else MaidPortrait.draw(g, font, x, y, size);
            return;
        }
        if (seat.managedPlayer().isEmpty() && ComputerPortrait.draw(g, seat.name(), x, y, size)) return;
        var connection = Minecraft.getInstance().getConnection();
        var player = player(seat, name -> {
            var info = connection == null ? null : connection.getPlayerInfo(name);
            return info == null ? null : info.getProfile().getId();
        });
        if (player.isPresent()) {
            PlayerPortrait.draw(g, player.get(), x, y, size);
        } else {
            UiFrame.WOOD.draw(g, x, y, size, size);
            g.drawCenteredString(font, Integer.toString(seat.chair() + 1), x + size / 2, y + size / 2 - 4, UiText.CREAM);
        }
    }

    static String roleIcon(DoudizhuBoard board, Seat seat) {
        if (board.landlord() < 0) return "";
        return board.landlord() == seat.id() ? "crown" : "wheat";
    }

    static void badge(GuiGraphics g, Font font, DoudizhuBoard board, Seat seat, int x, int y) {
        badge(g, font, board, seat, x, y, 16);
    }

    private static void badge(GuiGraphics g, Font font, DoudizhuBoard board, Seat seat, int x, int y, int size) {
        String icon = roleIcon(board, seat);
        if (icon.isEmpty()) return;
        var id = ResourceLocation.tryBuild(GamePlat.MOD_ID, "textures/gui/doudizhu/" + icon + ".png");
        var texture = UiTexture.resolve(key -> Minecraft.getInstance().getResourceManager().getResource(key).isPresent(), id);
        if (texture.isPresent()) g.blit(texture.get(), x, y, 0, 0, size, size, size, size);
        else {
            String label = role(board, seat.id()).getString();
            if (!label.isEmpty()) g.drawCenteredString(font, label.substring(0, label.offsetByCodePoints(0, 1)),
                    x + size / 2, y + (size - font.lineHeight) / 2, UiText.HONEY);
        }
    }
}
