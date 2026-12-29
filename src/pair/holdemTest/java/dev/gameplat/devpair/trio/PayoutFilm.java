package dev.gameplat.devpair.trio;

import com.mojang.logging.LogUtils;
import dev.gameplat.common.client.texasholdem.HoldemScreen;
import dev.gameplat.common.game.texasholdem.network.HoldemState;
import dev.gameplat.engine.games.texasholdem.HandResult;
import dev.gameplat.engine.games.texasholdem.HoldemView;
import dev.gameplat.engine.games.texasholdem.settlement.MatchScore;
import net.minecraft.client.Minecraft;

import java.util.List;

import static dev.gameplat.devpair.trio.HoldemChecks.check;
import static dev.gameplat.devpair.trio.TrioRun.ROLE;
import static dev.gameplat.devpair.trio.TrioRun.has;
import static dev.gameplat.engine.games.texasholdem.betting.BetDecision.Action.*;

/** 两个玩家都验收网络下发的逐席收支。用 A 的帧时钟记录亮牌、分池与准备入口。 */
final class PayoutFilm {
    private long opened, readAt, lastAction;
    private long resultAt = -1;
    private boolean submitted, ready;

    boolean advance(String name, Minecraft mc, HoldemState s, boolean primary, long ms) {
        check(s != null && !s.paused() && s.view().ownCards().size() == 2, "lost private view");
        for (var action : s.motion().actions()) {
            if (action.id() <= lastAction) continue;
            lastAction = action.id();
            log(name, action.kind().name() + action.amount(), ms);
        }
        boolean actor = primary == name.equals("eight");
        if (s.decision().isPresent()) {
            check(actor && s.view().showdown().isEmpty(), "unexpected decision");
            if (!submitted && ms >= 1450 && has(name + "-recording") && mc.screen instanceof HoldemScreen) {
                act(name, mc, s, ms);
            }
            return false;
        }
        var view = s.view();
        if (view.result().isEmpty()) return false;
        var result = view.result().orElseThrow();
        if (resultAt < 0) {
            resultAt = ms;
            log(name, "result", ms);
            verify(name, view, result);
        }
        if (!primary && name.equals("fold") && ms - resultAt >= 700) {
            // 主录屏是赢家，另取弃牌者画面，检查称谓和收池提示。image 按名称去重。
            HoldemUi.image(mc, "fold-other");
        }
        boolean last = name.equals("last");
        if (last ? view.score().isEmpty() : s.ready().total() == 0) return false;
        if (readAt == 0) {
            check(submitted == actor, "missing final input");
            if (last) {
                check(view.score().orElseThrow().reason() == MatchScore.Reason.HAND_LIMIT
                        && s.ready().total() == 0, "expected final standings");
            } else {
                check(s.ready().total() == 2 && s.ready().count() == 0, "human count");
            }
            readAt = ms;
            log(name, "read", ms);
        }
        long elapsed = ms - readAt;
        if (name.equals("four")) {
            if (primary && !ready && elapsed >= 2950) {
                HoldemClicks.settlement(mc);
                ready = true;
                log(name, "ready", ms);
            }
            if (elapsed < 4500) return false;
            check(s.ready().count() == 1 && s.ready().self() == primary, "panel after ready");
        }
        return elapsed >= (last ? 4800 : 3500);
    }

    private void act(String name, Minecraft mc, HoldemState s, long ms) {
        var decision = s.decision().orElseThrow();
        if (name.equals("three")) {
            check(decision.accepts(ALL_IN, 900) && decision.amounts().callCost() == 880, "all-in call");
            if (opened == 0) {
                HoldemClicks.click(mc, 361, 262);
                opened = ms;
                return;
            }
            if (ms - opened < 1250) return;
            HoldemClicks.click(mc, 380, 192);
        } else {
            boolean fold = name.equals("fold");
            check(decision.accepts(fold ? FOLD : CHECK, 0), "unexpected action");
            HoldemClicks.click(mc, fold ? 238 : 279, 262);
        }
        submitted = true;
        log(name, "submit", ms);
    }

    private static void verify(String name, HoldemView view, HandResult result) {
        var seats = PayoutFixture.chairs(name).stream().map(c -> view.seats().stream()
                .filter(row -> row.chairIndex() == c).findFirst().orElseThrow().seatId()).toList();
        var changes = seats.stream().map(result.changes()::get).toList();
        var net = changes.stream().map(HandResult.Change::net).toList();
        var amounts = result.pools().stream().map(p -> p.pot().amount()).toList();
        int shown = switch (name) {
            case "fold" -> 0;
            case "three", "four" -> 3;
            case "eight" -> 5;
            default -> 2;
        };
        check(view.showdown().size() == shown && view.seats().stream().filter(HoldemView.Seat::folded)
                .noneMatch(row -> view.showdown().containsKey(row.seatId())), "showdown scope");
        boolean correct = switch (name) {
            case "kicker" -> net.equals(List.of(-100, 100)) && amounts.equals(List.of(200));
            case "tie", "board" -> net.equals(List.of(0, 0)) && amounts.equals(List.of(200));
            case "three" -> net.equals(List.of(600, 300, -900)) && amounts.equals(List.of(900, 1200))
                    && changes.get(2).refund() == 900 && changes.get(2).won() == 0 && result.revealed();
            case "four" -> net.equals(List.of(71, 170, -201, -40)) && amounts.equals(List.of(343, 200))
                    && result.pools().get(0).pot().awards().get(seats.get(1)) == 171
                    && changes.get(1).won() == 371;
            case "eight" -> net.equals(List.of(520, 200, 0, -200, -400, -40, -40, -40))
                    && amounts.equals(List.of(620, 400, 300, 200));
            case "fold" -> net.equals(List.of(-20, 20)) && changes.get(1).refund() == 60
                    && result.refundMillis() == 1200 && result.payoutStartMillis(0) == 1840
                    && amounts.equals(List.of(40));
            case "last" -> net.equals(List.of(120, -120)) && amounts.equals(List.of(240));
            default -> throw new IllegalArgumentException(name);
        };
        check(correct, "unexpected payouts " + result);
        LogUtils.getLogger().info("[G4] CHECK scene={} order={} net={} pools={} changes={}",
                name, seats, net, amounts, changes);
        for (int i = 0; i < amounts.size(); i++) {
            var t = result.timing(i);
            LogUtils.getLogger().info("[G4] POOL scene={} index={} eligibility={} pick={} compare={} split={} payout={} end={}",
                    name, i, t.eligibilityStart(), t.pickStart(), t.compareStart(), t.splitStart(),
                    t.payoutStart(), t.payoutEnd());
        }
    }

    private static void log(String name, String event, long ms) {
        LogUtils.getLogger().info("[G4] EVENT scene={} role={} event={} ms={} nano={}",
                name, ROLE, event, ms, System.nanoTime());
    }
}
