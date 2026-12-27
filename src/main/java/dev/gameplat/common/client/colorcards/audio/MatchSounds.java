package dev.gameplat.common.client.colorcards.audio;

import dev.gameplat.common.client.ClientColorCards;
import dev.gameplat.common.client.ClientTabletops;
import dev.gameplat.common.client.colorcards.input.CardInputMode;
import dev.gameplat.common.game.colorcards.network.update.TabletopUpdate.Key;
import dev.gameplat.common.game.colorcards.view.ColorCardsTabletop;
import dev.gameplat.engine.games.colorcards.view.ColorCardsView.Action;
import dev.gameplat.engine.games.colorcards.view.ColorCardsView.Decision;
import net.minecraft.resources.ResourceLocation;

import javax.annotation.Nullable;
import java.util.UUID;

/** 本地订阅的两条提示通道。只记桌局、公开窗口和序号，不缓存手牌或私人令牌。 */
final class MatchSounds {
    record Frame(@Nullable Key key, long decision, boolean finished,
                 @Nullable CardCue prompt, @Nullable CardCue shared) {
        static final Frame QUIET = new Frame(null, 0, false, null, null);
    }

    private Key key;
    private int seat;
    private long window;
    private long remaining;
    private boolean warned;
    private boolean finished;
    private long announcement;
    private final ClosingSounds closing = new ClosingSounds();

    void reset() {
        key = null;
        closing.reset();
    }

    Frame poll(ResourceLocation dimension, UUID viewer, long now) {
        var view = ClientColorCards.current().orElse(null);
        if (view == null || !dimension.equals(view.dimension()) || !CardInputMode.participating(view, viewer)) {
            reset();
            return Frame.QUIET;
        }
        var next = new Key(dimension, view.center(), view.tableId(), view.roundId());
        int currentSeat = view.personal().map(me -> me.seat()).orElse(seat);
        boolean continuing = next.equals(key) && seat == currentSeat;
        if (!continuing) {
            // 首次订阅只建立基线，不能在重连或切桌时补播上一条提醒。
            key = next;
            seat = currentSeat;
            window = 0;
            remaining = 0;
            warned = finished = false;
            announcement = view.announceSeq();
            closing.reset();
        }
        var current = ClientTabletops.at(dimension, view.center()).orElse(null);
        boolean sameBoard = current != null && current.tableId().equals(key.tableId()) && current.roundId().equals(key.roundId());
        boolean ended = sameBoard && current.phase() == ColorCardsTabletop.Phase.SETTLED;
        if (ended && !finished) closing.observeEnd(now);
        if (view.settlement().isPresent()) {
            boolean visible = ClientColorCards.hasVisibleSettlement()
                    && (current == null || sameBoard && current.phase() != ColorCardsTabletop.Phase.PAUSED);
            if (!visible) closing.reset();
            else if (continuing && !finished) closing.arm(view.settlement().get(), viewer, now);
            finished = true;
            if (!visible) return Frame.QUIET;
            var frame = closing.waiting() && ended
                    ? ClientTabletops.playbackAt(dimension, view.center(), now).orElse(null) : null;
            return new Frame(key, 0, true, null, closing.poll(frame, now));
        }

        boolean announce = view.announceSeq() > announcement && ClientColorCards.announcement(now).isPresent()
                && ClientColorCards.announcementAge(now) < TableSounds.ONSET_WINDOW_MS;
        announcement = Math.max(announcement, view.announceSeq());
        var table = view.table().orElse(null);
        if (table == null || table.paused() || finished) {
            reset();
            return Frame.QUIET;
        }

        long id = table.timer().windowId();
        boolean changed = window != id;
        if (changed) warned = false;
        window = id;
        var decision = view.personal().flatMap(me -> me.decision().filter(d -> me.seat() == table.actingSeat()
                && d.token().seat() == me.seat() && d.token().roundId().equals(view.roundId()))).orElse(null);
        long left = id > 0 && decision != null && !ClientColorCards.alreadySubmitted(view)
                ? ClientColorCards.progress(now).orElseThrow().remainingMillis() : 0;
        CardCue prompt = null;
        if (continuing && left > 0) {
            if (changed) prompt = openingPrompt(decision);
            else if (remaining > 5000 && left <= 5000 && !warned && !decision.automatic()) {
                prompt = CardCue.WARNING;
                warned = true;
            }
        }
        remaining = left;
        return new Frame(key, left > 0 ? id : 0, false, prompt, announce ? CardCue.ANNOUNCE : null);
    }

    private static CardCue openingPrompt(Decision decision) {
        var actions = decision.actions();
        if (actions.contains(Action.ACCEPT_LIGHTNING) || actions.contains(Action.ACCEPT_PENALTY)) {
            return CardCue.RESPOND;
        }
        // 跳过已经有公开盖章音，不播放可以出牌的提示。
        if (actions.contains(Action.CONFIRM_SKIP)) return null;
        // 选色与双人反转的追加出牌仍属于本人的连续操作。
        if (actions.contains(Action.CHOOSE_COLOR) || actions.contains(Action.PASS_BONUS)) return null;
        return CardCue.TURN;
    }
}
