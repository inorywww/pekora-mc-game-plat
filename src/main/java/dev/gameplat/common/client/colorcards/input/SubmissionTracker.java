package dev.gameplat.common.client.colorcards.input;

import dev.gameplat.common.game.colorcards.network.request.CardRefresh;
import dev.gameplat.common.game.colorcards.network.update.CardDelivery.Result;
import dev.gameplat.common.game.colorcards.view.ColorCardsSnapshot;
import dev.gameplat.engine.games.colorcards.view.ColorCardsView.Token;

import java.util.Optional;
import java.util.UUID;

/** 单连接内只保留一次在途提交。编号不能随界面重建或同一决策重试而复用。 */
public final class SubmissionTracker {
    private long nextAttempt;
    private long pending;
    private long started;
    private long refreshAt;
    private static final int REFRESH_MS = 3000;
    private UUID table;
    private Token token;
    private long rejectedUntil;
    private boolean rejected;
    private boolean recheckOnReturn;

    public long begin(ColorCardsSnapshot view, Token decision, long now) {
        if (locked(view)) return 0;
        table = view.tableId();
        token = decision;
        rejected = false;
        recheckOnReturn = false;
        started = now;
        refreshAt = now + REFRESH_MS;
        pending = ++nextAttempt;
        return pending;
    }

    private boolean sameDecision(ColorCardsSnapshot view) {
        return token != null && table.equals(view.tableId()) && token.roundId().equals(view.roundId())
                && view.table().filter(t -> !t.paused() && t.actingSeat() == token.seat()).isPresent()
                && view.personal().filter(p -> p.seat() == token.seat()).flatMap(p -> p.decision())
                .filter(d -> token.equals(d.token())).isPresent();
    }

    public boolean locked(ColorCardsSnapshot view) {
        if (token == null || !table.equals(view.tableId()) || !token.roundId().equals(view.roundId())) return false;
        return view.personal().flatMap(p -> p.decision()).filter(d -> d.token().number() < token.number()
                || (!rejected && d.token().equals(token))).isPresent();
    }

    public void sync(ColorCardsSnapshot view, long now) {
        // 只保留防止旧令牌重放的水位，离座后不再接收上一次提交的回执。
        if (view == null || !sameDecision(view)) {
            recheckOnReturn |= pending != 0;
            pending = 0;
            rejectedUntil = 0;
        } else if (recheckOnReturn) {
            // 重新获得同一令牌时用新编号确认现状。旧回执不能恢复私牌或误解锁。
            recheckOnReturn = false;
            pending = ++nextAttempt;
            started = now;
            refreshAt = now;
        }
    }

    public boolean waiting(long now) {
        return pending > 0 && now - started > 500;
    }

    public Optional<CardRefresh> poll(long now) {
        if (pending == 0 || now < refreshAt) return Optional.empty();
        refreshAt = now + REFRESH_MS;
        return Optional.of(new CardRefresh(pending));
    }

    public boolean awaiting(long attempt) {
        return pending > 0 && pending == attempt;
    }

    public void resolve(Result result, long now) {
        if (pending == 0 || result == Result.UPDATE) return;
        pending = 0;
        // 若快照已推进，sync 已经取消 pending。查询仍返回同一可操作窗口，说明上次动作未生效。
        rejected = result == Result.REJECTED || result == Result.REFRESHED;
        rejectedUntil = rejected ? now + 1500 : 0;
    }

    public boolean rejected(ColorCardsSnapshot view, long now) {
        return rejected && now < rejectedUntil && sameDecision(view);
    }
}
