package dev.gameplat.common.client.colorcards.screen;

import dev.gameplat.common.client.ClientColorCards;
import dev.gameplat.common.client.colorcards.input.CardInputMode;
import dev.gameplat.common.game.colorcards.view.ColorCardsSnapshot;
import dev.gameplat.common.world.seat.SeatEntity;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;

import static dev.gameplat.common.client.colorcards.screen.ScreenStyle.*;

public final class CollapsedHint {
    private CollapsedHint() {}

    public static void draw(GuiGraphics g, ColorCardsSnapshot snapshot) {
        var mc = Minecraft.getInstance();
        if (mc.player == null || !(mc.player.getVehicle() instanceof SeatEntity)) return;
        if (!CardInputMode.showCollapsedHint(snapshot, mc.player.getUUID())) return;
        var progress = ClientColorCards.progress(Util.getMillis()).orElse(null);
        if (progress == null || progress.remainingMillis() == 0) return;
        var text = Component.translatable("gui.pekora_game_plat.color_cards.collapsed_turn");
        int width = mc.font.width(text) + 12;
        int bottom = 8 + mc.font.lineHeight + 12;
        int tint = progress.remainingMillis() <= 5000 ? TEXT_DANGER : TEXT_GOLD;
        g.fill(8, 8, 8 + width, bottom, BG_DARK);
        g.drawString(mc.font, text, 14, 13, TEXT_MAIN);
        g.fill(8, bottom - 2, 8 + Math.max(1, Math.round(width * progress.fraction())), bottom, tint);
    }
}
