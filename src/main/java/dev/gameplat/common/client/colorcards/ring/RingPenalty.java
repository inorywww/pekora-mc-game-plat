package dev.gameplat.common.client.colorcards.ring;

import dev.gameplat.common.client.colorcards.card.CardFaceRenderer;
import dev.gameplat.common.client.colorcards.tabletop.scene.TabletopScene;
import dev.gameplat.common.client.colorcards.tabletop.scene.TabletopScene.PenaltyEffect;
import dev.gameplat.common.client.colorcards.tabletop.scene.TabletopScene.PenaltyMotion;
import dev.gameplat.common.client.ring.RingLayout;
import dev.gameplat.engine.games.colorcards.card.CardColor;
import dev.gameplat.engine.games.colorcards.view.ColorCardsView.Table;
import dev.gameplat.engine.games.colorcards.view.PublicWheel;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;

import java.util.Optional;

/** 头像旁的普通惩罚与牌摞同拍换色、换席。不拿最新快照覆盖正在播放的反制。 */
record RingPenalty(int seat, int amount, CardColor color, float opacity) {
    private static final RingPenalty NONE = new RingPenalty(-1, 0, CardColor.NONE, 0);

    static RingPenalty from(Table table, Optional<TabletopScene> scene) {
        var spin = table.wheel().filter(w -> w.stage() == PublicWheel.Stage.SPIN);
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

    void draw(GuiGraphics g, Font font, RingLayout layout, RingLayout.Slot slot) {
        String label = amount == 0 ? "+?" : "+" + amount;
        int w = font.width(label) + 6, h = font.lineHeight + 4;
        int x = left(layout, slot, w), y = slot.y() - h / 2;
        int alpha = Math.round(255 * opacity) << 24;
        g.fill(x, y, x + w, y + h, alpha | 0x3D2323);
        g.renderOutline(x, y, w, h, alpha | (CardFaceRenderer.fillColor(color) & 0xFFFFFF));
        g.drawString(font, label, x + 3, y + 3, alpha | 0xFFF0C2, false);
    }
}
