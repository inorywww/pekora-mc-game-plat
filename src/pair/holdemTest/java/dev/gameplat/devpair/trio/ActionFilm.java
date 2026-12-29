package dev.gameplat.devpair.trio;

import com.mojang.logging.LogUtils;
import dev.gameplat.common.client.texasholdem.HoldemClient;
import dev.gameplat.common.client.texasholdem.HoldemScreen;
import dev.gameplat.common.game.texasholdem.network.HoldemAction;
import dev.gameplat.common.game.texasholdem.network.HoldemState;
import dev.gameplat.engine.games.texasholdem.HoldemView;
import net.minecraft.client.Minecraft;

import static dev.gameplat.devpair.trio.GuideFilm.click;
import static dev.gameplat.devpair.trio.GuideFilm.move;
import static dev.gameplat.devpair.trio.HoldemChecks.check;
import static dev.gameplat.devpair.trio.TrioRun.CENTER;
import static dev.gameplat.devpair.trio.TrioRun.ROLE;
import static dev.gameplat.engine.games.texasholdem.betting.BetDecision.Action.*;

/** 第三组只通过两台正式 Screen 操作。每次获得新决定后重新计时，网络或渲染变慢时不挤压后续点击。 */
final class ActionFilm {
    private long token, opened, lastInput, lastAction, firstCpuAt = -1;
    private int step, calls;
    private boolean submitted;

    static boolean passer(Minecraft mc, HoldemState privateState, String round) {
        var state = HoldemClient.publicAt(mc.level.dimension().location(), CENTER).orElse(null);
        if (state == null || !state.roundId().toString().equals(round)) return false;
        var view = state.view();
        check(state.self() == -1 && state.decision().isEmpty() && view.ownCards().isEmpty()
                && view.showdown().isEmpty() && view.result().isEmpty() && view.score().isEmpty(), "public leak");
        if (view.pot() != 160) return false;
        check(privateState == null, "private view sent to passer");
        LogUtils.getLogger().info("[G3] PASSER private=0 cards=0 pot={}", view.pot());
        return true;
    }

    boolean advance(String name, Minecraft mc, HoldemState s, boolean primary, long ms) {
        check(s != null && !s.paused() && s.self() >= 0 && s.view().ownCards().size() == 2, "lost private view");
        var view = s.view();
        track(name, s, ms);
        if (SettlementFixture.REVIEW && view.board().size() == 4) {
            check(view.pot() == 400 && calls == 3 && submitted, "review call to turn");
            return true;
        }
        if (view.result().isPresent()) {
            var result = view.result().orElseThrow();
            boolean duel = name.equals("duel");
            check(view.board().size() == 5 && view.showdown().size() == 2
                    && view.seats().stream().filter(HoldemView.Seat::folded)
                    .noneMatch(seat -> view.showdown().containsKey(seat.seatId())), "showdown projection");
            check(result.pools().size() == 1 && result.pools().get(0).pot().amount() == (duel ? 1200 : 400),
                    "unexpected final pot");
            if (primary) {
                var own = result.changes().get(s.self());
                check(own.refund() == (duel ? 800 : 0) && own.invested() == (duel ? 1400 : 160), "investment");
                check(own.won() == (duel ? 1200 : 400), "payout");
            }
            // 等两人都看到普通局阅读阶段或双人局破产成绩，再由录制器继续取一段稳定画面。
            return duel ? view.score().isPresent() : s.ready().total() == 2;
        }
        if (name.equals("eight")) {
            if (firstCpuAt < 0 && s.actor() >= 0) firstCpuAt = ms;
            if (submitted && view.board().size() == 3) {
                check(calls == 7 && view.pot() == 160, "seven companions and equal blinds");
                return ms - lastInput >= 1700;
            }
        }
        if (s.decision().isEmpty() || !(mc.screen instanceof HoldemScreen)) return false;
        if (token != s.token()) {
            token = s.token();
            opened = ms;
            step = 0;
            submitted = false;
            log(name, "decision" + view.board().size(), ms);
            if (name.equals("eight")) {
                long wait = ms - firstCpuAt;
                check(calls == 7 && wait >= 20_500 && wait < 24_000 && s.seconds() >= 44, "seven decisions " + wait);
                LogUtils.getLogger().info("[G3] SEVEN elapsed={} ms nextSeconds={}", wait, s.seconds());
            }
        }
        if (submitted) {
            check(ms - lastInput < 5000, "no response " + name + " " + view.board().size());
            return false;
        }
        switch (name) {
            case "four" -> four(mc, s, primary, ms);
            case "duel" -> duel(mc, s, primary, ms);
            case "eight" -> {
                check(primary && view.bigBlind() == s.self() && view.pot() == 160
                        && s.decision().orElseThrow().accepts(CHECK, 0), "big blind");
                if (at(ms, 1750, 1)) send(mc, 279);
            }
            default -> throw new IllegalArgumentException(name);
        }
        return false;
    }

