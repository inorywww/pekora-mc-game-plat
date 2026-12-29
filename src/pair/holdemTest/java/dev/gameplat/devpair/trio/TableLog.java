package dev.gameplat.devpair.trio;

import com.mojang.logging.LogUtils;
import dev.gameplat.common.game.texasholdem.session.HoldemSession;
import dev.gameplat.engine.games.texasholdem.HandResult;
import dev.gameplat.engine.games.texasholdem.HoldemView;
import net.minecraft.server.level.ServerPlayer;
import org.slf4j.Logger;

import java.util.HashMap;

import static dev.gameplat.devpair.trio.HoldemChecks.check;

/** 整手在服务端和 A 端分别复算，不输出未公开的牌。以单调时钟对照原始帧和音轨。 */
final class TableLog {
    private static final Logger LOG = LogUtils.getLogger();
    private static String stage = "";
    private static String lastResult = "";

    static void tick(String name, HoldemSession session, ServerPlayer a) {
        var match = session.match();
        var view = match.viewFor(a.getUUID());
        var tag = name + "/" + view.handNumber();
        var now = tag + "/" + view.board().size() + "/" + match.snapshot().phase()
                + "/" + match.actor().orElse(-1) + "/" + match.readingResult();
        if (!stage.equals(now)) {
            stage = now;
            var time = session.time();
            LOG.info("[T5B] SERVER nano={} stage={} elapsed={} left={} pot={}", System.nanoTime(),
                    now, time.elapsed(), time.remaining(), view.pot());
        }
        if (view.result().isPresent() && !lastResult.equals(tag)) {
            lastResult = tag;
            verify(name, view);
        }
    }

    static void verify(String name, HoldemView v) {
        HandResult result = v.result().orElseThrow();
        var paid = new HashMap<Integer, Integer>();
        int total = 0;
        int index = 0;
        for (var pool : result.pools()) {
            var p = pool.pot();
            check(p.eligible().containsAll(p.awards().keySet()) && p.eligible().stream().allMatch(id ->
                    v.seats().stream().anyMatch(s -> s.seatId() == id && !s.folded())), "pool eligibility");
            check(p.awards().values().stream().mapToInt(Integer::intValue).sum() == p.amount(), "pool payment");
            p.awards().forEach((id, amount) -> paid.merge(id, amount, Integer::sum));
            total += p.amount();
            LOG.info("[T5B] POOL scene={} hand={} index={} amount={} eligible={} awards={}",
                    name, v.handNumber(), ++index, p.amount(), p.eligible(), p.awards());
        }
        int net = 0, balances = 0;
        for (var seat : v.seats()) {
            int id = seat.seatId();
            var row = result.changes().get(id);
            check(row.won() == paid.getOrDefault(id, 0) && row.balance() == seat.balance()
                    && row.won() + row.refund() - row.invested() == row.net(), "seat payment " + id);
            net += row.net();
            balances += row.balance();
            total -= row.invested() - row.refund();
            LOG.info("[T5B] MONEY scene={} hand={} seat={} chair={} paid={} refund={} won={} net={} balance={}",
                    name, v.handNumber(), id, seat.chairIndex(), row.invested(), row.refund(), row.won(),
                    row.net(), row.balance());
        }
        check(total == 0 && net == 0 && balances == v.seats().size() * 1000, "chips not conserved");
    }
}
