package dev.gameplat.common.client.colorcards.ring;

import dev.gameplat.common.client.colorcards.card.CardFaceRenderer;
import dev.gameplat.common.client.colorcards.tabletop.scene.TabletopScene;
import dev.gameplat.common.client.colorcards.tabletop.scene.TabletopScene.PenaltyEffect;
import dev.gameplat.common.client.colorcards.tabletop.scene.TabletopScene.PenaltyMotion;
import dev.gameplat.common.client.ring.RingLayout;
import dev.gameplat.engine.games.colorcards.card.CardColor;
import dev.gameplat.engine.games.colorcards.view.ColorCardsView.Table;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;

import java.util.Optional;

/** 头像旁的普通惩罚与牌摞同拍换色、换席。不拿最新快照覆盖正在播放的反制。 */
record RingPenalty(int seat, int amount, CardColor color, float opacity) {
    private static final RingPenalty NONE = new RingPenalty(-1, 0, CardColor.NONE, 0);

    static RingPenalty from(Table table, Optional<TabletopScene> scene) {
        var spin = table.wheel().filter(w -> w.stage().spinning());
        if (spin.isPresent()) return new RingPenalty(spin.get().target(), 0, CardColor.YELLOW, 1);
        if (scene.isPresent()) return projected(scene.get());
        if (table.penalty() == 0) return NONE;
        return new RingPenalty(table.actingSeat(), table.penalty(), table.colors().current(),
                table.lightningHit() ? .38f : 1);
    }

    static RingPenalty projected(TabletopScene scene) {
        var moving = scene.penaltyEffect().orElse(null);
        if (moving == null) {
            var turn = scene.indicators();
            if (turn.penalty() == 0) return NONE;
            return new RingPenalty(turn.penaltySeat(), turn.penalty(), turn.penaltyColor(), scene.penaltyOpacity());
        }
        if (moving.motion() == PenaltyMotion.SNAP && moving.progress() >= PenaltyEffect.BREAK) return NONE;
        int chair = switch (moving.motion()) {
            case PRESS, SNAP -> moving.sourceChair();
            case STACK, PASS -> moving.progress() < PenaltyEffect.IMPACT ? moving.sourceChair() : moving.targetChair();
            case REFLECT, LAUNCH -> moving.targetChair();
        };
        for (var hand : scene.hands()) {
            if (hand.chairIndex() == chair) {
                return new RingPenalty(hand.seat(), moving.shownAmount(), moving.shownColor(), 1);
            }
        }
        return NONE;
    }

    // 优先贴在左侧，最左席向内让。上下避开闪电与余牌，左右各给外圈计时留足空间。
    int left(RingLayout layout, RingLayout.Slot slot, int width) {
        int gap = layout.faceSize() / 2 + 8;
        return slot.x() - gap - width >= 2 ? slot.x() - gap - width : slot.x() + gap;
    }

    // 大桌横贴数字会遮住相邻斜位。将数字收进圆环，沿目标席方向偏移。
    static int inset(RingLayout layout, int axis, int extent) {
        int available = layout.radius() * 3 / 4 - layout.faceSize() / 2 - 6;
        int limit = Math.max(0, available - (extent + 1) / 2);
        return layout.center() + Math.round((axis - layout.center()) * (float) limit / layout.radius()) - extent / 2;
    }

    static int top(RingLayout layout, RingLayout.Slot slot, int height, boolean preview) {
        if (!layout.dense()) return slot.y() - height / 2;
        // 本人反制时，预览落在圆心下方。当前罚牌数临时放到上半圈。
        return preview ? layout.center() - height - 2 : inset(layout, slot.y(), height);
    }

    void draw(GuiGraphics g, Font font, RingLayout layout, RingLayout.Slot slot, boolean preview) {
        String label = amount == 0 ? "+?" : "+" + amount;
        int w = font.width(label) + 6, h = font.lineHeight + 4;
        int x = layout.dense() ? inset(layout, slot.x(), w) : left(layout, slot, w);
        int y = top(layout, slot, h, preview);
        int alpha = Math.round(255 * opacity) << 24;
        g.fill(x, y, x + w, y + h, alpha | 0x3D2323);
        g.renderOutline(x, y, w, h, alpha | (CardFaceRenderer.fillColor(color) & 0xFFFFFF));
        g.drawString(font, label, x + 3, y + 3, alpha | 0xFFF0C2, false);
    }
}
