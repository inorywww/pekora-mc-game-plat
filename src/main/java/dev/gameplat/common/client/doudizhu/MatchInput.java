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

/** 预选与拖选只改本地状态。是否能出牌始终按当前决策和最新目标判断。 */
final class MatchInput {
    record Confirmation(Management kind, int seat) {}

    private record Drag(int start, boolean erase, boolean preselect, List<PokerCard> before) {}

    private final List<PokerCard> selected = new ArrayList<>();
    private Drag drag;
    private int end;
    private boolean inspecting;
    private boolean menu;
    private Confirmation confirmation;

    void sync(@Nullable DoudizhuView before, @Nullable DoudizhuView next, boolean open) {
        boolean same = before != null && next != null && before.self() == next.self()
                && before.board().tableId().equals(next.board().tableId())
                && before.board().roundId().equals(next.board().roundId());
        // 他人离线会刷新窗口令牌，不能据此清除仍在进行的决策或等待预选。
        if (!same || !before.hand().equals(next.hand()) || !playPhase(next)
                || before.actions().contains(PLAY) && !next.actions().contains(PLAY)) {
            clear();
            inspecting = false;
        } else if (before.actions().contains(PLAY) != next.actions().contains(PLAY)
                || !before.board().target().equals(next.board().target())) {
            // 目标变化时保留已划范围，不能在松开旧拖动时按新目标自动缩减。
            drag = null;
        }
        // 确认弹窗指向具体授权版本。倒计时变化不应取消，接替对象或权限变化则必须重新确认。
        if (!same || before.revision() != next.revision() || before.canYield() != next.canYield()
                || before.canClear() != next.canClear() || !before.replacements().equals(next.replacements())) {
            confirmation = null;
        }
        if (!same || next.board().paused() != before.board().paused() || !next.points().isEmpty()) {
            closeMenu();
        }
        if (next != null && next.points().isEmpty() && (open || next.self() < 0)) openMenu();
    }

    boolean pointer(DoudizhuView view) {
        return menu || !view.actions().isEmpty() || view.canResume() || !view.points().isEmpty()
                || inspecting && canInspect(view);
    }

    private static boolean playPhase(DoudizhuView view) {
        if (view.self() < 0 || view.board().paused() || view.hand().isEmpty() || !view.points().isEmpty()) return false;
        return switch (view.board().phase()) {
            case "LEAD", "FOLLOW", "PLAY_PAUSE" -> true;
            default -> false;
        };
    }

    void inspect(boolean held) {
        inspecting = held;
        if (!held && drag != null && drag.preselect()) drag = null;
    }

    boolean inspecting() { return inspecting; }

    boolean canInspect(DoudizhuView view) {
        return !menu && view.actions().isEmpty() && playPhase(view);
    }

    boolean selectable(DoudizhuView view) {
        return !menu && playPhase(view) && (view.actions().contains(PLAY) || inspecting && view.actions().isEmpty());
    }

    List<PokerCard> selected() { return List.copyOf(selected); }
    boolean selected(PokerCard card) { return selected.contains(card); }
    void clear() { drag = null; selected.clear(); }
    boolean menu() { return menu; }
    void openMenu() { cancelDrag(); menu = true; }
    void closeMenu() { menu = false; confirmation = null; }
    @Nullable Confirmation confirmation() { return confirmation; }
    void cancel() { confirmation = null; }

    void confirm(Management kind, int seat) {
        confirmation = new Confirmation(kind, seat);
    }

    void toggle(DoudizhuView view, PokerCard card) {
        int index = view.hand().indexOf(card);
        if (!selectable(view) || index < 0) return;
        startDrag(view, index);
        releaseDrag(view);
    }

    void startDrag(DoudizhuView view, int index) {
        if (!selectable(view) || index < 0 || index >= view.hand().size()) return;
        cancelDrag();
        drag = new Drag(index, selected(view.hand().get(index)), view.actions().isEmpty(), selected());
        drag(view, index);
    }

    boolean dragging(int index) {
        return drag != null && index >= Math.min(drag.start(), end) && index <= Math.max(drag.start(), end);
    }

    void drag(DoudizhuView view, int index) {
        if (drag == null || !selectable(view) || index < 0 || index >= view.hand().size()) return;
        end = index;
        // 每次都从按下前的快照重算，回拖和越过起点都恢复离开范围的牌。
        selected.clear();
        selected.addAll(drag.before());
        var range = range(view);
        if (drag.erase()) selected.removeAll(range);
        else {
            for (var card : range) if (!selected.contains(card)) selected.add(card);
        }
    }

    private List<PokerCard> range(DoudizhuView view) {
        return view.hand().subList(Math.min(drag.start(), end), Math.max(drag.start(), end) + 1);
    }

    void releaseDrag(DoudizhuView view) {
        if (drag == null) return;
        if (!drag.erase() && !drag.preselect() && drag.start() != end && view.actions().contains(PASS)) {
            DragAssist.narrow(view, range(view), drag.before()).ifPresent(cards -> {
                selected.clear();
                selected.addAll(cards);
            });
        }
        drag = null;
    }

    void cancelDrag() {
        if (drag == null) return;
        selected.clear();
        selected.addAll(drag.before());
        drag = null;
    }

    boolean splitsBomb(DoudizhuView view) {
        return !selected.isEmpty() && DragAssist.splitsBomb(view.hand(), selected);
    }

    boolean canPlay(DoudizhuView view) {
        if (drag != null || !selectable(view) || !view.actions().contains(PLAY) || selected.isEmpty()) return false;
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
