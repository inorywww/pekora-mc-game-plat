package dev.gameplat.common.client.doudizhu;

import dev.gameplat.common.client.input.DecisionFold;
import dev.gameplat.common.client.input.EscapeAction;
import dev.gameplat.common.game.doudizhu.network.DoudizhuView;
import dev.gameplat.common.game.doudizhu.network.Management;
import dev.gameplat.engine.games.doudizhu.cards.PokerCard;
import dev.gameplat.engine.games.doudizhu.round.Action;
import dev.gameplat.engine.games.doudizhu.rules.PlayRules;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

import static dev.gameplat.engine.games.doudizhu.round.Action.*;

/** 预选与拖选只改本地状态。是否能出牌始终按当前决策和最新目标判断。 */
final class MatchInput {
    record Confirmation(Management kind, int seat) {}
    record Press(DoudizhuView view, boolean menu, Confirmation confirmation, List<PokerCard> selected) {}
    enum Back { HANDLED, DISMISS, VANILLA }

    private record Drag(int start, boolean erase, boolean preselect, List<PokerCard> before) {}
    private record Step(String phase, List<PokerCard> target, boolean resume, boolean automaticPass) {}

    private final DecisionFold fold = new DecisionFold();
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
        } else if (!before.actions().equals(next.actions())
                || !before.board().target().equals(next.board().target())) {
            // 目标变化时保留已划范围，不能在松开旧拖动时按新目标自动缩减。
            drag = null;
        }
        // 确认弹窗指向具体授权版本。倒计时变化不应取消，接替对象或权限变化则必须重新确认。
        if (!same || !samePermissions(before, next)) cancel();
        if (!same || next.board().paused() != before.board().paused() || !next.points().isEmpty()) {
            closeMenu();
        }
        // 倒计时、其他人的加倍选择和授权版本都可能在同一决策内变化。
        if (next != null && next.self() >= 0 && next.points().isEmpty() && needsAction(next)) {
            var board = next.board();
            fold.sync(board.tableId(), board.roundId(), next.self(),
                    new Step(board.phase(), board.target(), next.canResume(), next.automaticPass()));
            if (open) fold.restore();
        } else {
            fold.clear();
        }
        if (!same || !canInspect(next)) inspecting = false;
        // 未入座者只有通过服务端授权才会收到管理视图。在座者右键只恢复已收起的操作。
        if (next != null && next.self() < 0 && next.points().isEmpty()) openMenu();
    }

    private static boolean samePermissions(DoudizhuView a, DoudizhuView b) {
        return a.revision() == b.revision() && a.canYield() == b.canYield() && a.canClear() == b.canClear()
                && a.replacements().equals(b.replacements()) && a.canResume() == b.canResume()
                && a.needsMaidReplacement() == b.needsMaidReplacement();
    }

    // 整秒同步可能落在绘制与点击之间。普通决策沿用同一窗口的按钮，弹窗与管理仍要求快照完全一致。
    boolean acceptsClick(DoudizhuView shown, DoudizhuView current) {
        if (!pointer(shown) || !pointer(current)) return false;
        if (shown.equals(current)) return true;
        return !menu && shown.timedDecision() && current.timedDecision() && countdownOnly(shown, current);
    }

    Press press(DoudizhuView view) {
        return new Press(view, menu, confirmation, selected());
    }

    // 按住期间允许同一局面的秒数递减。即使新按钮位置相同，也不能替另一手牌或另一席确认。
    boolean acceptsRelease(Press press, DoudizhuView current) {
        return pointer(current) && press.menu() == menu && Objects.equals(press.confirmation(), confirmation)
                && press.selected().equals(selected) && (press.view().equals(current) || countdownOnly(press.view(), current));
    }

    private static boolean countdownOnly(DoudizhuView shown, DoudizhuView current) {
        var a = shown.board();
        var b = current.board();
        return b.seconds() > 0 && b.seconds() < a.seconds() && PokerTabletop.sameRound(a, b) && shown.self() == current.self()
                && shown.window() == current.window() && samePermissions(shown, current)
                && shown.actions().equals(current.actions()) && shown.hand().equals(current.hand())
                && shown.result().equals(current.result()) && a.paused() == b.paused()
                && a.phase().equals(b.phase()) && a.target().equals(b.target()) && a.seats().equals(b.seats());
    }

    private static boolean needsAction(DoudizhuView view) {
        return !view.actions().isEmpty() || view.canResume();
    }

    boolean pointer(DoudizhuView view) {
        return menu || !view.points().isEmpty() || needsAction(view) && !folded() || inspecting && canInspect(view);
    }

    boolean folded() { return fold.folded(); }

    Back back(DoudizhuView view) {
        boolean dismissible = !view.points().isEmpty() || view.self() < 0;
        boolean managing = confirmation != null || menu && !dismissible;
        switch (EscapeAction.resolve(managing, dismissible, drag != null || !selected.isEmpty(), needsAction(view))) {
            case CANCEL_MANAGE -> {
                if (confirmation != null) cancel();
                else closeMenu();
            }
            case CLOSE_VIEW -> { return Back.DISMISS; }
            case CLEAR_SELECTION -> {
                if (drag != null) cancelDrag();
                else clear();
            }
            case FOLD_DECISION -> {
                if (!fold.fold()) return Back.VANILLA;
            }
            case OPEN_MENU -> {
                if (!inspecting) return Back.VANILLA;
                inspect(false);
            }
        }
        return Back.HANDLED;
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
        return !menu && !needsAction(view) && view.self() >= 0 && view.points().isEmpty()
                && (view.canYield() || view.canClear() || playPhase(view));
    }

    boolean canPreselect(DoudizhuView view) {
        return canInspect(view) && playPhase(view);
    }

    boolean selectable(DoudizhuView view) {
        return !menu && !folded() && playPhase(view)
                && (view.actions().contains(PLAY) || inspecting && view.actions().isEmpty());
    }

    List<PokerCard> selected() { return List.copyOf(selected); }
    boolean selected(PokerCard card) { return selected.contains(card); }
    void clear() { drag = null; selected.clear(); }
    boolean menu() { return menu; }
    void openMenu() { cancelDrag(); menu = true; }
    void closeMenu() { menu = false; confirmation = null; }
    @Nullable Confirmation confirmation() { return confirmation; }
    void cancel() {
        if (confirmation != null && confirmation.kind() == Management.RESUME_WITH_REPLACEMENT) menu = false;
        confirmation = null;
    }

    void confirm(Management kind, int seat) {
        if (kind == Management.RESUME_WITH_REPLACEMENT) openMenu();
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

    // 仅在出牌按钮不可用时显示，区分牌型错误和无法跟上当前目标。
    String disabledReason(DoudizhuView view) {
        if (selected.isEmpty()) return "empty";
        return PlayRules.lead(view.hand(), selected).isEmpty() ? "invalid" : "too_low";
    }

    // 只展示本席获准提交的动作，主按钮放在最右侧。
    static List<Action> choices(DoudizhuView view) {
        return List.of(DECLINE_CALL, CALL, DECLINE_ROB, ROB, DECLINE_DOUBLE, DOUBLE, PASS, PLAY)
                .stream().filter(view.actions()::contains).toList();
    }
}
