package dev.gameplat.common.client.colorcards.audio;

import dev.gameplat.common.client.colorcards.hand.HandArrival;
import dev.gameplat.common.client.colorcards.tabletop.animation.PlaybackFrame;
import dev.gameplat.engine.games.colorcards.event.PublicAction;
import dev.gameplat.engine.games.colorcards.view.Settlement;

import javax.annotation.Nullable;
import java.util.UUID;

/** 私人结算决定听众，公开终局帧决定起音。每人只保留一个待播放的版本。 */
final class ClosingSounds {
    private CardCue pending;
    private long received = Long.MAX_VALUE;
    private int winner;
    private boolean following;

    void reset() {
        pending = null;
        received = Long.MAX_VALUE;
        following = false;
    }

    // 世界桌面有时先于私人结果到达。即使迟到时已经看不到动画，也不能把旧结果当成新回执兜底。
    void observeEnd(long now) {
        received = Math.min(received, now);
    }

    void arm(Settlement result, UUID viewer, long now) {
        following = false;
        var first = result.entries().stream().filter(e -> e.outcome() == Settlement.Outcome.WIN).findFirst();
        winner = first.map(Settlement.Entry::seat).orElse(-1);
        pending = first.map(e -> viewer.equals(e.player()) ? CardCue.WIN : CardCue.FINISH).orElse(CardCue.END);
        observeEnd(now);
    }

    boolean waiting() {
        return pending != null;
    }

    @Nullable
    CardCue poll(@Nullable PlaybackFrame frame, long now) {
        if (pending == null) return null;
        if (pending == CardCue.END) return take(true);
        if (frame != null) {
            following = true;
            // 单张、组合、清空的飞行时长各异。重拍只响在牌真正触桌时，随后再抽出彩纸。
            if (!(frame.events().get(0) instanceof PublicAction.RoundEnded end)) return null;
            return take(end.winner().orElse(-1) == winner && frame.elapsedMillis() < TableSounds.ONSET_WINDOW_MS);
        }
        // 私人回执常早一帧。一直没有世界动画才按回执兜底；已跟随的动画中断或掉帧不补播。
        if (following) return take(false);
        long late = now - received - HandArrival.REPLY_GRACE_MS;
        return late < 0 ? null : take(late < TableSounds.ONSET_WINDOW_MS);
    }

    @Nullable
    private CardCue take(boolean onTime) {
        var cue = pending;
        pending = null;
        return onTime ? cue : null;
    }
}
