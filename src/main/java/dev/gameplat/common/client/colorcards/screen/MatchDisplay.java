package dev.gameplat.common.client.colorcards.screen;

import dev.gameplat.common.client.colorcards.hand.HandSelection;
import dev.gameplat.common.client.colorcards.ring.TurnRing;
import dev.gameplat.common.game.colorcards.view.ColorCardsSnapshot;
import dev.gameplat.common.world.seat.SeatEntity;
import dev.gameplat.common.world.table.TableSeats;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;

/** 同一席位的 HUD 和操作界面共用分页与动画，等待层只绘制，不绑定输入。 */
public final class MatchDisplay {
    final TurnRing ring = new TurnRing();
    final HandSelection selection = new HandSelection();
    final HandPanel hand = new HandPanel();

    // 客户端乘坐实体没有服务端的桌引用，按实际椅位和朝向核实桌心。
    public static boolean mountedHere(Minecraft mc, ColorCardsSnapshot view) {
        return mc.player != null && mc.level != null && mc.player.getVehicle() instanceof SeatEntity seat
                && !seat.isRemoved() && TableSeats.ownerOf(mc.level, seat.chairPosition()).filter(view.center()::equals).isPresent();
    }

    public void sync(@javax.annotation.Nullable ColorCardsSnapshot view, boolean sameSeat) {
        if (!sameSeat) hand.reset();
        selection.sync(view);
    }

    public void drawWaiting(GuiGraphics graphics, Font font, ColorCardsSnapshot view) {
        var preview = selection.evaluate(view);
        ring.draw(graphics, font, view, preview);
        if (view.personal().isEmpty()) return;
        var sample = hand.sample(view, preview, graphics.guiWidth(), graphics.guiHeight(), -1, -1, true, true);
        hand.draw(graphics, font, sample);
    }
}
