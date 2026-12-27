package dev.gameplat.common.client.colorcards.input;

import dev.gameplat.common.client.input.DecisionFold;
import dev.gameplat.common.game.colorcards.view.ColorCardsSnapshot;
import dev.gameplat.common.game.colorcards.view.ColorCardsSnapshot.SeatStatus;
import dev.gameplat.engine.games.colorcards.view.ColorCardsView.Decision;

import javax.annotation.Nullable;
import java.util.UUID;

import static dev.gameplat.engine.games.colorcards.view.ColorCardsView.Action.CHOOSE_COLOR;
import static dev.gameplat.engine.games.colorcards.view.ColorCardsView.Action.PLAY;

/** 只判断当前界面需要的输入模式，不读取按键、不移动鼠标，也不根据动画推算回合。 */
public enum CardInputMode {
    VANILLA, FREE_LOOK, INSPECT, POINTER;

    /**
     * foreground 表示牌局界面已展开、在前台且窗口有焦点。
     * INSPECT 只允许查看，不能提交牌局动作。POINTER 也可能用于弹窗，不能据此授权出牌。
     */
    public static CardInputMode resolve(@Nullable ColorCardsSnapshot snapshot, UUID viewer,
                                        boolean foreground, boolean managementOpen, boolean inspectHeld) {
        if (!foreground || snapshot == null || !participating(snapshot, viewer)) return VANILLA;
        if (snapshot.settlement().isPresent()) return POINTER;
        if (snapshot.table().isEmpty()) return VANILLA;
        if (managementOpen || needsPlayerInput(snapshot, viewer)) return POINTER;
        return inspectHeld ? INSPECT : FREE_LOOK;
    }

    public enum Surface { NONE, HUD, SCREEN }

    private record Step(UUID player, long window) {}

    /** 同一公开计时窗口内刷新私人令牌不唤起鼠标。暂停时只有提前恢复可收起。 */
    public static void syncFold(DecisionFold fold, ColorCardsSnapshot snapshot) {
        var personal = snapshot.personal().orElse(null);
        var table = snapshot.table().orElse(null);
        if (personal != null && table != null && snapshot.settlement().isEmpty()) {
            for (var seat : snapshot.seats()) {
                if (seat.seat() != personal.seat() || seat.playerId().isEmpty()) continue;
                var player = seat.playerId().get();
                if (!needsPlayerInput(snapshot, player)) break;
                fold.sync(snapshot.tableId(), snapshot.roundId(), personal.seat(),
                        new Step(player, table.paused() ? 0 : table.timer().windowId()));
                return;
            }
        }
        fold.clear();
    }

    /** 结算没有私牌，按终局名单核实身份。局外管理不属于任何一个对局视图。 */
    public static boolean participating(ColorCardsSnapshot snapshot, UUID viewer) {
        if (snapshot.settlement().isPresent()) {
            return snapshot.settlement().get().entries().stream().anyMatch(entry -> viewer.equals(entry.player()));
        }
        return snapshot.personal().filter(p -> isSeated(snapshot, viewer, p.seat())).isPresent();
    }

    /** 本人离座或席位被替换时，连上一帧手牌也不能展示。 */
    public static Surface surface(@Nullable ColorCardsSnapshot snapshot, UUID viewer, boolean mounted,
                                  boolean foreground, boolean managementOpen, boolean inspectHeld) {
        if (!mounted) return Surface.NONE;
        return switch (resolve(snapshot, viewer, foreground, managementOpen, inspectHeld)) {
            case VANILLA -> Surface.NONE;
            case FREE_LOOK -> Surface.HUD;
            case INSPECT, POINTER -> Surface.SCREEN;
        };
    }

    /** 自动窗口允许本人直接确认。管理和提前恢复也有指针，不能据此提交。 */
    public boolean allowsCardAction(ColorCardsSnapshot snapshot, UUID viewer) {
        return this == POINTER && hasTimedDecision(snapshot, viewer);
    }

    public static boolean automatic(ColorCardsSnapshot snapshot) {
        var decision = liveDecision(snapshot);
        return decision != null && decision.automatic();
    }

    /** 读条也要求同一份有效私有令牌，截止回执撤销令牌时不显示公开时限。 */
    public static boolean hasDecision(ColorCardsSnapshot snapshot) {
        var decision = liveDecision(snapshot);
        return decision != null && hasChoice(decision);
    }

    /** 本人能操作的限时决策，暂停恢复和结算没有倒计时。 */
    public static boolean hasTimedDecision(ColorCardsSnapshot snapshot, UUID viewer) {
        return snapshot.settlement().isEmpty()
                && snapshot.table().filter(t -> !t.paused() && t.timer().hasDecision()).isPresent()
                && needsPlayerInput(snapshot, viewer);
    }

    private static boolean needsPlayerInput(ColorCardsSnapshot snapshot, UUID viewer) {
        var personal = snapshot.personal().orElse(null);
        if (personal == null || !isSeated(snapshot, viewer, personal.seat())) return false;
        var table = snapshot.table().orElseThrow();
        if (table.paused()) return snapshot.manage().canResume();

        return hasDecision(snapshot);
    }

    @Nullable
    private static Decision liveDecision(ColorCardsSnapshot snapshot) {
        var personal = snapshot.personal().orElse(null);
        var table = snapshot.table().orElse(null);
        if (personal == null || table == null || table.paused() || snapshot.settlement().isPresent()
                || !table.timer().hasDecision() || table.actingSeat() != personal.seat()
                || table.remainingMillis() <= 0) return null;
        var decision = personal.decision().orElse(null);
        if (decision == null) return null;
        var token = decision.token();
        return token.roundId().equals(snapshot.roundId()) && token.seat() == personal.seat()
                && token.number() > 0 ? decision : null;
    }

    private static boolean isSeated(ColorCardsSnapshot snapshot, UUID viewer, int seatId) {
        for (var seat : snapshot.seats()) {
            if (seat.seat() == seatId) {
                return seat.status() == SeatStatus.SEATED && viewer.equals(seat.playerId().orElse(null));
            }
        }
        return false;
    }

    private static boolean hasChoice(Decision decision) {
        // 无解时也允许直接点击唯一动作，收起后由服务端照常到期执行。
        if (decision.automatic()) return true;
        if (decision.actions().contains(CHOOSE_COLOR)) return !decision.colorChoices().isEmpty();
        return decision.actions().contains(PLAY) && !decision.playable().isEmpty();
    }
}
