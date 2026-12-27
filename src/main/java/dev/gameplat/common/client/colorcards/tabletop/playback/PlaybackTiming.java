package dev.gameplat.common.client.colorcards.tabletop.playback;

import dev.gameplat.common.client.colorcards.tabletop.animation.ClearAnimation;
import dev.gameplat.common.client.colorcards.tabletop.animation.DrawAnimation;
import dev.gameplat.common.client.colorcards.tabletop.animation.PlaybackFrame;
import dev.gameplat.common.client.colorcards.tabletop.animation.VictoryTiming;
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

    /** v3 的判定与落雷在同一动作内完成，仍须保留后面的洗牌和两段飞牌。 */
    static boolean directLightningHit(List<PublicAction> actions) {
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

    /** 以首次判定为界单独分配时长。若整批同比缩放，后续是否发牌、是否洗牌会改变蓄电速度。 */
    record Span(int total, int checkEnd, int ending, int minimum) {
        long at(int offset, long budget, int limit) {
            // 胜利音已按实际落冠时刻合成。积压时只压缩前面的动作，不能加速皇冠。
            if (ending > 0 && total > budget && budget > ending) {
                int lead = total - ending;
                return offset < lead ? offset * (budget - ending) / lead : budget - (total - offset);
            }
            if (checkEnd == 0 || limit <= 0) return offset * budget / total;
            long check = Math.min(checkEnd, Math.min(limit, budget));
            if (offset <= checkEnd) return offset * check / checkEnd;
            return check + (offset - checkEnd) * (budget - check) / (total - checkEnd);
        }
    }

    static Span measure(List<PublicAction> actions) {
        int total = 0, checkEnd = 0, ending = 0, minimum = 0;
        for (var action : actions) {
            var events = action.events();
            for (int i = 0; i < events.size();) {
                int count = groupSize(events, i);
                int duration = cueDuration(events, i, count);
                total += duration;
                // 估算整批最低预算，放慢的主动画计三分之一，其余计一半。实际时刻统一由 Span.at 分配。
                var first = events.get(i);
                boolean extended = first instanceof CardEffect.Skipped || first instanceof CardEffect.ColorChosen
                        || first instanceof CardEffect.Reversed turn && !turn.defense()
                        || count == 2 && events.get(i + 1) instanceof PublicAction.Cleared clear && clear.totalRemoved() > 1;
                minimum += extended ? (duration + 2) / 3 : (duration + 1) / 2;
                if (events.get(i) instanceof PublicAction.RoundEnded result && result.winner().isPresent()) {
                    ending = duration;
                }
                if (checkEnd == 0 && events.get(i) instanceof LightningEffect.Checked) checkEnd = total;
                i += count;
            }
        }
        return new Span(total, checkEnd, ending, minimum);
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
        // 停针声与结果由转盘时钟驱动。实发第一张或回收可同帧启动，无牌可摸仍保留停针事件。
        if (first instanceof CardEffect.WheelStopped && index + 1 < events.size()
                && (events.get(index + 1) instanceof PublicAction.Drew
                || events.get(index + 1) instanceof PublicAction.Recycled)) return 0;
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
        if (event instanceof PublicAction.RoundEnded end) {
            return end.winner().isPresent() ? VictoryTiming.DURATION_MS : 1000;
        }
        // 主动效果从牌落桌或公开选色开始。防御反转分压拍、弹回两段，跳板一次完成越席。
        if (event instanceof CardEffect.Reversed reverse) return reverse.defense() ? TurnPacing.SHORT_EFFECT : TurnPacing.FULL_EFFECT;
        if (event instanceof CardEffect.Skipped || event instanceof CardEffect.ColorChosen) return TurnPacing.FULL_EFFECT;
        if (event instanceof LightningEffect.Checked) return 500;
        if (event instanceof CardEffect.PenaltySent sent) {
            return sent.via() == CardKind.SKIP ? TurnPacing.FULL_EFFECT : TurnPacing.SHORT_EFFECT;
        }
        if (event instanceof CardEffect.Shielded || event instanceof CardEffect.PenaltyAccepted) return TurnPacing.SHORT_EFFECT;
        // 提示的余辉可独立延续，不把整个提示时长计入后续动作的等待时间。
        return 400;
    }
}
