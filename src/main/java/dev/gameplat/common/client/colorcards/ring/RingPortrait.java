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
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;

import java.util.Optional;
import java.util.UUID;

public record RingPortrait(Optional<UUID> player, SeatStatus status, String name, Optional<UUID> maidId) {
    public static RingPortrait from(SeatEntry entry) {
        if (entry.status() == SeatStatus.VACANT || entry.playerId().isEmpty()) {
            return new RingPortrait(Optional.empty(), SeatStatus.VACANT, "", Optional.empty());
        }
        // 补位后原女仆 UUID 仍可能是本局参赛标识，必须以当前席位的身份标记决定是否查模型。
        return entry.maid()
                ? new RingPortrait(Optional.empty(), entry.status(), entry.name(), entry.playerId())
                : new RingPortrait(entry.playerId(), entry.status(), entry.name(), Optional.empty());
    }

    boolean maid() {
        return maidId.isPresent();
    }

    public void face(GuiGraphics g, Font font, BlockPos center, int x, int y, int size) {
        if (maid()) {
            MaidPortrait.draw(g, font, center, maidId.orElseThrow(), x, y, size);
        } else if (status == SeatStatus.MANAGED || !ComputerPortrait.draw(g, name, x, y, size)) {
            player.ifPresent(id -> PlayerPortrait.draw(g, id, x, y, size));
        }
    }

    void draw(GuiGraphics g, Font font, BlockPos center, RingLayout layout, RingLayout.Slot slot) {
        int size = layout.faceSize();
        int x = slot.x() - size / 2, y = slot.y() - size / 2;
        RingFace.frame(g, slot, size);
        face(g, font, center, x, y, size);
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
