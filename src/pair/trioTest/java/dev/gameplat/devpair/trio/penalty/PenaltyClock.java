package dev.gameplat.devpair.trio.penalty;

import com.mojang.logging.LogUtils;
import dev.gameplat.common.game.colorcards.view.ColorCardsTabletop;
import org.slf4j.Logger;

import java.util.concurrent.TimeUnit;

/** 按服务端正式换窗和牌堆扣减计时，避免把截图或网络延迟算进 3 秒/2 秒。 */
public final class PenaltyClock {
    private static final Logger LOG = LogUtils.getLogger();
    private final PenaltyCase example;
    private final int target;
    private long start, drew, finished;

    public PenaltyClock(PenaltyCase example, int target) {
        this.example = example;
        this.target = target;
    }

    public void tick(ColorCardsTabletop table) {
        var turn = table.turn().orElseThrow();
        long now = TimeUnit.NANOSECONDS.toMillis(System.nanoTime());
        if (start == 0 && (example.accept() || turn.seat() == target)) start = now;
        int count = PenaltyCase.STOCK - table.piles().stockSize();
        if (count == 0 && drew == 0) return;
        if (count != example.draw() || count == 0 || start == 0) throw new IllegalStateException("Unexpected draw");
        if (drew == 0) {
            drew = now;
            long elapsed = drew - start;
            if (example.accept() && elapsed >= 2800
                    || example == PenaltyCase.REFLECT_AUTO && (elapsed < 2850 || elapsed > 3600)) {
                throw new IllegalStateException("Wrong response time " + elapsed);
            }
            if (turn.transitionMillis() != 2000) throw new IllegalStateException("Missing two-second transition");
        }
        if (finished == 0 && turn.transitionMillis() == 0) finished = now;
    }

    public void verify() {
        if (example.draw() == 0) return;
        long duration = finished - drew;
        LOG.info("[GF5] CLOCK {} response={}ms transition={}ms count={}",
                example, drew - start, duration, example.draw());
        if (duration < 1850 || duration > 2600) throw new IllegalStateException("Wrong transition " + duration);
    }
}
