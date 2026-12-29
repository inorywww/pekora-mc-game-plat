package dev.gameplat.devpair.trio;

import com.mojang.logging.LogUtils;
import dev.gameplat.common.client.ClientRoom;
import dev.gameplat.common.client.room.RoomPanelScreen;
import dev.gameplat.common.client.texasholdem.HoldemScreen;
import dev.gameplat.common.game.texasholdem.network.HoldemAction;
import dev.gameplat.common.game.texasholdem.network.HoldemState;
import dev.gameplat.engine.games.texasholdem.betting.BetDecision;
import dev.gameplat.engine.games.texasholdem.settlement.MatchScore;
import net.minecraft.client.Minecraft;
import org.slf4j.Logger;

import static dev.gameplat.devpair.trio.GuideFilm.click;
import static dev.gameplat.devpair.trio.HoldemChecks.check;
import static dev.gameplat.engine.games.texasholdem.betting.BetDecision.Action.*;

/** 5-B 只操作 TableA 的正式界面。四席逐例停在结算，八席主动准备直至自然终局。 */
final class TableFilm {
    private static final Logger LOG = LogUtils.getLogger();
    private final boolean full = SettlementFixture.FULL;
    private int hand, step, checked, calls;
    private long lastEvent, token = -1, opened, readAt;
    private boolean prepared, returning, submitted;

    boolean advance(String name, Minecraft mc, HoldemState s, long ms) {
        int maids = SettlementFixture.MIXED ? 2 : 0;
        if (s == null) {
            check(full && (hand == 0 || returning), "lost match " + name);
            if (!returning || !(mc.screen instanceof RoomPanelScreen)) return false;
            check(ClientRoom.current().orElseThrow().members().size() == 1 + maids, "room after match");
            event(name, "room", ms);
            return true;
        }
        var v = s.view();
        int size = full ? 8 : 4;
        check(!s.paused() && v.seats().size() == size && v.handLimit() == size * 2
                && s.drivers().maids().size() == maids && s.drivers().computers().size() == size - maids - 1
                && s.self() >= 0 && v.ownCards().size() == 2, "private lineup " + name);
        if (v.handNumber() != hand) {
            if (full) check(v.handNumber() == hand + 1 && (hand == 0 || prepared && ms - readAt < 6500),
                    "next hand without ready");
            hand = v.handNumber();
            lastEvent = readAt = 0;
            prepared = false;
            event(name, "hand", ms);
        }
        for (var row : s.motion().actions()) {
            if (row.id() <= lastEvent) continue;
            check(row.id() == lastEvent + 1 && row.source() != HoldemAction.Source.TIMEOUT
                    && row.source() != HoldemAction.Source.MANAGED, "lost event or timeout " + row);
            lastEvent = row.id();
            if (row.source() == HoldemAction.Source.PLAYER) check(row.seat() == s.self(), "player attribution");
            if (row.source() == HoldemAction.Source.COMPUTER) calls++;
            LOG.info("[T5B] ACTION scene={} hand={} nano={} ms={} row={}", name, hand, System.nanoTime(), ms, row);
        }
        if (s.decision().isPresent()) {
            if (token != s.token()) {
                token = s.token();
                opened = ms;
                step = 0;
                submitted = false;
                check(s.seconds() >= 44 && v.showdown().isEmpty(), "decision time");
                event(name, "decision", ms);
            }
            if (!submitted && ms - opened >= 1650 && mc.screen instanceof HoldemScreen) {
                play(mc, s.decision().orElseThrow(), ms - opened);
            }
        }
        if (v.result().isEmpty()) return false;
        if (checked != hand) {
            checked = hand;
            TableLog.verify(name, v);
            check(v.seats().stream().noneMatch(row -> row.folded() && v.showdown().containsKey(row.seatId())),
                    "folded cards exposed");
            if (!full && !name.equals("walk")) {
                var seats = new int[8];
                for (var seat : v.seats()) seats[seat.chairIndex()] = seat.seatId();
                ComplexDeals.verify(name, seats, v.result().orElseThrow());
            }
            event(name, "result", ms);
        }
        boolean end = v.score().isPresent();
        if (!end && s.ready().total() == 0) return false;
        if (readAt == 0) {
            readAt = ms;
            if (end) {
                var score = v.score().orElseThrow();
                check(score.hands() == hand && score.net().values().stream().mapToInt(Integer::intValue).sum() == 0
                        && (full || name.equals("refund") && score.reason() == MatchScore.Reason.BUST), "final standings");
                LOG.info("[T5B] SCORE scene={} hand={} score={}", name, hand, score);
            } else check(s.ready().total() == 1 && s.seconds() >= v.result().orElseThrow().readingMillis() / 1000 - 1,
                    "reading time or readiness");
            event(name, "read", ms);
        }
        if (!full) {
            check(!name.equals("walk") || calls == 3 && submitted, "three consecutive actions");
            return ms - readAt >= (end ? 4500 : 3000);
        }
        if (prepared || ms - readAt < (end ? 4900 : 3200)) return false;
        returning = end;
        prepared = true;
        HoldemClicks.settlement(mc);
        event(name, end ? "return" : "ready", ms);
        return false;
    }

    private void play(Minecraft mc, BetDecision d, long t) {
        var legal = d.actions();
        boolean call = legal.contains(FOLD);
        boolean right = d.amounts().canRaise();
        int middle = 320 + (call ? 41 : 0) - (right ? 41 : 0);
        // 首手先跟注或过牌。从第二手起主动投入全部余额，由正式策略决定是否跟牌。
        if (!full || hand == 1 || !legal.contains(ALL_IN)) {
            if (legal.contains(CHECK) || legal.contains(CALL)) {
                check(full || legal.contains(CHECK), "four-seat final check");
                click(mc, middle, 262);
                submitted = true;
                return;
            }
        }
        check(full && legal.contains(ALL_IN), "expected all-in");
        boolean edit = legal.contains(BET) || legal.contains(RAISE);
        if (step == 0) {
            click(mc, right ? middle + 82 : middle, 262);
            step = edit ? 1 : 3;
        } else if (step == 1 && t >= 2350) {
            click(mc, 410, 214);
            step = 2;
        } else if (step == 2 && t >= 3050) {
            click(mc, 390, 262);
            step = 3;
        } else if (step == 3 && t >= 4700) {
            click(mc, 380, 192);
            submitted = true;
        }
    }

    private void event(String name, String action, long ms) {
        LOG.info("[T5B] EVENT scene={} hand={} event={} nano={} ms={}", name, hand, action, System.nanoTime(), ms);
    }
}
