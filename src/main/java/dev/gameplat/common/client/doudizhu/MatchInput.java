package dev.gameplat.common.client.doudizhu;

import dev.gameplat.common.game.doudizhu.network.DoudizhuView;
import dev.gameplat.common.game.doudizhu.network.Management;
import dev.gameplat.engine.games.doudizhu.cards.PokerCard;
import dev.gameplat.engine.games.doudizhu.round.Action;
import dev.gameplat.engine.games.doudizhu.rules.PlayRules;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.List;

import static dev.gameplat.engine.games.doudizhu.round.Action.*;

/** 屏幕、聊天和等待 HUD 切换时，本地选择只跟随同一操作者的当前决策。 */
final class MatchInput {
    record Confirmation(Management kind, int seat) {}

    private final List<PokerCard> selected = new ArrayList<>();
    private boolean menu;
    private Confirmation confirmation;

    void sync(@Nullable DoudizhuView before, @Nullable DoudizhuView next, boolean open) {
        boolean same = before != null && next != null && before.self() == next.self()
                && before.board().tableId().equals(next.board().tableId())
                && before.board().roundId().equals(next.board().roundId());
        if (!same || before.window() != next.window() || !before.hand().equals(next.hand())
                || !next.actions().contains(PLAY) || next.board().paused()) {
            selected.clear();
        }
        // 确认弹窗指向具体授权版本。倒计时变化不应取消，接替对象或权限变化则必须重新确认。
        if (!same || before.revision() != next.revision() || before.canYield() != next.canYield()
                || before.canClear() != next.canClear() || !before.replacements().equals(next.replacements())) {
            confirmation = null;
        }
        if (!same || next.board().paused() != before.board().paused() || !next.points().isEmpty()) {
            closeMenu();
        }
        if (next != null && next.points().isEmpty() && (open || next.self() < 0)) menu = true;
    }

    boolean pointer(DoudizhuView view) {
        return menu || !view.actions().isEmpty() || view.canResume() || !view.points().isEmpty();
    }

    List<PokerCard> selected() { return List.copyOf(selected); }
    boolean selected(PokerCard card) { return selected.contains(card); }
    void clear() { selected.clear(); }
    boolean menu() { return menu; }
    void openMenu() { menu = true; }
    void closeMenu() { menu = false; confirmation = null; }
    @Nullable Confirmation confirmation() { return confirmation; }
    void cancel() { confirmation = null; }

    void confirm(Management kind, int seat) {
        confirmation = new Confirmation(kind, seat);
    }

    void toggle(DoudizhuView view, PokerCard card) {
        if (menu || !view.actions().contains(PLAY) || !view.hand().contains(card)) return;
        if (!selected.remove(card)) selected.add(card);
    }

    boolean canPlay(DoudizhuView view) {
        if (!view.actions().contains(PLAY) || selected.isEmpty()) return false;
        var target = view.board().target();
        if (!view.actions().contains(PASS)) return PlayRules.lead(view.hand(), selected).isPresent();
        return PlayRules.classify(target).flatMap(p -> PlayRules.follow(view.hand(), selected, p)).isPresent();
    }

    // 重选是纯本地动作，单独插在 PLAY 前。其余按钮只展示本席获准提交的意图。
    static List<Action> choices(DoudizhuView view) {
        return List.of(DECLINE_CALL, CALL, DECLINE_ROB, ROB, DECLINE_DOUBLE, DOUBLE, PASS, PLAY)
                .stream().filter(view.actions()::contains).toList();
    }
}
