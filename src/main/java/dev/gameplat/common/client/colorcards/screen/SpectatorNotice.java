package dev.gameplat.common.client.colorcards.screen;

import dev.gameplat.common.client.ClientTabletops;
import dev.gameplat.common.client.ui.UiMotion;
import dev.gameplat.common.game.colorcards.network.update.SpectatorResult;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;

/** 提示独立于牌局界面。打开容器时照常计时，不阻止任何输入。 */
public record SpectatorNotice(SpectatorResult result, long started) {
    public float opacity(long now) {
        return Math.min(1f, Math.max(0f, (started + 3000 - now) / 500f));
    }

    public boolean valid(Minecraft mc) {
        return mc.level != null && mc.player != null && mc.player.isAlive()
                && result.dimension().equals(mc.level.dimension().location())
                && result.center().closerToCenterThan(mc.player.position(), 8)
                && ClientTabletops.at(result.dimension(), result.center())
                .filter(t -> t.tableId().equals(result.tableId()) && t.roundId().equals(result.roundId())).isPresent();
    }

    public void draw(GuiGraphics graphics, Minecraft mc, long now) {
        var text = result.winner()
                .map(name -> Component.translatable("gui.pekora_game_plat.color_cards.watch_win", name))
                .orElseGet(() -> Component.translatable("gui.pekora_game_plat.color_cards.outcome_draw"));
        UiMotion.fade(graphics, opacity(now), 0, () ->
                graphics.drawCenteredString(mc.font, text, graphics.guiWidth() / 2, graphics.guiHeight() / 4, 0xFFF1C4));
    }
}
