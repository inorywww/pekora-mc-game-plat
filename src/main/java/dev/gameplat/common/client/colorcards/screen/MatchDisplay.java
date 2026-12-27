package dev.gameplat.common.client.colorcards.screen;

import dev.gameplat.common.client.ClientColorCards;
import dev.gameplat.common.client.colorcards.card.HandTray;
import dev.gameplat.common.client.colorcards.hand.HandSelection;
import dev.gameplat.common.client.colorcards.ring.TurnRing;
import dev.gameplat.common.client.colorcards.tabletop.render.LastCardSeats;
import dev.gameplat.common.client.ring.DecisionBar;
import dev.gameplat.common.game.colorcards.view.ColorCardsSnapshot;
import dev.gameplat.common.game.colorcards.view.ColorCardsTabletop;
import dev.gameplat.common.world.seat.SeatEntity;
import dev.gameplat.common.world.table.TableSeats;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

import java.util.UUID;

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

    /** 个人与公开通道必须同时指向当前参赛席。暂停时允许显示静态余牌，天气另行检查。 */
    public static boolean participating(ColorCardsSnapshot view, ColorCardsTabletop latest,
                                        ResourceLocation dimension, UUID player) {
        // 结算私包可能先于公开桌面抵达，任一通道结束就撤下参赛者提示。
        if (view.settlement().isPresent() || latest.phase() == ColorCardsTabletop.Phase.SETTLED
                || !dimension.equals(view.dimension())
                || !latest.tableId().equals(view.tableId()) || !latest.roundId().equals(view.roundId())
                || view.personal().isEmpty() || view.table().isEmpty()) return false;
        int seat = view.personal().get().seat();
        return latest.hands().stream().anyMatch(h -> h.seat() == seat && h.operator().filter(player::equals).isPresent())
                && view.seats().stream().anyMatch(e -> e.seat() == seat && e.playerId().filter(player::equals).isPresent()
                && e.status() == ColorCardsSnapshot.SeatStatus.SEATED);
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

    static void drawTimer(GuiGraphics graphics, ColorCardsSnapshot view, HandPanel.Sample sample, int bottom) {
        ClientColorCards.progress(sample.now()).flatMap(t -> t.personalBar(view)).ifPresent(bar ->
                bar.draw(graphics, bottom, HandPanel.automaticTop(sample.frame().layout(), sample.transform())));
    }

    public void drawWaiting(GuiGraphics graphics, Font font, ColorCardsSnapshot view, int hudHeight) {
        var preview = selection.evaluate(view);
        int height = graphics.guiHeight();
        int bottom = height - DecisionBar.hudInset(height, hudHeight);
        var sample = hand.sample(view, preview, graphics.guiWidth(), height, -1, -1, true, true,
                bottom - DecisionBar.CLEARANCE);
        ring.draw(graphics, font, view, preview);
        drawTimer(graphics, view, sample, bottom);
        var topCards = CurrentCard.draw(graphics, font, view, sample.now());
        if (!ClientColorCards.folded()) {
            clover.drawRelease(graphics, sample.frame().layout().pages().area().wheel(), sample.now());
        }
        hand.draw(graphics, font, sample);
        int safe = HandPanel.automaticTop(sample.frame().layout(), sample.transform())
                - (ClientColorCards.folded() ? 22 : DecisionBar.CLEARANCE);
        LastCardSeats.notices(graphics, font, view, safe, topCards, sample.now());
        if (ClientColorCards.folded()) {
            int top = HandPanel.automaticTop(sample.frame().layout(), sample.transform());
            graphics.drawCenteredString(font, Component.translatable("gui.pekora_game_plat.card.restore"),
                    graphics.guiWidth() / 2, Math.max(4, top - 10 - font.lineHeight), ScreenStyle.TEXT_MAIN);
        }
    }
}
