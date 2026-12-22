package dev.gameplat.common.client.colorcards.audio;

import dev.gameplat.common.client.ClientColorCards;
import dev.gameplat.common.game.colorcards.network.update.TabletopUpdate.Key;
import dev.gameplat.engine.games.colorcards.view.ColorCardsView.Action;
import dev.gameplat.engine.games.colorcards.view.ColorCardsView.Decision;
import dev.gameplat.engine.games.colorcards.view.Settlement;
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
    private long window;
    private long remaining;
    private boolean warned;
    private boolean participant;
    private boolean finished;
    private long announcement;

    void reset() {
        key = null;
    }

    Frame poll(ResourceLocation dimension, UUID viewer, long now) {
        var view = ClientColorCards.current().orElse(null);
        if (view == null || !dimension.equals(view.dimension())) {
            reset();
            return Frame.QUIET;
        }
        var next = new Key(dimension, view.center(), view.tableId(), view.roundId());
        boolean continuing = next.equals(key);
        if (!continuing) {
            // 首次订阅只建立基线，不能在重连、切桌或进入旁观时补播上一条提醒。
            key = next;
            window = 0;
            remaining = 0;
            warned = participant = finished = false;
            announcement = view.announceSeq();
        }
        if (view.settlement().isPresent()) {
            boolean visible = ClientColorCards.hasVisibleSettlement();
            CardCue end = null;
            if (continuing && visible && !finished) {
                boolean won = participant && view.settlement().get().entries().stream()
                        .anyMatch(entry -> viewer.equals(entry.player()) && entry.outcome() == Settlement.Outcome.WIN);
                end = won ? CardCue.WIN : CardCue.END;
            }
            finished = true;
            return visible ? new Frame(key, 0, true, null, end) : Frame.QUIET;
        }

        boolean announce = view.announceSeq() > announcement && ClientColorCards.announcement(now).isPresent();
        announcement = Math.max(announcement, view.announceSeq());
        participant = view.personal().isPresent();
        var table = view.table().orElse(null);
        if (table == null || table.paused() || finished) {
            remaining = 0;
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
            else if (remaining > 5000 && left <= 5000 && !warned) {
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
        // 选色与双人反转的追加出牌仍属于本人的连续操作。
        if (actions.contains(Action.CHOOSE_COLOR) || actions.contains(Action.PASS_BONUS)) return null;
        return CardCue.TURN;
    }
}
