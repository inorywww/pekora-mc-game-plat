package dev.gameplat.common.client.colorcards.tabletop.playback;

import dev.gameplat.common.game.colorcards.view.ColorCardsTabletop;
import dev.gameplat.engine.CardTiming;
import dev.gameplat.engine.games.colorcards.event.CardEffect;
import dev.gameplat.engine.games.colorcards.event.LightningEffect;
import dev.gameplat.engine.games.colorcards.event.PublicAction;

import java.util.ArrayList;
import java.util.List;

/** 仅从已执行的公开动作生成席前短提示。不同席位可同时显示，不占用飞牌队列。 */
public final class TurnNotices {
    public enum Kind { DRAW, PASS, DECLINE_BONUS }
    public record Notice(int chair, Kind kind, long until) {}
    private final List<Notice> notices = new ArrayList<>(4);

    void clear() {
        notices.clear();
    }

    void receive(ColorCardsTabletop view, List<PublicAction> actions, long now) {
        for (var action : actions) {
            // 罚摸跨洗牌时也可能只剩一张。只给独立的普通摸牌显示 +1。
            boolean penalty = false;
            for (var event : action.events()) {
                if (event instanceof CardEffect.PenaltyAccepted || event instanceof LightningEffect.Accepted
                        || event instanceof CardEffect.WheelStopped) {
                    penalty = true;
                } else if (event instanceof CardEffect.TurnPassed pass) {
                    show(view, pass.seat(), pass.bonus() ? Kind.DECLINE_BONUS : Kind.PASS, now);
                } else if (!penalty && event instanceof PublicAction.Drew draw && draw.count() == 1) {
                    show(view, draw.seat(), Kind.DRAW, now);
                }
            }
        }
    }

    private void show(ColorCardsTabletop view, int seat, Kind kind, long now) {
        for (var hand : view.hands()) {
            if (hand.seat() != seat) continue;
            notices.removeIf(n -> n.chair() == hand.chairIndex() || n.until() <= now);
            notices.add(new Notice(hand.chairIndex(), kind, now + CardTiming.FEEDBACK_MS));
            return;
        }
    }

    public List<Notice> active(long now) {
        if (notices.isEmpty()) return List.of();
        notices.removeIf(n -> n.until() <= now);
        return List.copyOf(notices);
    }
}
