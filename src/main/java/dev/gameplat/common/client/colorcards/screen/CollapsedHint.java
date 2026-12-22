package dev.gameplat.common.client.colorcards.screen;

import dev.gameplat.common.client.ClientColorCards;
import dev.gameplat.common.client.colorcards.input.CardInputMode;
import dev.gameplat.common.client.ui.UiFrame;
import dev.gameplat.common.game.colorcards.view.ColorCardsSnapshot;
import dev.gameplat.common.world.seat.SeatEntity;
import dev.gameplat.common.world.table.TableSeats;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;

import static dev.gameplat.common.client.colorcards.screen.ScreenStyle.*;

public final class CollapsedHint {
    private CollapsedHint() {}

    record Bounds(int left, int top, int width, int bottom) {}

    static Bounds bounds(int width, int height, int textWidth, int lineHeight) {
        // 原版物品名、下座提示和状态栏占用快捷栏上方的空间。
        int boxWidth = Math.min(textWidth + 12, width - 8);
        int bottom = height - 74;
        return new Bounds((width - boxWidth) / 2, bottom - lineHeight - 10, boxWidth, bottom);
    }

    public static void draw(GuiGraphics g, ColorCardsSnapshot snapshot) {
        var mc = Minecraft.getInstance();
        if (!mc.isWindowActive() || mc.level == null || mc.player == null
                || !(mc.player.getVehicle() instanceof SeatEntity seat) || seat.isRemoved()) return;
        if (!CardInputMode.showCollapsedHint(snapshot, mc.player.getUUID())) return;
        // 座椅的 table 引用仅在服务端绑定，客户端按椅子朝向核实桌心。
        if (TableSeats.ownerOf(mc.level, seat.chairPosition()).filter(snapshot.center()::equals).isEmpty()) return;
        var progress = ClientColorCards.progress(Util.getMillis()).orElse(null);
        if (progress == null || progress.remainingMillis() == 0) return;
        var text = Component.translatable("gui.pekora_game_plat.color_cards.collapsed_turn");
        var box = bounds(g.guiWidth(), g.guiHeight(), mc.font.width(text), mc.font.lineHeight);
        int left = box.left();
        int bottom = box.bottom();
        int tint = progress.tint();
        UiFrame.COCOA.draw(g, left, box.top(), box.width(), bottom - box.top());
        var label = mc.font.substrByWidth(text, box.width() - 12);
        g.drawString(mc.font, label.getString(), left + 6, box.top() + 4, TEXT_MAIN);
        g.fill(left, bottom - 2, left + Math.max(1, Math.round(box.width() * progress.fraction())), bottom, tint);
    }
}
