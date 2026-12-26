package dev.gameplat.common.client.colorcards.ring;

import dev.gameplat.common.client.computer.ComputerPortrait;
import dev.gameplat.common.client.computer.MaidPortrait;
import dev.gameplat.common.client.PlayerPortrait;
import dev.gameplat.common.client.ring.RingFace;
import dev.gameplat.common.client.ring.RingLayout;
import dev.gameplat.common.game.colorcards.view.ColorCardsSnapshot.SeatEntry;
import dev.gameplat.common.game.colorcards.view.ColorCardsSnapshot.SeatStatus;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;

import java.util.Optional;
import java.util.UUID;

record RingPortrait(Optional<UUID> player, SeatStatus status, String name, boolean maid) {
    static RingPortrait from(SeatEntry entry) {
        if (entry.status() == SeatStatus.VACANT || entry.playerId().isEmpty()) {
            return new RingPortrait(Optional.empty(), SeatStatus.VACANT, "", false);
        }
        return new RingPortrait(entry.maid() ? Optional.empty() : entry.playerId(), entry.status(), entry.name(), entry.maid());
    }

    void draw(GuiGraphics g, Font font, RingLayout layout, RingLayout.Slot slot) {
        int size = layout.faceSize();
        int x = slot.x() - size / 2, y = slot.y() - size / 2;
        RingFace.frame(g, slot, size);
        if (maid) {
            MaidPortrait.draw(g, font, x, y, size);
        } else if (status == SeatStatus.MANAGED || !ComputerPortrait.draw(g, name, x, y, size)) {
            player.ifPresent(id -> PlayerPortrait.draw(g, id, x, y, size));
        }
        if (status == SeatStatus.MANAGED) {
            RingFace.managed(g, font, layout, slot);
        } else if (status != SeatStatus.SEATED) {
            var label = Component.translatable("gui.pekora_game_plat.color_cards." + switch (status) {
                case AWAY -> "status_away";
                case OFFLINE -> "status_offline";
                default -> "seat_vacant";
            });
            RingFace.status(g, font, slot, size, label);
        }
    }
}
