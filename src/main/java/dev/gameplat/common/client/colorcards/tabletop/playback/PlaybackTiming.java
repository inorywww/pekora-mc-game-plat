package dev.gameplat.common.client.colorcards.tabletop.playback;

import dev.gameplat.common.client.colorcards.tabletop.animation.ClearAnimation;
import dev.gameplat.common.client.colorcards.tabletop.animation.DrawAnimation;
import dev.gameplat.common.client.colorcards.tabletop.animation.PlaybackFrame;
import dev.gameplat.engine.games.colorcards.TurnPacing;
import dev.gameplat.engine.games.colorcards.card.CardKind;
import dev.gameplat.engine.games.colorcards.event.CardEffect;
import dev.gameplat.engine.games.colorcards.event.LightningEffect;
import dev.gameplat.engine.games.colorcards.event.PublicAction;

import java.util.List;

/** 估算整批时长与实际排队使用相同的分组和节奏。 */
final class PlaybackTiming {
    private PlaybackTiming() {}

    static boolean hasPenalty(List<PublicAction> actions) {
        for (var action : actions) {
            for (var event : action.events()) {
                if (event instanceof LightningEffect.Accepted || event instanceof CardEffect.PenaltyAccepted) return true;
            }
        }
        return false;
    }

    /** v3 的判色与喷发在同一动作内完成，仍须保留后面的洗牌和两段飞牌。 */
    static boolean directSodaHit(List<PublicAction> actions) {
        for (var action : actions) {
            var events = action.events();
            for (int i = 1; i < events.size(); i++) {
                if (events.get(i - 1) instanceof LightningEffect.Checked check && check.hit()
                        && events.get(i) instanceof LightningEffect.Accepted hit && check.seat() == hit.seat()) {
                    return true;
                }
            }
        }
        return false;
    }

    static int duration(List<PublicAction> actions) {
        int total = 0;
        for (var action : actions) {
            var events = action.events();
            for (int i = 0; i < events.size();) {
                int count = groupSize(events, i);
                total += cueDuration(events, i, count);
                i += count;
            }
        }
        return total;
    }

    static int groupSize(List<PublicAction.Event> events, int index) {
        var event = events.get(index);
        int count = 1;
        // 同色清空合并清空牌与清除事件，先收拢牌背再盖顶；组合牌相继起飞，不能合并不同请求。
        if (event instanceof PublicAction.Played played) {
            if (index + 1 < events.size() && events.get(index + 1) instanceof PublicAction.Cleared cleared
                    && cleared.seat() == played.seat()) {
                count = 2;
            } else {
                while (index + count < events.size() && events.get(index + count) instanceof PublicAction.Played) {
                    count++;
                }
            }
        }
        return count;
    }

    static int cueDuration(List<PublicAction.Event> events, int index, int count) {
        var first = events.get(index);
        if (count == 2 && first instanceof PublicAction.Played
                && events.get(index + 1) instanceof PublicAction.Cleared cleared) {
            return ClearAnimation.duration(cleared.totalRemoved());
        }
        // 直接罚摸时，传递与接受共享 400 ms 提示。反转、跳过和中途判定仍各自播放。
        if (directPenalty(events, index)) return 150;
        if (directPenalty(events, index - 1)) return 250;
        return durationMillis(first) + (count - 1) * PlaybackFrame.PLAY_INTERVAL_MS;
    }

    private static boolean directPenalty(List<PublicAction.Event> events, int index) {
        return index >= 0 && index + 1 < events.size()
                && events.get(index) instanceof CardEffect.PenaltySent sent
                && (sent.via() == CardKind.DRAW_TWO || sent.via() == CardKind.WILD_DRAW_FOUR)
                && events.get(index + 1) instanceof CardEffect.PenaltyAccepted accepted
                && sent.target() == accepted.seat() && sent.amount() == accepted.amount();
    }

    private static int durationMillis(PublicAction.Event event) {
        if (event instanceof CardEffect.TurnPassed || event instanceof CardEffect.WheelStarted) return 0;
        if (event instanceof CardEffect.WheelStopped) return 160;
        if (event instanceof PublicAction.Drew draw) return DrawAnimation.duration(draw.count());
        if (event instanceof PublicAction.Played) return TurnPacing.PLAY;
        if (event instanceof PublicAction.RoundEnded) return 1000;
        if (event instanceof CardEffect.Reversed || event instanceof LightningEffect.Checked) return 500;
        if (event instanceof CardEffect.Skipped || event instanceof CardEffect.Shielded
                || (event instanceof CardEffect.PenaltySent sent && sent.via() == CardKind.SKIP)) return 600;
        // 提示的余辉可独立延续，不把整个提示时长计入后续动作的等待时间。
        return 400;
    }
}
