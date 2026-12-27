package dev.gameplat.devpair.trio.storm;

import com.mojang.logging.LogUtils;
import dev.gameplat.common.game.colorcards.view.ColorCardsTabletop;
import net.minecraft.server.level.ServerLevel;

import java.util.concurrent.TimeUnit;

/** 同一桌从首个用例到最后一例保持世界原天气，客户端变天不能传到独立服。 */
public final class StormClock {
    private final boolean rain, thunder;
    private long started;

    public StormClock(ServerLevel level) {
        rain = level.isRaining();
        thunder = level.isThundering();
    }

    public void checkWeather(ServerLevel level) {
        if (level.isRaining() != rain || level.isThundering() != thunder) {
            throw new IllegalStateException("Unexpected server weather change");
        }
    }

    /** 不带转盘的闪电用原本的两秒。普通惩罚须在此之后才开放响应。 */
    public boolean check(WheelCase example, ColorCardsTabletop table, int target) {
        var turn = table.turn().orElseThrow();
        if (turn.seat() != target) return false;
        int cards = table.hands().stream().filter(h -> h.seat() == target).findFirst().orElseThrow().count();
        if (turn.wheel().isPresent() || cards != 5 + example.second
                || turn.penalty() != (example == WheelCase.COMBO ? 2 : 0)
                || turn.bolt().map(b -> b.power()).orElse(0) != (example == WheelCase.SUMMON ? 3 : 0)) {
            throw new IllegalStateException("Wrong lightning result " + example + " " + turn);
        }
        long now = TimeUnit.NANOSECONDS.toMillis(System.nanoTime());
        if (turn.transitionMillis() == 2000) {
            if (started == 0) started = now;
            return false;
        }
        long elapsed = now - started;
        if (turn.transitionMillis() != 0 || started == 0 || elapsed < 1850 || elapsed > 2600) {
            throw new IllegalStateException("Wrong lightning transition " + elapsed);
        }
        started = 0;
        LogUtils.getLogger().info("[GF6] CLOCK {} round={} transition={}ms target={} rain={} thunder={}",
                example, table.roundId(), elapsed, cards, rain, thunder);
        return true;
    }
}
