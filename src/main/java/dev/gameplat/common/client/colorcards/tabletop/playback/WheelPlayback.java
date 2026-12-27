package dev.gameplat.common.client.colorcards.tabletop.playback;

import dev.gameplat.common.game.colorcards.view.ColorCardsTabletop;
import dev.gameplat.engine.games.colorcards.view.PublicTurn;
import dev.gameplat.engine.games.colorcards.view.PublicWheel;
import dev.gameplat.engine.games.colorcards.view.PublicWheel.Stage;

import java.util.Optional;

/** 只在当前公开阶段内插值。到达段尾等待下一份服务器快照，不能在本地揭示落点或判定闪电。 */
final class WheelPlayback {
    private PublicWheel phase;
    private long receivedAt;
    private boolean paused;

    Optional<PublicWheel> sample(long now) {
        if (phase == null) return Optional.empty();
        long elapsed = phase.elapsedMillis() + (paused ? 0 : Math.max(0, now - receivedAt));
        return Optional.of(phase.withElapsed((int) Math.min(elapsed, phase.durationMillis())));
    }

    /** 同阶段换人或重复下发只更新归属，不重置飞牌、音效或旋转进度。 */
    boolean update(ColorCardsTabletop view, boolean continuous, long now) {
        var next = view.turn().flatMap(PublicTurn::wheel).orElse(null);
        boolean frozen = view.phase() == ColorCardsTabletop.Phase.PAUSED;
        if (continuous && !frozen && !paused && phase != null && next != null
                && phase.turnId() == next.turnId() && phase.stage() == next.stage()) {
            return true;
        }
        phase = next;
        receivedAt = now;
        paused = frozen;
        return false;
    }

    /** 事件必须衔接上一段。缺了开始或停针时直接展示快照，不能从错误的手牌数倒推飞行。 */
    boolean follows(ColorCardsTabletop before) {
        if (phase == null || phase.stage() == Stage.SPIN) return true;
        return before.turn().flatMap(PublicTurn::wheel).filter(old -> old.turnId() == phase.turnId()
                && old.stage().ordinal() + 1 == phase.stage().ordinal()).isPresent();
    }

    long start(long now) {
        return phase == null ? now : now - phase.elapsedMillis();
    }

    int budget(int natural, int available) {
        if (phase == null) return Math.min(natural, available);
        return switch (phase.stage()) {
            // 出牌落地后浮盘。第一批牌仍在停针后 850 ms 内落完，延长展示不放慢飞牌。
            case SPIN, BRAKE -> Math.min(natural, 300);
            case DEAL -> Math.min(natural, 850);
            case PASS, SODA -> phase.durationMillis();
        };
    }
}