    private void four(Minecraft mc, HoldemState s, boolean primary, long ms) {
        var d = s.decision().orElseThrow();
        int board = s.view().board().size();
        check(s.view().showdown().isEmpty(), "premature reveal");
        if (SettlementFixture.REVIEW) {
            review(mc, s, primary, ms);
            return;
        }
        if (!primary) {
            check(board == 0 ? d.accepts(CALL, 0) : board == 3 && d.accepts(FOLD, 0), "B action");
            if (at(ms, board == 0 ? 620 : 900, 1)) send(mc, board == 0 ? 320 : 238);
        } else if (board == 0) {
            check(s.self() == s.view().smallBlind() && d.amounts().paid() == 10
                    && d.amounts().callCost() == 50 && s.view().pot() == 150, "small blind call");
            if (at(ms, 350, 1)) click(mc, 402, 262);
            if (at(ms, 720, 2)) {
                click(mc, 281, 214);
                log("four", "editor", ms);
            }
            if (at(ms, 1150, 3)) click(mc, 215, 262);
            if (at(ms, 1540, 4)) send(mc, 320);
        } else if (board == 3) {
            boolean free = d.accepts(CHECK, 0);
            check(free ? s.view().pot() == 200 : d.amounts().callCost() == 100 && s.view().pot() == 300,
                    "flop price");
            if (at(ms, 1400, 1)) send(mc, free ? 279 : 320);
        } else {
            check(s.view().pot() == 400 && d.accepts(CHECK, 0), "turn or river");
            if (board == 4) {
                if (at(ms, 840, 1)) click(mc, 580, 16);
                if (at(ms, 1690, 2)) {
                    move(mc, 576, 172);
                    log("four", "hover", ms);
                }
                if (at(ms, 3880, 3)) move(mc, 490, 170);
                if (at(ms, 4380, 4)) click(mc, 580, 16);
                if (at(ms, 5450, 5)) send(mc, 279);
            } else if (at(ms, 1350, 1)) send(mc, 279);
        }
    }

    private void review(Minecraft mc, HoldemState s, boolean primary, long ms) {
        var d = s.decision().orElseThrow();
        boolean flop = s.view().board().size() == 3;
        int x = mc.screen.width / 2, y = SettlementFixture.COMPACT ? 181 : 262;
        check(SettlementFixture.COMPACT ? x == 240 : x == 320, "review GUI");
        if (!primary) {
            check(d.accepts(flop ? FOLD : CALL, 0), "B response");
            if (at(ms, 980, 1)) send(mc, flop ? x - 82 : x, y);
        } else if (!flop) {
            check(d.accepts(CALL, 0) && d.amounts().callCost() == 50, "small blind call");
            if (at(ms, 1400, 1)) send(mc, x, y);
        } else if (d.accepts(CHECK, 0)) {
            // 同一手牌、同一奖池，对照过牌前后的公开界面。下一席电脑按正常时限思考。
            check(s.view().pot() == 200, "review pot");
            if (at(ms, 2700, 1)) send(mc, x - 41, y);
        } else {
            check(d.amounts().callCost() == 100 && d.amounts().shortcuts().size() == 4, "review shortcuts");
            if (at(ms, 1400, 1)) {
                click(mc, x + 82, y);
                log("four", "editor", ms);
            }
            var names = new String[]{"minimum", "half", "pot", "all"};
            for (int i = 0; i < names.length; i++) {
                if (at(ms, 2800 + 1650 * i, 2 + i)) {
                    move(mc, x - 117 + 78 * i, y - 48);
                    log("four", names[i], ms);
                }
            }
            if (at(ms, 9400, 6)) {
                move(mc, x, y - 24);
                log("four", "restore", ms);
            }
            if (at(ms, 10600, 7)) click(mc, x - 104, y);
            if (at(ms, 11500, 8)) send(mc, x, y);
        }
    }

    private void duel(Minecraft mc, HoldemState s, boolean primary, long ms) {
        check(s.view().showdown().isEmpty(), "cards disclosed before last response");
        var d = s.decision().orElseThrow();
        check(d.accepts(ALL_IN, primary ? 1400 : 600), "all in");
        if (primary) {
            if (at(ms, 950, 1)) click(mc, 402, 262);
            if (at(ms, 1740, 2)) click(mc, 437, 214);
            if (at(ms, 2610, 3)) click(mc, 390, 262);
            if (at(ms, 4790, 4)) confirm(mc);
        } else {
            check(s.view().pot() == 1420 && d.amounts().callCost() == 580, "all in call");
            if (at(ms, 1250, 1)) click(mc, 361, 262);
            if (at(ms, 3300, 2)) confirm(mc);
        }
    }

    private void track(String name, HoldemState s, long ms) {
        var recent = s.motion().actions();
        check(recent.size() <= 4, "history overflow");
        for (var action : recent) {
            if (action.id() <= lastAction) continue;
            check(action.id() == lastAction + 1, "missing action " + name + " " + action);
            lastAction = action.id();
            if (action.kind() == HoldemAction.Kind.CALL) calls++;
            log(name, action.kind().name() + action.amount(), ms);
        }
    }

    private boolean at(long ms, int target, int index) {
        if (index != step + 1 || ms - opened < target || ms - lastInput < 300) return false;
        lastInput = ms;
        step = index;
        return true;
    }

    private void send(Minecraft mc, int x) {
        send(mc, x, 262);
    }

    private void send(Minecraft mc, int x, int y) {
        click(mc, x, y);
        submitted = true;
    }

    private void confirm(Minecraft mc) {
        click(mc, 380, 192);
        submitted = true;
    }

    static void log(String scene, String event, long ms) {
        LogUtils.getLogger().info("[G3] EVENT scene={} role={} event={} ms={} nano={}",
                scene, ROLE, event, ms, System.nanoTime());
    }
}
