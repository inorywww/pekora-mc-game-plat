package dev.gameplat.common.client.colorcards.screen;

import dev.gameplat.common.client.ClientColorCards;
import dev.gameplat.common.client.colorcards.card.HandTray;
import dev.gameplat.common.client.colorcards.hand.HandSelection;
import dev.gameplat.common.client.colorcards.ring.TurnRing;
import dev.gameplat.common.game.colorcards.view.ColorCardsSnapshot;
import dev.gameplat.common.world.seat.SeatEntity;
import dev.gameplat.common.world.table.TableSeats;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;

/** 同一席位的 HUD 和操作界面共用分页与动画，等待层只绘制，不绑定输入。 */
public final class MatchDisplay {
    final TurnRing ring = new TurnRing();
    final HandSelection selection = new HandSelection();
    final HandPanel hand = new HandPanel();
    final CloverMotion clover = new CloverMotion();

    // 客户端乘坐实体没有服务端的桌引用，按实际椅位和朝向核实桌心。
    public static boolean mountedHere(Minecraft mc, ColorCardsSnapshot view) {
        return mc.player != null && mc.level != null && mc.player.getVehicle() instanceof SeatEntity seat
                && !seat.isRemoved() && TableSeats.ownerOf(mc.level, seat.chairPosition()).filter(view.center()::equals).isPresent();
    }

    public void sync(@javax.annotation.Nullable ColorCardsSnapshot view, boolean sameSeat) {
        if (!sameSeat) hand.reset();
        clover.sync(view, sameSeat);
        selection.sync(view);
    }

    /** 世界层落点避开上一帧实际可见的托板。分页、缩放、收起和窗口变化均沿用本人的手牌布局。 */
    public float trayTop(int height) {
        var last = hand.presented();
        if (last == null || last.frame().layout().slots().isEmpty()) return 1;
        var layout = last.frame().layout();
        if (height <= 0 || height != layout.pages().area().height()) return 1;
        return (HandTray.top(layout) * last.transform().scale() + last.transform().offsetY()) / height;
    }

    public void drawWaiting(GuiGraphics graphics, Font font, ColorCardsSnapshot view) {
        var preview = selection.evaluate(view);
        var sample = hand.sample(view, preview, graphics.guiWidth(), graphics.guiHeight(), -1, -1, true, true);
        int timerY = sample.frame().layout().pages().area().foldedProgressY(sample.transform());
        ring.draw(graphics, font, view, preview, timerY);
        CurrentCard.draw(graphics, font, view, sample.now());
        if (!ClientColorCards.folded()) {
            clover.drawRelease(graphics, sample.frame().layout().pages().area().wheel(), sample.now());
        }
        hand.draw(graphics, font, sample);
        if (ClientColorCards.folded()) {
            graphics.drawCenteredString(font, Component.translatable("gui.pekora_game_plat.card.restore"),
                    graphics.guiWidth() / 2, Math.max(4, timerY - 4 - font.lineHeight), ScreenStyle.TEXT_MAIN);
        }
    }
}
