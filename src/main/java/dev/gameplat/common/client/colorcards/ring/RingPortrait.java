package dev.gameplat.common.client.colorcards.ring;

import dev.gameplat.common.client.PlayerPortrait;
import dev.gameplat.common.game.colorcards.view.ColorCardsSnapshot.SeatEntry;
import dev.gameplat.common.game.colorcards.view.ColorCardsSnapshot.SeatStatus;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;

import java.util.Optional;
import java.util.UUID;

record RingPortrait(Optional<UUID> player, SeatStatus status) {
    static RingPortrait from(SeatEntry entry) {
        if (entry.status() == SeatStatus.VACANT || entry.playerId().isEmpty()) {
            return new RingPortrait(Optional.empty(), SeatStatus.VACANT);
        }
        return new RingPortrait(entry.playerId(), entry.status());
    }

    void draw(GuiGraphics g, Font font, RingLayout.Slot slot, int size) {
        int x = slot.x() - size / 2, y = slot.y() - size / 2;
        // 只占头像外一格，外侧两格留给行动高亮，内侧留给报单。
        g.fill(x - 1, y - 1, x + size + 1, y + size + 1, 0xFF92532C);
        g.fill(x - 1, y - 1, x + size + 1, y, 0xFFFFD391);
        g.fill(x - 1, y, x, y + size, 0xFFE6AA62);
        player.ifPresent(id -> PlayerPortrait.draw(g, id, x, y, size));
        if (status != SeatStatus.SEATED) {
            g.fill(x, y, x + size, y + size, 0xD0474544);
            var label = Component.translatable("gui.pekora_game_plat.color_cards." + switch (status) {
                case AWAY -> "status_away";
                case OFFLINE -> "status_offline";
                default -> "seat_vacant";
            });
            float scale = Math.min(1f, (size + 6f) / Math.max(1, font.width(label)));
            g.pose().pushPose();
            g.pose().translate(slot.x(), slot.y() - 2, 0);
            g.pose().scale(scale, scale, 1);
            g.drawCenteredString(font, label, 0, -font.lineHeight / 2, 0xFFF5F2E8);
            g.pose().popPose();
        }
        if (slot.local()) {
            int top = y + size + 6;
            for (int i = 0; i < 4; i++) {
                g.fill(slot.x() - i, top + i, slot.x() + i + 1, top + i + 1, 0xFFF7F0D8);
            }
        }
    }
}
