package dev.gameplat.common.client.colorcards.ring;

import dev.gameplat.common.client.colorcards.card.EffectIcons;
import dev.gameplat.common.client.colorcards.hand.DefensePreview;
import dev.gameplat.common.client.colorcards.hand.HandSelection;
import dev.gameplat.common.client.ring.RingLayout;
import dev.gameplat.common.game.colorcards.view.ColorCardsSnapshot;
import dev.gameplat.engine.games.colorcards.card.CardKind;
import dev.gameplat.engine.games.colorcards.view.ColorCardsView.Action;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;

import java.util.Optional;

/** 仅从本帧私人选择推导，不写入公共快照或圆环的动画轨迹。 */
record RingPreview(CardKind kind, int targetIndex, boolean clockwise, int amount) {
    static Optional<RingPreview> from(ColorCardsSnapshot snapshot, RingSeats seats, HandSelection.Preview play) {
        var personal = snapshot.personal().orElse(null);
        var table = snapshot.table().orElse(null);
        if (personal == null || table == null || table.paused() || !seats.hasLocalSeat()
                || table.actingSeat() != personal.seat() || seats.clockwise().size() < 2
                || play.outcome().winning()) return Optional.empty();
        var defense = DefensePreview.from(snapshot, play);
        if (defense.isPresent()) {
            var result = defense.get();
            if (!result.hasTarget()) return Optional.empty();
            boolean forward = table.clockwise() != (result.effect() == DefensePreview.Effect.REFLECT);
            var kind = play.finalCard().orElse(table.top()).kind();
            return Optional.of(new RingPreview(kind, forward ? 1 : seats.clockwise().size() - 1,
                    forward, result.after().amount()));
        }
        if (!play.canSubmit() || play.selected().size() != 1) return Optional.empty();
        var decision = personal.decision().orElse(null);
        var card = play.selected().get(0);
        if (decision == null
                || (!decision.combinationsAllowed() && !decision.actions().contains(Action.PASS_BONUS))
                || !decision.playable().contains(card)
                || decision.token().seat() != personal.seat() || !decision.token().roundId().equals(snapshot.roundId())) {
            return Optional.empty();
        }
        var kind = card.kind();
        boolean clockwise = table.clockwise() != (kind == CardKind.REVERSE);
        // 本人固定在 0，反向下家在末尾。双人反转只提示方向，不承诺下一行动者。
        int next = clockwise ? 1 : seats.clockwise().size() - 1;
        return switch (kind) {
            case REVERSE, SKIP, LIGHTNING, WHEEL -> Optional.of(new RingPreview(kind, next, clockwise, 0));
            case DRAW_TWO, WILD_DRAW_FOUR -> Optional.of(new RingPreview(kind, next, clockwise,
                    kind == CardKind.DRAW_TWO ? 2 : 4));
            default -> Optional.empty();
        };
    }

    void draw(GuiGraphics g, Font font, RingLayout layout) {
        int mid = layout.center();
        if (kind == CardKind.REVERSE && amount == 0) {
            // 在内圈的上下两侧画新方向，外圈仍按真实方向流动。
            EffectIcons.drawReverse(g, mid, mid, clockwise, 6);
            return;
        }
        var slot = layout.slots().get(targetIndex);
        int size = layout.faceSize() + 6;
        g.renderOutline(slot.x() - size / 2, slot.y() - size / 2, size, size, 0xCAFFBD81);
        int x = (2 * mid + slot.x()) / 3, y = (2 * mid + slot.y()) / 3;
        if (kind == CardKind.LIGHTNING) {
            EffectIcons.drawLightning(g, x - 3, y - 4);
        } else if (kind == CardKind.SKIP && amount == 0) {
            for (int i = -4; i <= 4; i++) {
                g.fill(x + i, y + i, x + i + 2, y + i + 2, 0xDCFF996E);
                g.fill(x - i, y + i, x - i + 2, y + i + 2, 0xDCFF996E);
            }
        } else {
            String label = kind == CardKind.WHEEL ? "+?" : "+" + amount;
            int half = font.width(label) / 2 + 2;
            g.fill(x - half, y - 5, x + half, y + 5, 0xCB201819);
            g.drawCenteredString(font, label, x, y - 4, 0xEFFFCD9A);
        }
    }
}
